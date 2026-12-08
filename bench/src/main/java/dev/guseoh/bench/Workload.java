package dev.guseoh.bench;

import java.util.List;
import java.util.function.IntFunction;

/**
 * 요청 하나의 모양과 지연을 잴 때의 고정 도착률. {@code request}는 요청 번호만으로 결정되므로
 * 비교 대상마다 같은 순서의 같은 요청을 받는다.
 */
public record Workload(String name, int ratePerSecond, IntFunction<Request> request) {

    public record Request(String method, String path, String body) {

        static Request get(String path) {
            return new Request("GET", path, null);
        }
    }

    /** 쓰기 부하는 DB를 바꾸므로 마지막에 둔다. */
    static List<Workload> shop() {
        return List.of(
                new Workload("GET /api/products/{id}", 200, i -> Request.get("/api/products/" + spread(i))),
                new Workload("GET /api/products?size=20", 100, i -> Request.get("/api/products?size=20&page=" + i % 50)),
                new Workload("GET /api/orders?size=20", 5, i -> Request.get("/api/orders?size=20&page=" + i % 50)),
                new Workload("POST /api/orders", 30, i -> new Request("POST", "/api/orders",
                        "{\"customerId\":" + (1 + i % 100) + ",\"items\":[{\"productId\":" + spread(i)
                                + ",\"quantity\":1}]}")));
    }

    /** 1~1000을 고르게 도는 고정 순열. */
    static int spread(int i) {
        return 1 + Math.floorMod(i * 389, 1000);
    }
}
