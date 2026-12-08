package dev.guseoh.difftest;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicInteger;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;

import org.springframework.boot.Banner;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** 새 DB를 만들고 그 위에 Spring 앱 하나를 임의 포트로 띄운다. */
@RequiredArgsConstructor(access = AccessLevel.PRIVATE)
public final class ShopApp implements AutoCloseable {

    private static final AtomicInteger DATABASES = new AtomicInteger();

    private final ConfigurableApplicationContext context;
    private final Target target;

    public static ShopApp start(String name, Class<?> application, PostgreSQLContainer postgres) {
        String database = "diff_" + DATABASES.incrementAndGet();
        try (Connection connection = DriverManager.getConnection(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
                Statement statement = connection.createStatement()) {
            statement.execute("create database " + database);
        }
        catch (SQLException e) {
            throw new IllegalStateException("cannot create " + database, e);
        }
        String jdbcUrl = "jdbc:postgresql://" + postgres.getHost() + ":" + postgres.getMappedPort(5432) + "/" + database;
        ConfigurableApplicationContext context = new SpringApplicationBuilder(application)
                .bannerMode(Banner.Mode.OFF)
                .logStartupInfo(false)
                .run("--server.port=0",
                        "--spring.datasource.url=" + jdbcUrl,
                        "--spring.datasource.username=" + postgres.getUsername(),
                        "--spring.datasource.password=" + postgres.getPassword(),
                        "--logging.level.root=error");
        String baseUrl = "http://localhost:" + context.getEnvironment().getProperty("local.server.port");
        return new ShopApp(context, new Target(name, baseUrl, jdbcUrl, postgres.getUsername(), postgres.getPassword()));
    }

    public Target target() {
        return target;
    }

    @Override
    public void close() {
        context.close();
    }
}
