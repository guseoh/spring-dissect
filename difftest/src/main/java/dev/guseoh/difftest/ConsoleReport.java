package dev.guseoh.difftest;

import lombok.RequiredArgsConstructor;

/** 터미널 출력. {@code NO_COLOR}가 있으면 색을 쓰지 않는다. */
final class ConsoleReport {

    private ConsoleReport() {
    }

    static String render(DiffReport report, boolean color) {
        Paint paint = new Paint(color);
        String rule = paint.dim("  " + "─".repeat(72)) + "\n";
        StringBuilder out = new StringBuilder("\n  ").append(paint.bold("difftest")).append("  ")
                .append(report.baselineName()).append(paint.dim("  vs  ")).append(report.candidateName()).append('\n')
                .append(rule)
                .append(paint.dim("   #  METHOD  PATH                            BASE  CAND  RESULT\n"));
        int number = 1;
        for (DiffReport.StepResult result : report.steps()) {
            Step step = result.step();
            String path = step.path().length() > 30 ? step.path().substring(0, 29) + "~" : step.path();
            String verdict = !result.executed() ? paint.dim("SKIP")
                    : result.matched() ? paint.green("OK  ") : paint.red("DIFF");
            out.append(String.format("  %2d  %-6s  %-30s  %4s  %4s  %s  %s%n", number++, step.method(), path,
                    result.executed() ? result.baseline().status() : "-",
                    result.executed() ? result.candidate().status() : "-", verdict, paint.dim(step.title())));
            if (result.difference() != null) {
                appendDifference(out, paint, result.difference());
            }
        }
        out.append(rule);
        if (report.tables().isEmpty()) {
            out.append(paint.dim("  DB  비교하지 않음 (HTTP에서 갈라짐)\n"));
        }
        for (DiffReport.TableResult table : report.tables()) {
            out.append(String.format("  DB  %-12s %6d rows  %s%n", table.table(), table.baselineRows(),
                    table.difference() == null ? paint.green("OK") : paint.red("DIFF")));
            if (table.difference() != null) {
                appendDifference(out, paint, table.difference());
            }
        }
        String tables = report.tables().isEmpty() ? "테이블 비교 안 함"
                : "테이블 " + report.matchedTables() + "/" + report.tables().size();
        String summary = String.format("  %s  요청 %d/%d 일치 · %s · %.1fs", report.passed() ? "PASS" : "FAIL",
                report.matchedSteps(), report.steps().size(), tables, report.elapsed().toMillis() / 1000.0);
        return out.append(rule).append(report.passed() ? paint.green(summary) : paint.red(summary)).append('\n')
                .toString();
    }

    private static void appendDifference(StringBuilder out, Paint paint, Difference difference) {
        out.append("      ").append(paint.red("└ " + difference.where())).append('\n')
                .append("          기준선  ").append(difference.baseline()).append('\n')
                .append("          대안    ").append(difference.candidate()).append('\n');
    }

    @RequiredArgsConstructor
    private static final class Paint {

        private final boolean enabled;

        String bold(String text) {
            return wrap("1", text);
        }

        String dim(String text) {
            return wrap("2", text);
        }

        String green(String text) {
            return wrap("32", text);
        }

        String red(String text) {
            return wrap("31", text);
        }

        private String wrap(String code, String text) {
            return enabled ? "\u001B[" + code + "m" + text + "\u001B[0m" : text;
        }
    }
}
