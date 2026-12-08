package dev.guseoh.difftest;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** 같은 시나리오를 두 대상에 순서대로 재생하고, 처음 갈라지는 지점을 찾는다. */
public final class DiffRunner {

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final JsonMapper json = JsonMapper.builder().build();

    public DiffReport run(Target baseline, Target candidate, List<Step> scenario) {
        Instant started = Instant.now();
        List<DiffReport.StepResult> steps = new ArrayList<>();
        boolean diverged = false;
        for (Step step : scenario) {
            if (diverged) {
                steps.add(new DiffReport.StepResult(step, null, null, null));
                continue;
            }
            Response left = send(baseline, step, started);
            Response right = send(candidate, step, started);
            Difference difference = compare(left, right);
            diverged = difference != null;
            steps.add(new DiffReport.StepResult(step, left, right, difference));
        }
        List<DiffReport.TableResult> tables = diverged ? List.of() : DbSnapshot.TABLES.stream()
                .map(table -> DbSnapshot.compare(table, DbSnapshot.read(baseline, table, started),
                        DbSnapshot.read(candidate, table, started)))
                .toList();
        return new DiffReport(baseline.name(), candidate.name(), started,
                Duration.between(started, Instant.now()), steps, tables);
    }

    static Difference compare(Response baseline, Response candidate) {
        if (baseline.status() != candidate.status()) {
            return new Difference("HTTP 상태", "" + baseline.status(), "" + candidate.status());
        }
        if (!Objects.equals(baseline.mediaType(), candidate.mediaType())) {
            return new Difference("Content-Type", baseline.mediaType(), candidate.mediaType());
        }
        if (!Objects.equals(baseline.location(), candidate.location())) {
            return new Difference("Location", baseline.location(), candidate.location());
        }
        return JsonDiff.first("$", baseline.body(), candidate.body()).orElse(null);
    }

    private Response send(Target target, Step step, Instant started) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(target.baseUrl() + step.path()))
                .timeout(Duration.ofSeconds(30))
                .header("Content-Type", "application/json")
                .method(step.method(), step.body() == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(step.body()))
                .build();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            String mediaType = response.headers().firstValue("Content-Type")
                    .map(value -> value.split(";")[0].trim()).orElse("");
            return new Response(response.statusCode(), mediaType,
                    response.headers().firstValue("Location").orElse(""), parse(response.body(), started));
        }
        catch (IOException e) {
            throw new IllegalStateException(step.method() + " " + step.path() + " failed on " + target.name(), e);
        }
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    private JsonNode parse(String body, Instant started) {
        try {
            JsonNode node = json.readTree(body);
            maskNewTimestamps(node, started);
            return node;
        }
        catch (JacksonException e) {
            return json.getNodeFactory().stringNode(body);
        }
    }

    /** 실행 중에 생긴 {@code createdAt}만 가린다. 시드의 시각은 그대로 비교한다. */
    private void maskNewTimestamps(JsonNode node, Instant started) {
        if (node instanceof ObjectNode object && object.has("createdAt")) {
            try {
                if (!Instant.parse(object.get("createdAt").asString()).isBefore(started)) {
                    object.put("createdAt", "<now>");
                }
            }
            catch (DateTimeParseException ignored) {
                // 형식이 깨졌으면 가리지 않고 차이로 드러나게 둔다.
            }
        }
        node.forEach(child -> maskNewTimestamps(child, started));
    }
}
