package dev.guseoh.difftest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import dev.guseoh.shop.BaselineShopApplication;

import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * {@code ./gradlew :difftest:run}. 아직 대안 엔진이 없어 기준선끼리 비교한다.
 * {@code --args=--demo-diff}는 대안 DB의 재고 하나를 바꿔 불일치 화면을 보여 준다.
 */
public final class DifftestMain {

    private DifftestMain() {
    }

    public static void main(String[] args) throws IOException, SQLException {
        boolean demo = List.of(args).contains("--demo-diff");
        DiffReport report;
        try (PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine")) {
            postgres.start();
            try (ShopApp baseline = ShopApp.start("baseline-shop", BaselineShopApplication.class, postgres);
                    ShopApp candidate = ShopApp.start(demo ? "재고를 바꾼 데모 대안" : "baseline-shop",
                            BaselineShopApplication.class, postgres)) {
                if (demo) {
                    changeStock(candidate.target());
                }
                report = new DiffRunner().run(baseline.target(), candidate.target(), Scenarios.shop());
            }
        }
        Path html = Path.of("build", "reports", "difftest", "index.html").toAbsolutePath();
        Files.createDirectories(html.getParent());
        Files.writeString(html, HtmlReport.render(report));

        System.out.println(ConsoleReport.render(report, System.getenv("NO_COLOR") == null));
        System.out.println("  HTML 리포트: " + html.toUri());
        System.exit(report.passed() || demo ? 0 : 1);
    }

    private static void changeStock(Target target) throws SQLException {
        try (Connection connection = DriverManager.getConnection(
                target.jdbcUrl(), target.username(), target.password());
                Statement statement = connection.createStatement()) {
            statement.executeUpdate("update product set stock = 999 where id = 12");
        }
    }
}
