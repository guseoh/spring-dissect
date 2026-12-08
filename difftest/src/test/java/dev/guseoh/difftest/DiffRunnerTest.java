package dev.guseoh.difftest;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

import dev.guseoh.shop.BaselineShopApplication;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** "일치"를 믿을 수 있으려면 도구가 일부러 만든 차이를 잡아야 한다. */
class DiffRunnerTest {

    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    @BeforeAll
    static void startPostgres() {
        POSTGRES.start();
    }

    @AfterAll
    static void stopPostgres() {
        POSTGRES.stop();
    }

    @Test
    void baselineMatchesItself() {
        DiffReport report = run(null);

        assertThat(report.steps()).allMatch(DiffReport.StepResult::matched);
        assertThat(report.tables()).hasSize(4).allMatch(table -> table.difference() == null);
        assertThat(report.passed()).isTrue();
        assertThat(report.steps()).extracting(result -> result.baseline().status())
                .containsExactly(200, 200, 200, 200, 404, 400, 201, 200, 200, 201, 409, 200, 400, 404, 200);
    }

    @Test
    void stopsAtTheFirstDifferentResponse() {
        DiffReport report = run("update product set stock = 999 where id = 12");

        assertThat(report.passed()).isFalse();
        assertThat(report.matchedSteps()).isEqualTo(11);
        assertThat(report.steps().get(11).difference()).isEqualTo(new Difference("$.stock", "1000", "999"));
        assertThat(report.steps().subList(12, 15)).noneMatch(DiffReport.StepResult::executed);
        assertThat(report.tables()).isEmpty();
    }

    @Test
    void findsADifferenceThatNoResponseShows() {
        DiffReport report = run("update product set stock = 7 where id = 999");

        assertThat(report.matchedSteps()).isEqualTo(15);
        assertThat(report.passed()).isFalse();
        assertThat(report.tables()).filteredOn(table -> table.difference() != null)
                .extracting(DiffReport.TableResult::difference)
                .containsExactly(new Difference("product[id=999].stock", "1000", "7"));
    }

    private static DiffReport run(String sabotage) {
        try (ShopApp baseline = ShopApp.start("baseline", BaselineShopApplication.class, POSTGRES);
                ShopApp candidate = ShopApp.start("candidate", BaselineShopApplication.class, POSTGRES)) {
            if (sabotage != null) {
                execute(candidate.target(), sabotage);
            }
            return new DiffRunner().run(baseline.target(), candidate.target(), Scenarios.shop());
        }
    }

    private static void execute(Target target, String sql) {
        try (Connection connection = DriverManager.getConnection(
                target.jdbcUrl(), target.username(), target.password());
                Statement statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
        catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
}
