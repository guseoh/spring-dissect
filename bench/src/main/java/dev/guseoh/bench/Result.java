package dev.guseoh.bench;

import java.time.Instant;
import java.util.List;

/** 원시 결과. 반복별 값을 그대로 담고, 요약은 읽는 쪽에서 계산한다. */
record Result(Instant startedAt, Environment environment, Plan plan, List<Workload.Request> sqlProbes,
        List<Repeat> repeats) {

    /** {@code hostCpuPercent}는 이 반복을 시작하기 직전 장비 전체의 CPU 사용률이다. */
    record Repeat(double hostCpuPercent, double startupMillis, double idleMiB, double loadedMiB,
            List<Measured> workloads) {
    }

    record Measured(String workload, int ratePerSecond, long statementsPerRequest, LoadGenerator.Latency latency,
            LoadGenerator.Throughput throughput) {
    }

    /** 하나라도 바쁜 상태에서 시작했으면 수치를 비교 기준으로 쓰지 않는다. */
    boolean busyHost() {
        return repeats.stream().anyMatch(repeat -> repeat.hostCpuPercent() >= HostLoad.QUIET_PERCENT);
    }

    String hostCpu() {
        return repeats.stream().map(repeat -> Math.round(repeat.hostCpuPercent()) + "%")
                .collect(java.util.stream.Collectors.joining(", "));
    }

    int errors() {
        return repeats.stream().flatMap(repeat -> repeat.workloads().stream())
                .mapToInt(measured -> measured.latency().errors() + measured.throughput().errors()).sum();
    }
}
