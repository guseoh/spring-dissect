package dev.guseoh.difftest;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/** 외부 자원과 스크립트 없이 열리는 한 장짜리 리포트. */
final class HtmlReport {

    private static final DateTimeFormatter TIME =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(ZoneId.systemDefault());

    private HtmlReport() {
    }

    static String render(DiffReport report) {
        boolean passed = report.passed();
        StringBuilder out = new StringBuilder("""
                <!DOCTYPE html>
                <html lang="ko">
                <head>
                <meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'">
                <title>difftest report</title>
                <style>
                """).append(stylesheet()).append("</style>\n</head>\n<body>\n<main>\n");

        out.append("<header><div><p class=\"kicker\">spring-dissect / difftest</p><h1>")
                .append(escape(report.baselineName())).append(" <span>vs</span> ")
                .append(escape(report.candidateName())).append("</h1></div>")
                .append("<div class=\"verdict ").append(passed ? "ok\">✓ 일치" : "diff\">✕ 불일치")
                .append("</div></header>\n");

        out.append("<div class=\"bar\">");
        report.steps().forEach(result -> out.append("<i class=\"").append(state(result)).append("\"></i>"));
        out.append("</div>\n<section class=\"stats\">")
                .append(stat("일치한 요청", report.matchedSteps() + " / " + report.steps().size()))
                .append(stat("일치한 테이블", report.tables().isEmpty() ? "–"
                        : report.matchedTables() + " / " + report.tables().size()))
                .append(stat("소요 시간", String.format("%.1f초", report.elapsed().toMillis() / 1000.0)))
                .append(stat("실행 시각", TIME.format(report.startedAt())))
                .append("</section>\n<h2>HTTP 요청</h2>\n<section>\n");

        int number = 1;
        for (DiffReport.StepResult result : report.steps()) {
            appendStep(out, number++, result);
        }

        out.append("</section>\n<h2>DB 최종 상태</h2>\n");
        appendTables(out, report);
        return out.append("""
                <footer>
                <p>실행 중에 생긴 <code>createdAt</code>만 <code>&lt;now&gt;</code>로 가리고 나머지는 그대로 비교한다.</p>
                <p>준비한 요청에서 같다는 뜻이며 모든 입력에 대한 증명이 아니다. 요청을 하나씩 보내므로 동시성 결함은 잡지 못한다.</p>
                </footer>
                </main>
                </body>
                </html>
                """).toString();
    }

    private static void appendStep(StringBuilder out, int number, DiffReport.StepResult result) {
        Step step = result.step();
        String state = state(result);
        String label = !result.executed() ? "실행 안 함" : result.matched() ? "일치" : "불일치";
        out.append("<details class=\"").append(state).append('"').append("diff".equals(state) ? " open" : "").append('>')
                .append("<summary><span class=\"no\">").append(number).append("</span>")
                .append("<span class=\"method ").append(step.method()).append("\">").append(step.method()).append("</span>")
                .append("<span class=\"what\"><b>").append(escape(step.title())).append("</b><code>")
                .append(escape(step.path())).append("</code></span><span class=\"codes\">")
                .append(result.executed() ? result.baseline().status() + " · " + result.candidate().status() : "")
                .append("</span>").append(chip(state, label)).append("</summary>\n<div class=\"body\">");
        if (result.difference() != null) {
            out.append(difference(result.difference()));
        }
        if (step.body() != null) {
            out.append("<h3>요청 본문</h3><pre>").append(escape(step.body())).append("</pre>");
        }
        if (result.executed()) {
            out.append("<div class=\"pair\">").append(response("기준선", result.baseline()))
                    .append(response("대안", result.candidate())).append("</div>");
        }
        else {
            out.append("<p class=\"muted\">앞에서 갈라져 실행하지 않았다.</p>");
        }
        out.append("</div></details>\n");
    }

    private static void appendTables(StringBuilder out, DiffReport report) {
        if (report.tables().isEmpty()) {
            out.append("<p class=\"muted\">HTTP에서 갈라져 DB는 비교하지 않았다.</p>\n");
            return;
        }
        out.append("<table><thead><tr><th>테이블</th><th>기준선 행</th><th>대안 행</th><th>결과</th></tr></thead><tbody>\n");
        for (DiffReport.TableResult table : report.tables()) {
            boolean same = table.difference() == null;
            out.append("<tr><td><code>").append(table.table()).append("</code></td><td>").append(table.baselineRows())
                    .append("</td><td>").append(table.candidateRows()).append("</td><td>")
                    .append(chip(same ? "ok" : "diff", same ? "일치" : "불일치")).append("</td></tr>\n");
            if (!same) {
                out.append("<tr><td colspan=\"4\">").append(difference(table.difference())).append("</td></tr>\n");
            }
        }
        out.append("</tbody></table>\n");
    }

    private static String state(DiffReport.StepResult result) {
        return !result.executed() ? "skip" : result.matched() ? "ok" : "diff";
    }

    private static String response(String title, Response response) {
        return "<div><h3>" + title + " 응답 · " + response.status() + "</h3><pre>"
                + escape(response.body().toPrettyString()) + "</pre></div>";
    }

    private static String difference(Difference difference) {
        return "<div class=\"banner\">처음 갈라진 곳 <code>" + escape(difference.where())
                + "</code><dl><dt>기준선</dt><dd>" + escape(difference.baseline()) + "</dd><dt>대안</dt><dd>"
                + escape(difference.candidate()) + "</dd></dl></div>";
    }

    private static String stat(String name, String value) {
        return "<div><small>" + name + "</small><strong>" + escape(value) + "</strong></div>";
    }

    private static String chip(String state, String label) {
        return "<span class=\"chip " + state + "\">" + label + "</span>";
    }

    private static String stylesheet() {
        try (InputStream css = HtmlReport.class.getResourceAsStream("/report.css")) {
            return new String(css.readAllBytes(), StandardCharsets.UTF_8);
        }
        catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
