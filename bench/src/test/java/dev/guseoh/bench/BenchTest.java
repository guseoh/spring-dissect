package dev.guseoh.bench;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.IntStream;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;

class BenchTest {

    @Test
    void usesNearestRankPercentiles() {
        long[] oneToHundredMillis = IntStream.rangeClosed(1, 100).mapToLong(i -> i * 1_000_000L).toArray();

        assertThat(Stats.percentileMillis(oneToHundredMillis, 50)).isEqualTo(50);
        assertThat(Stats.percentileMillis(oneToHundredMillis, 99)).isEqualTo(99);
    }

    @Test
    void flagsUnstableRepeats() {
        assertThat(Stats.Spread.of(100, 104, 102).unstable()).isFalse();
        assertThat(Stats.Spread.of(100, 130, 102))
                .satisfies(spread -> assertThat(spread.median()).isEqualTo(102))
                .satisfies(spread -> assertThat(spread.unstable()).isTrue());
    }

    @Test
    void treatsLowMemoryAsABusyHost() {
        assertThat(new HostLoad.Sample(10, 4).quiet()).isTrue();
        assertThat(new HostLoad.Sample(10, 1).quiet()).isFalse();
        assertThat(new HostLoad.Sample(80, 4).quiet()).isFalse();
    }

    @Test
    void productIdsStayInTheSeedRange() {
        assertThat(IntStream.range(0, 5000).map(Workload::spread)).allMatch(id -> id >= 1 && id <= 1000);
    }

    /** 서버가 밀리면 대기 시간이 지연에 드러나야 한다. 응답을 기다렸다 보내면 20ms 근처로만 보인다. */
    @Test
    void measuresFromTheIntendedSendTime() throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        ExecutorService single = Executors.newSingleThreadExecutor();
        server.setExecutor(single);
        server.createContext("/", exchange -> {
            try {
                Thread.sleep(20);
            }
            catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            exchange.sendResponseHeaders(200, -1);
            exchange.close();
        });
        server.start();
        try (LoadGenerator load = new LoadGenerator("http://127.0.0.1:" + server.getAddress().getPort())) {
            Workload workload = new Workload("slow", 100, i -> Workload.Request.get("/"));

            LoadGenerator.Latency latency = load.fixedRate(workload, Duration.ofSeconds(1));

            // 초당 50건밖에 못 받는 서버에 100건을 보냈으므로 마지막 요청은 약 1초를 기다린다.
            assertThat(latency.samples()).isEqualTo(100);
            assertThat(latency.errors()).isZero();
            assertThat(latency.p99Millis()).isGreaterThan(500);
        }
        finally {
            server.stop(0);
            single.shutdownNow();
        }
    }
}
