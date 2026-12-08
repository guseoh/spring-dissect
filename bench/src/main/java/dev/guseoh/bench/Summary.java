package dev.guseoh.bench;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToDoubleFunction;

/** 반복 결과를 중앙값 · 범위로 접는다. */
record Summary(Stats.Spread startupMillis, Stats.Spread idleMiB, Stats.Spread loadedMiB, List<Row> rows) {

    record Row(String workload, int ratePerSecond, long statementsPerRequest, int samples, int errors,
            Stats.Spread requestsPerSecond, Stats.Spread p50, Stats.Spread p95, Stats.Spread p99,
            double worstSendLagP99) {
    }

    static Summary of(Result result) {
        List<Result.Repeat> repeats = result.repeats();
        List<Row> rows = new ArrayList<>();
        for (int i = 0; i < repeats.getFirst().workloads().size(); i++) {
            int index = i;
            List<Result.Measured> measured = repeats.stream().map(repeat -> repeat.workloads().get(index)).toList();
            Result.Measured first = measured.getFirst();
            rows.add(new Row(first.workload(), first.ratePerSecond(), first.statementsPerRequest(),
                    measured.stream().mapToInt(m -> m.latency().samples()).sum(),
                    measured.stream().mapToInt(m -> m.latency().errors() + m.throughput().errors()).sum(),
                    spread(measured, m -> m.throughput().requestsPerSecond()),
                    spread(measured, m -> m.latency().p50Millis()),
                    spread(measured, m -> m.latency().p95Millis()),
                    spread(measured, m -> m.latency().p99Millis()),
                    measured.stream().mapToDouble(m -> m.latency().sendLagP99Millis()).max().orElse(0)));
        }
        return new Summary(spread(repeats, Result.Repeat::startupMillis), spread(repeats, Result.Repeat::idleMiB),
                spread(repeats, Result.Repeat::loadedMiB), rows);
    }

    private static <T> Stats.Spread spread(List<T> items, ToDoubleFunction<T> value) {
        return Stats.Spread.of(items.stream().mapToDouble(value).toArray());
    }
}
