# difftest

기준선과 대안에 **같은 요청을 같은 순서로** 보내고, 처음 갈라지는 지점을 찾는다.
이 비교를 통과하지 못한 대안의 성능 수치는 인정하지 않는다.

![재고 하나를 바꾼 대안을 비교한 리포트. 12번 요청의 $.stock에서 갈라져 이후 단계는 실행하지 않았다.](../docs/assets/difftest-report.png)

<sub>`--demo-diff` 실행 결과. 일치한 단계는 화면에서 생략했다.</sub>

## 실행

Docker가 필요하다. 아직 대안 엔진이 없어 기준선끼리 비교한다.

```bash
./gradlew :difftest:run                          # 터미널 요약 + HTML 리포트
./gradlew :difftest:run --args=--demo-diff       # 불일치 화면 보기
```

HTML 리포트는 `difftest/build/reports/difftest/index.html`에 생긴다.

## 비교하는 것

1. 새 DB 두 개에 같은 시드를 넣고 앱을 하나씩 띄운다.
2. [`Scenarios.shop()`](src/main/java/dev/guseoh/difftest/Scenarios.java)의 15개 요청을 보낸다.
3. 요청마다 상태 코드, Content-Type, `Location`, 응답 JSON을 비교한다. 객체의 필드 순서는 무시하고
   배열 순서는 비교한다. 여기서 갈라지면 멈춘다.
4. 모두 같으면 `customer`, `product`, `orders`, `order_item`의 모든 행을 비교한다.

실행 중에 생긴 `createdAt`만 `<now>`로 가린다.

## 한계

- 준비한 요청에서 같다는 뜻이며 모든 입력에 대한 증명이 아니다.
- 요청을 하나씩 보내므로 [재고 갱신 유실](../apps/baseline-shop/STUDY.md#재고-갱신-유실) 같은 동시성 결함은 잡지 못한다.
- DB 비교 대상 테이블이 고정돼 있다. 대안이 스키마를 바꾸면 `DbSnapshot`을 함께 고쳐야 한다.
