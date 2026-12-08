package dev.guseoh.bench;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** 두 가지 부하: 고정 도착률(지연 측정)과 닫힌 루프(최대 처리량). */
final class LoadGenerator implements AutoCloseable {

    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
            .connectTimeout(Duration.ofSeconds(5)).build();
    private final String baseUrl;

    LoadGenerator(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    record Latency(int samples, int errors, double p50Millis, double p95Millis, double p99Millis,
            double sendLagP99Millis) {
    }

    record Throughput(double requestsPerSecond, int errors) {
    }

    /**
     * 정해진 시각에 요청을 보낸다. 앞 요청이 느려도 다음 요청을 미루지 않고, 지연은 실제 전송 시각이
     * 아니라 <b>계획한 시각</b>부터 잰다(Coordinated Omission 회피).
     */
    Latency fixedRate(Workload workload, Duration duration) {
        int total = Math.toIntExact(workload.ratePerSecond() * duration.toMillis() / 1000);
        long interval = 1_000_000_000L / workload.ratePerSecond();
        long[] latencies = new long[total];
        long[] lags = new long[total];
        AtomicInteger errors = new AtomicInteger();
        try (ExecutorService senders = Executors.newVirtualThreadPerTaskExecutor()) {
            long start = System.nanoTime();
            for (int i = 0; i < total; i++) {
                long intended = start + i * interval;
                sleepUntil(intended);
                int number = i;
                senders.execute(() -> {
                    lags[number] = System.nanoTime() - intended;
                    if (!send(workload.request().apply(number))) {
                        errors.incrementAndGet();
                    }
                    latencies[number] = System.nanoTime() - intended;
                });
            }
        }
        return new Latency(total, errors.get(), Stats.percentileMillis(latencies, 50),
                Stats.percentileMillis(latencies, 95), Stats.percentileMillis(latencies, 99),
                Stats.percentileMillis(lags, 99));
    }

    Throughput closedLoop(Workload workload, int concurrency, Duration duration) {
        AtomicInteger numbers = new AtomicInteger();
        AtomicInteger succeeded = new AtomicInteger();
        AtomicInteger errors = new AtomicInteger();
        long start = System.nanoTime();
        long deadline = start + duration.toNanos();
        try (ExecutorService senders = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int worker = 0; worker < concurrency; worker++) {
                senders.execute(() -> {
                    while (System.nanoTime() < deadline) {
                        (send(workload.request().apply(numbers.getAndIncrement())) ? succeeded : errors)
                                .incrementAndGet();
                    }
                });
            }
        }
        return new Throughput(succeeded.get() / ((System.nanoTime() - start) / 1e9), errors.get());
    }

    boolean send(Workload.Request request) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + request.path()))
                .timeout(Duration.ofSeconds(10));
        if (request.body() != null) {
            builder.header("Content-Type", "application/json")
                    .method(request.method(), HttpRequest.BodyPublishers.ofString(request.body()));
        }
        try {
            return http.send(builder.build(), HttpResponse.BodyHandlers.discarding()).statusCode() / 100 == 2;
        }
        catch (IOException e) {
            return false;
        }
        catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private static void sleepUntil(long nanoTime) {
        long remaining = nanoTime - System.nanoTime();
        if (remaining > 0) {
            try {
                Thread.sleep(Duration.ofNanos(remaining));
            }
            catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(e);
            }
        }
    }

    @Override
    public void close() {
        http.close();
    }
}
