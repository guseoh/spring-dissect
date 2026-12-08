package dev.guseoh.difftest;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class ComparisonTest {

    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void ignoresFieldOrderButNotArrayOrder() {
        assertThat(diff("{\"a\":1,\"b\":2}", "{\"b\":2,\"a\":1}")).isNull();
        assertThat(diff("{\"items\":[1,2]}", "{\"items\":[2,1]}"))
                .isEqualTo(new Difference("$.items[0]", "1", "2"));
    }

    @Test
    void reportsMissingFieldsTypesAndLengths() {
        assertThat(diff("{\"a\":null}", "{}")).isEqualTo(new Difference("$.a", "null", "(없음)"));
        assertThat(diff("{\"a\":1}", "{\"a\":\"1\"}")).isEqualTo(new Difference("$.a", "1", "\"1\""));
        assertThat(diff("[1]", "[1,2]")).isEqualTo(new Difference("$.length", "1", "2"));
    }

    @Test
    void comparesStatusAndHeadersBeforeTheBody() {
        Response ok = new Response(200, "application/json", "", json.readTree("{}"));

        assertThat(DiffRunner.compare(ok, new Response(500, "application/json", "", json.readTree("[]"))))
                .isEqualTo(new Difference("HTTP 상태", "200", "500"));
        assertThat(DiffRunner.compare(ok, new Response(200, "text/plain", "", json.readTree("{}"))).where())
                .isEqualTo("Content-Type");
        assertThat(DiffRunner.compare(ok, new Response(200, "application/json", "/x", json.readTree("{}"))).where())
                .isEqualTo("Location");
    }

    @Test
    void escapesReportContent() {
        assertThat(HtmlReport.escape("<script>\"&")).isEqualTo("&lt;script&gt;&quot;&amp;");
    }

    private Difference diff(String baseline, String candidate) {
        return JsonDiff.first("$", json.readTree(baseline), json.readTree(candidate)).orElse(null);
    }
}
