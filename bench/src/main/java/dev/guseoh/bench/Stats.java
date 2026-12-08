package dev.guseoh.bench;

import java.util.Arrays;

final class Stats {

    private Stats() {
    }

    /** nearest-rank 백분위수. */
    static double percentileMillis(long[] nanos, int percentile) {
        long[] sorted = nanos.clone();
        Arrays.sort(sorted);
        int rank = (int) Math.ceil(percentile / 100.0 * sorted.length);
        return sorted[Math.max(0, rank - 1)] / 1e6;
    }

    /** 반복 측정의 중앙값과 최소 · 최대. */
    record Spread(double median, double min, double max) {

        static Spread of(double... values) {
            double[] sorted = values.clone();
            Arrays.sort(sorted);
            int middle = sorted.length / 2;
            double median = sorted.length % 2 == 1 ? sorted[middle] : (sorted[middle - 1] + sorted[middle]) / 2;
            return new Spread(median, sorted[0], sorted[sorted.length - 1]);
        }

        /** 반복 간 편차가 중앙값의 10%를 넘으면 숫자를 그대로 믿지 않는다. */
        boolean unstable() {
            return median > 0 && (max - min) / median > 0.10;
        }
    }
}
