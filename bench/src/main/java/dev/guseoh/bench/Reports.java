package dev.guseoh.bench;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** 터미널 · Markdown · HTML. 세 곳 모두 같은 {@link Summary}에서 만든다. */
final class Reports {

    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private static final String CAVEATS_NOTE = "⚠는 반복 간 편차(최대 − 최소)가 중앙값의 10%를 넘는 값이다.";

    private static final String BUSY_NOTE =
            "장비가 바쁜 상태(CPU 30% 이상 또는 여유 메모리 2 GiB 미만)에서 측정했다. 수치를 비교 기준으로 쓰지 않는다.";

    private static final String[] CAVEATS = {
            "부하 생성기, 앱, PostgreSQL(Docker)이 같은 장비에서 돈다. 절대값이 아니라 같은 조건의 비교에 쓴다.",
            "RPS는 동시 32의 닫힌 루프에서 얻은 처리량이고, 지연은 별도로 고정 도착률에서 계획 시각부터 잰다.",
            "스타트업은 마이그레이션이 끝난 DB에서 프로세스 시작부터 첫 health 200까지다.",
            "메모리는 JVM 옵션에 따라 달라진다. Windows에서는 working set이다.",
    };

    private Reports() {
    }

    static String console(Summary summary, Result result) {
        StringBuilder out = new StringBuilder("\n  bench  baseline-shop  (" + result.plan().name() + ", "
                + result.plan().repeats() + "회, commit " + commit(result.environment()) + ")\n\n");
        out.append(format("  startup %s ms   idle %s MiB   after load %s MiB%n%n", value(summary.startupMillis(), 0),
                value(summary.idleMiB(), 0), value(summary.loadedMiB(), 0)));
        out.append("  측정 직전 " + result.hostStates() + (result.busyHost() ? "  (바쁜 장비: 비교 기준으로 쓰지 않음)" : "")
                + "\n\n");
        out.append("  WORKLOAD                    SQL     RPS   RATE   p50 ms   p95 ms   p99 ms  ERR\n");
        for (Summary.Row row : summary.rows()) {
            out.append(format("  %-26s %4d %7.0f %6d %8.1f %8.1f %8.1f %4d%n", row.workload(),
                    row.statementsPerRequest(), row.requestsPerSecond().median(), row.ratePerSecond(),
                    row.p50().median(), row.p95().median(), row.p99().median(), row.errors()));
        }
        return out.toString();
    }

    static String markdown(Summary summary, Result result) {
        Environment env = result.environment();
        StringBuilder out = new StringBuilder("# baseline-shop 측정 " + TIME.format(result.startedAt()) + "\n\n");
        out.append("| 항목 | 값 |\n|---|---|\n")
                .append("| 커밋 | `").append(commit(env)).append("` |\n")
                .append("| CPU | ").append(env.cpu()).append(" (논리 ").append(env.cores()).append("코어), ")
                .append(env.memoryGiB()).append(" GiB |\n")
                .append("| OS | ").append(env.os()).append(" |\n")
                .append("| JDK · 옵션 | ").append(env.jdk()).append(", `").append(env.jvmOptions()).append("` |\n")
                .append("| DB | ").append(Database.IMAGE).append(" (Docker, fsync on), 고정 시드 `V2__seed.sql` |\n")
                .append("| 측정 직전 장비 | ").append(result.hostStates()).append(" |\n")
                .append("| 계획 | ").append(plan(result.plan())).append(" |\n")
                .append("| 실행 | `./gradlew :bench:run` |\n\n");
        if (result.busyHost()) {
            out.append("> ⚠ ").append(BUSY_NOTE).append("\n\n");
        }
        out.append("## 프로세스 (중앙값, 괄호는 최소–최대)\n\n| 지표 | 값 |\n|---|---:|\n")
                .append("| 스타트업 (ms) | ").append(detail(summary.startupMillis(), 0)).append(" |\n")
                .append("| 유휴 메모리 (MiB) | ").append(detail(summary.idleMiB(), 0)).append(" |\n")
                .append("| 부하 후 메모리 (MiB) | ").append(detail(summary.loadedMiB(), 0)).append(" |\n\n");
        out.append("## 요청 (중앙값, 괄호는 최소–최대)\n\n")
                .append("| 요청 | SQL/요청 | 최대 RPS | 도착률 | p50 ms | p95 ms | p99 ms | 지연 표본 | 오류 |\n")
                .append("|---|---:|---:|---:|---:|---:|---:|---:|---:|\n");
        for (Summary.Row row : summary.rows()) {
            out.append("| `").append(row.workload()).append("` | ").append(row.statementsPerRequest()).append(" | ")
                    .append(detail(row.requestsPerSecond(), 0)).append(" | ").append(row.ratePerSecond()).append("/s | ")
                    .append(detail(row.p50(), 1)).append(" | ").append(detail(row.p95(), 1)).append(" | ")
                    .append(detail(row.p99(), 1)).append(" | ").append(row.samples()).append(" | ")
                    .append(row.errors()).append(" |\n");
        }
        out.append("\n").append(CAVEATS_NOTE).append("\n\n## 읽을 때 주의\n\n");
        for (String caveat : CAVEATS) {
            out.append("- ").append(caveat).append('\n');
        }
        out.append(format("- 부하 생성기의 전송 지연 p99는 최대 %.1f ms였다. 이 값은 위 지연에 포함돼 있다.%n",
                summary.rows().stream().mapToDouble(Summary.Row::worstSendLagP99).max().orElse(0)));
        return out.toString();
    }

