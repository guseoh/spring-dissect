package dev.guseoh.difftest;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * HTTP에서 갈라지면 거기서 멈춘다. 그 뒤 단계는 {@code baseline == null}이고 {@code tables}는 비어 있다.
 */
public record DiffReport(String baselineName, String candidateName, Instant startedAt, Duration elapsed,
        List<StepResult> steps, List<TableResult> tables) {

    public record StepResult(Step step, Response baseline, Response candidate, Difference difference) {

        public boolean executed() {
            return baseline != null;
        }

        public boolean matched() {
            return executed() && difference == null;
        }
    }

    public record TableResult(String table, int baselineRows, int candidateRows, Difference difference) {
    }

    public boolean passed() {
        return matchedSteps() == steps.size() && !tables.isEmpty() && matchedTables() == tables.size();
    }

    public long matchedSteps() {
        return steps.stream().filter(StepResult::matched).count();
    }

    public long matchedTables() {
        return tables.stream().filter(table -> table.difference() == null).count();
    }
}
