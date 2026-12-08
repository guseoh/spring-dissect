package dev.guseoh.bench;

import java.lang.management.ManagementFactory;
import java.time.Duration;

import com.sun.management.OperatingSystemMXBean;

/** 다른 프로세스가 CPU를 쓰는 중에 잰 값은 대상의 성능이 아니다. */
final class HostLoad {

    static final double QUIET_PERCENT = 30;

    private static final Duration SAMPLE = Duration.ofSeconds(5);
    private static final Duration PATIENCE = Duration.ofMinutes(3);

    private HostLoad() {
    }

    /** 장비가 한가해질 때까지 기다리고 마지막 사용률(%)을 돌려준다. 끝내 바빠도 측정은 하되 결과에 남긴다. */
    static double awaitQuiet() throws InterruptedException {
        OperatingSystemMXBean os = (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();
        long deadline = System.nanoTime() + PATIENCE.toNanos();
        while (true) {
            os.getCpuLoad();
            Thread.sleep(SAMPLE);
            double percent = os.getCpuLoad() * 100;
            if (percent < QUIET_PERCENT || System.nanoTime() > deadline) {
                return percent;
            }
            System.out.printf("  장비가 바쁘다 (CPU %.0f%%). 기다린다.%n", percent);
        }
    }
}
