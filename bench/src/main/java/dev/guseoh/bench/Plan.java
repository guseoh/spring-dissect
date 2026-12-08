package dev.guseoh.bench;

import java.time.Duration;

/** 측정 길이. smoke는 하네스와 가설 확인용이며 그 수치는 기록하지 않는다. */
record Plan(String name, int repeats, Duration warmup, Duration latency, Duration throughput, int concurrency) {

    static Plan full() {
        return new Plan("full", 3, Duration.ofSeconds(10), Duration.ofSeconds(20), Duration.ofSeconds(10), 32);
    }

    static Plan smoke() {
        return new Plan("smoke", 1, Duration.ofSeconds(2), Duration.ofSeconds(2), Duration.ofSeconds(2), 32);
    }
}
