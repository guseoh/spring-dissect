# baseline-shop

모든 Top-down 실험의 공통 기준선. 표준 Spring Boot(Tomcat · JPA · HikariCP · PostgreSQL)이며,
이후 실험에서 고칠 결함을 **의도적으로** 그대로 둔다.

## 1. 관찰한 현상

커밋 `638dd1b`, 새 DB(시드 직후), 요청 1회당 Hibernate가 실행한 SQL 수.

| 요청 | SQL 수 | 구성 |
|---|---:|---|
| `GET /api/products?size=20` | 2 | 페이지 1 + count 1 |
| `GET /api/products/1` | 1 | |
| `GET /api/orders?size=20` | **102** | 페이지 1 + count 1 + items 20 + 고객 20 + 상품 60 |
| `GET /api/orders?size=100` | **502** | 페이지 1 + count 1 + items 100 + 고객 100 + 상품 300 |
| `GET /api/orders/1` | 6 | 주문 1 + items 1 + 고객 1 + 상품 3 |
| `POST /api/orders` (상품 3개) | 11 | 조회 4 + 주문 insert 1 + 항목 insert 3 + 재고 update 3 |

목록 SQL은 `2 + 5 × size`로 늘었다. 한 페이지의 고객과 상품이 모두 다를 때의 값이며, 겹치면
1차 캐시 덕분에 줄어든다. SQL 수만 셌고 지연 시간은 아직 측정하지 않았다.

재현: PostgreSQL을 띄우고 앱을 `--logging.level.org.hibernate.SQL=debug`로 실행해 요청당 로그를 센다.

## 2. 고정 API 계약

| 요청 | 성공 | 실패 |
|---|---|---|
| `GET /api/products?page=0&size=20` | 200, id 오름차순 | 400 (`size` 1~100, `page` 0 이상) |
| `GET /api/products/{id}` | 200 | 404 |
| `GET /api/orders?page=0&size=20` | 200, id 내림차순 | 400 |
| `GET /api/orders/{id}` | 200 | 404 |
| `POST /api/orders` | 201 + `Location` | 400, 404 (고객 · 상품), 409 (재고 부족, 전체 롤백) |

```json
{"customerId": 1, "items": [{"productId": 10, "quantity": 3}]}
```

오류 본문은 RFC 9457 `ProblemDetail`이다. `createdAt`은 주문 시각이라 실행마다 달라지므로
차분 비교에서 정규화해야 한다. 계약의 검증 코드는
[BaselineShopApplicationTests](src/test/java/dev/guseoh/shop/BaselineShopApplicationTests.java)다.

## 3. 시드 데이터

난수 없이 [V2__seed.sql](src/main/resources/db/migration/V2__seed.sql)로 생성한다.
고객 100, 상품 1,000(재고 각 1,000), 주문 2,000, 주문 항목 6,000.

## 4. 의도적으로 남긴 결함

| 결함 | 위치 | 다룰 곳 |
|---|---|---|
| N+1 지연 로딩 | `OrderService.list` | `engines/orm-persistence` |
| OSIV `true` | `application.yml` | `engines/orm-persistence` |
| `IDENTITY` 키 (insert batch 불가) | 모든 엔티티 | `engines/orm-persistence` |
| OFFSET 페이징 | 목록 API | DB 인덱스 · 페이징 실험 |
| 외래 키 컬럼 인덱스 없음 | `V1__schema.sql` | DB 인덱스 · 페이징 실험 |
| 잠금 없는 재고 차감 (갱신 유실 가능) | `Product.decreaseStock` | 동시성 실험. **동시 주문 반례는 아직 재현하지 않았다** |