    static String html(Summary summary, Result result) {
        StringBuilder out = new StringBuilder("""
                <!DOCTYPE html>
                <html lang="ko">
                <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'">
                <title>bench report</title>
                <style>
                """).append(stylesheet()).append("</style>\n</head>\n<body>\n<main>\n");
        out.append("<header><div><p class=\"kicker\">spring-dissect / bench</p><h1>baseline-shop</h1></div><div class=\"tag\">")
                .append(escape(result.plan().name())).append(" · ").append(result.plan().repeats()).append("회 · ")
                .append(escape(commit(result.environment()))).append("</div></header>\n");
        if ("smoke".equals(result.plan().name())) {
            out.append("<p class=\"notice\">스모크 실행이다. 하네스 확인용이며 이 수치는 기록하지 않는다.</p>\n");
        }
        if (result.busyHost()) {
            out.append("<p class=\"notice\">").append(BUSY_NOTE).append(" 측정 직전 ")
                    .append(escape(result.hostStates())).append("</p>\n");
        }
        out.append("<section class=\"stats\">")
                .append(card("스타트업", value(summary.startupMillis(), 0), "ms"))
                .append(card("유휴 메모리", value(summary.idleMiB(), 0), "MiB"))
                .append(card("부하 후 메모리", value(summary.loadedMiB(), 0), "MiB"))
                .append(card("오류", "" + result.errors(), "건"))
                .append("</section>\n");
        double fastest = summary.rows().stream().mapToDouble(row -> row.requestsPerSecond().median()).max().orElse(1);
        double slowest = summary.rows().stream().mapToDouble(row -> row.p99().median()).max().orElse(1);
        out.append("<h2>요청별 결과</h2>\n<table><thead><tr><th>요청</th><th>SQL</th><th>최대 RPS</th>")
                .append("<th>p99 ms</th><th>p50 / p95</th></tr></thead><tbody>\n");
        for (Summary.Row row : summary.rows()) {
            out.append("<tr><td><code>").append(escape(row.workload())).append("</code><small>")
                    .append(row.ratePerSecond()).append("/s · 표본 ").append(row.samples()).append("</small></td><td>")
                    .append(row.statementsPerRequest()).append("</td><td>")
                    .append(bar(value(row.requestsPerSecond(), 0), row.requestsPerSecond().median() / fastest, "rps"))
                    .append("</td><td>").append(bar(value(row.p99(), 1), row.p99().median() / slowest, "p99"))
                    .append("</td><td>").append(value(row.p50(), 1)).append(" / ").append(value(row.p95(), 1))
                    .append("</td></tr>\n");
        }
        out.append("</tbody></table>\n<footer><p>").append(CAVEATS_NOTE).append("</p>");
        for (String caveat : CAVEATS) {
            out.append("<p>").append(escape(caveat)).append("</p>");
        }
        Environment env = result.environment();
        return out.append("<p>").append(escape(env.cpu() + " · 논리 " + env.cores() + "코어 · " + env.memoryGiB()
                + " GiB · " + env.os() + " · " + env.jdk() + " " + env.jvmOptions() + " · "
                + TIME.format(result.startedAt()))).append("</p></footer>\n</main>\n</body>\n</html>\n").toString();
    }

    private static String commit(Environment env) {
        return env.commit() + (env.dirty() ? " + 커밋 안 된 변경" : "");
    }

    private static String plan(Plan plan) {
        return plan.name() + ": " + plan.repeats() + "회 반복, 요청마다 워밍업 " + plan.warmup().toSeconds()
                + "초 → 지연 " + plan.latency().toSeconds() + "초 → 처리량 " + plan.throughput().toSeconds() + "초";
    }

    private static String value(Stats.Spread spread, int digits) {
        return format("%." + digits + "f", spread.median()) + (spread.unstable() ? " ⚠" : "");
    }

    private static String detail(Stats.Spread spread, int digits) {
        String pattern = "%." + digits + "f";
        return value(spread, digits) + " (" + format(pattern, spread.min()) + "–" + format(pattern, spread.max()) + ")";
    }

    private static String format(String pattern, Object... arguments) {
        return String.format(Locale.ROOT, pattern, arguments);
    }

    private static String card(String name, String value, String unit) {
        return "<div><small>" + name + "</small><strong>" + escape(value) + " <em>" + unit + "</em></strong></div>";
    }

    private static String bar(String label, double ratio, String kind) {
        return "<span>" + escape(label) + "</span><i class=\"" + kind + "\" style=\"width:"
                + format("%.0f", Math.max(1, ratio * 100)) + "%\"></i>";
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static String stylesheet() {
        try (InputStream css = Reports.class.getResourceAsStream("/report.css")) {
            return new String(css.readAllBytes(), StandardCharsets.UTF_8);
        }
        catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
