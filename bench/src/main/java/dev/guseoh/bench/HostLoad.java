package dev.guseoh.bench;

import java.lang.management.ManagementFactory;
import java.time.Duration;
import java.util.Locale;

import com.sun.management.OperatingSystemMXBean;

/** 다른 프로세스가 CPU를 쓰거나 메모리가 모자랄 때 잰 값은 대상의 성능이 아니다. */
final class HostLoad {

    static final double MAX_CPU_PERCENT = 30;
    static final double MIN_FREE_GIB = 2;

    private static final Duration SAMPLE = Duration.ofSeconds(5);

    private HostLoad() {
    }

    record Sample(double cpuPercent, double freeGiB) {

        boolean quiet() {
            return cpuPercent < MAX_CPU_PERCENT && freeGiB >= MIN_FREE_GIB;
        }

        @Override
        public String toString() {
            return String.format(Locale.ROOT, "CPU %.0f%%, 여유 %.1f GiB", cpuPercent, freeGiB);
        }
    }

    /** 장비가 조건을 채울 때까지 최대 {@code patience}만큼 기다리고 마지막 값을 돌려준다. */
    static Sample awaitQuiet(Duration patience) throws InterruptedException {
        OperatingSystemMXBean os = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        long deadline = System.nanoTime() + patience.toNanos();
        while (true) {
            os.getCpuLoad();
            Thread.sleep(SAMPLE);
            Sample sample = new Sample(os.getCpuLoad() * 100, os.getFreeMemorySize() / (double) (1L << 30));
            if (sample.quiet() || System.nanoTime() > deadline) {
                return sample;
            }
            System.out.println("  장비가 바쁘다 (" + sample + "). 기다린다.");
        }
    }
}
