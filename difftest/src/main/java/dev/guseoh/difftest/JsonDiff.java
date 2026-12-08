package dev.guseoh.difftest;

import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;

import tools.jackson.databind.JsonNode;

/** 두 JSON에서 처음 다른 경로를 찾는다. 객체의 필드 순서는 무시하고 배열 순서는 비교한다. */
final class JsonDiff {

    private static final String MISSING = "(없음)";

    private JsonDiff() {
    }

    static Optional<Difference> first(String path, JsonNode baseline, JsonNode candidate) {
        if (baseline.isObject() && candidate.isObject()) {
            Set<String> names = new LinkedHashSet<>(baseline.propertyNames());
            names.addAll(candidate.propertyNames());
            for (String name : names) {
                String child = path + "." + name;
                if (!baseline.has(name) || !candidate.has(name)) {
                    return Optional.of(new Difference(child, text(baseline.get(name)), text(candidate.get(name))));
                }
                Optional<Difference> found = first(child, baseline.get(name), candidate.get(name));
                if (found.isPresent()) {
                    return found;
                }
            }
            return Optional.empty();
        }
        if (baseline.isArray() && candidate.isArray()) {
            for (int i = 0; i < Math.min(baseline.size(), candidate.size()); i++) {
                Optional<Difference> found = first(path + "[" + i + "]", baseline.get(i), candidate.get(i));
                if (found.isPresent()) {
                    return found;
                }
            }
            return baseline.size() == candidate.size() ? Optional.empty()
                    : Optional.of(new Difference(path + ".length", "" + baseline.size(), "" + candidate.size()));
        }
        return baseline.equals(candidate) ? Optional.empty()
                : Optional.of(new Difference(path, text(baseline), text(candidate)));
    }

    private static String text(JsonNode node) {
        return node == null ? MISSING : node.toString();
    }
}
