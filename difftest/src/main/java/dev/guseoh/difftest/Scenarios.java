package dev.guseoh.difftest;

import java.util.Collections;
import java.util.List;

/** 고정 API 계약을 따라가는 시나리오. 순서가 있으며 앞 단계의 DB 변경이 뒤에 영향을 준다. */
public final class Scenarios {

    private static final String ORDERS = "/api/orders";

    private Scenarios() {
    }

    public static List<Step> shop() {
        // 같은 상품 100개씩 11줄 = 1,100개. 재고 1,000을 넘겨 409와 전체 롤백을 만든다.
        String tooMany = "{\"customerId\":2,\"items\":["
                + String.join(",", Collections.nCopies(11, "{\"productId\":12,\"quantity\":100}")) + "]}";
        return List.of(
                Step.get("상품 목록", "/api/products?page=0&size=5"),
                Step.get("상품 단건", "/api/products/1"),
                Step.get("주문 목록", ORDERS + "?page=0&size=10"),
                Step.get("주문 단건", ORDERS + "/1"),
                Step.get("없는 상품", "/api/products/999999"),
                Step.get("범위를 넘은 size", ORDERS + "?size=101"),
                Step.post("주문 생성", ORDERS,
                        "{\"customerId\":1,\"items\":[{\"productId\":10,\"quantity\":3},{\"productId\":11,\"quantity\":1}]}"),
                Step.get("생성한 주문 조회", ORDERS + "/2001"),
                Step.get("차감된 재고", "/api/products/10"),
                Step.post("중복 줄 · 문자열 수량 · 모르는 필드", ORDERS,
                        "{\"customerId\":1,\"coupon\":\"x\",\"items\":[{\"productId\":13,\"quantity\":\"2\"},{\"productId\":13,\"quantity\":1}]}"),
                Step.post("재고 부족", ORDERS, tooMany),
                Step.get("롤백된 재고", "/api/products/12"),
                Step.post("소수 수량", ORDERS, "{\"customerId\":1,\"items\":[{\"productId\":1,\"quantity\":1.9}]}"),
                Step.post("없는 고객", ORDERS, "{\"customerId\":999999,\"items\":[{\"productId\":1,\"quantity\":1}]}"),
                Step.get("주문 목록 재확인", ORDERS + "?page=0&size=3"));
    }
}
