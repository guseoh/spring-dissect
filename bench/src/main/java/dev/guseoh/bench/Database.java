package dev.guseoh.bench;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.testcontainers.postgresql.PostgreSQLContainer;

/** 측정용 PostgreSQL. 시드를 넣은 DB를 틀로 두고 반복마다 복제해 같은 상태에서 시작한다. */
final class Database implements AutoCloseable {

    static final String IMAGE = "postgres:18-alpine";
    static final String SEED = "seed";

    // Testcontainers의 기본 명령은 fsync=off라서 쓰기 지연이 달라진다. 명령을 바꿔 fsync를 켠 채 둔다.
    private final PostgreSQLContainer container = new PostgreSQLContainer(IMAGE)
            .withCommand("postgres", "-c", "shared_preload_libraries=pg_stat_statements");

    Database() {
        container.start();
        execute(container.getDatabaseName(), "create database " + SEED);
        execute(SEED, "create extension pg_stat_statements");
    }

    void cloneSeed(String name) {
        execute(container.getDatabaseName(), "create database " + name + " template " + SEED);
    }

    java.util.List<String> appArguments(String database) {
        return java.util.List.of("--spring.datasource.url=" + url(database),
                "--spring.datasource.username=" + container.getUsername(),
                "--spring.datasource.password=" + container.getPassword());
    }

    void resetStatementCounts(String database) {
        execute(database, "select pg_stat_statements_reset()");
    }

    /** 초기화 이후 실행된 DML 문 수. BEGIN · COMMIT은 세지 않는다. */
    long statementCount(String database) {
        try (Connection connection = connect(database);
                Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("""
                        select coalesce(sum(calls), 0) from pg_stat_statements
                        where dbid = (select oid from pg_database where datname = current_database())
                          and query ~* '^\\s*(select|insert|update|delete)'
                          and query not like '%pg_stat_statements%'""")) {
            result.next();
            return result.getLong(1);
        }
        catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    private String url(String database) {
        return "jdbc:postgresql://" + container.getHost() + ":" + container.getMappedPort(5432) + "/" + database;
    }

    private Connection connect(String database) throws SQLException {
        return DriverManager.getConnection(url(database), container.getUsername(), container.getPassword());
    }

    private void execute(String database, String sql) {
        try (Connection connection = connect(database); Statement statement = connection.createStatement()) {
            statement.execute(sql);
        }
        catch (SQLException e) {
            throw new IllegalStateException(sql, e);
        }
    }

    @Override
    public void close() {
        container.stop();
    }
}
