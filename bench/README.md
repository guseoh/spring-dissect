# bench

대상 jar를 별도 JVM으로 띄워 스타트업, 메모리, SQL 수, 처리량, 지연을 잰다.
[`difftest`](../difftest/README.md)를 통과한 구성만 비교한다.

## 실행

Docker가 필요하다. 정식 측정은 10분 안팎이며 다른 작업을 멈추고 돌린다.

```bash
./gradlew :bench:run                     # 정식: 3회 반복, bench/results/에 기록
./gradlew :bench:run --args=--smoke      # 하네스 확인용, 기록하지 않음
```

HTML 리포트는 `bench/build/bench/index.html`에 생긴다.

## 재는 방법

| 지표 | 방법 |
|---|---|
| 스타트업 | 프로세스 시작 → 첫 `/actuator/health` 200 (마이그레이션이 끝난 DB) |
| 메모리 | 유휴(기동 5초 뒤)와 부하 후의 RSS. Windows는 working set |
| SQL/요청 | 요청 1건 동안 `pg_stat_statements`에 잡힌 DML 문 수 |
| 지연 p50 · p95 · p99 | 고정 도착률. 실제 전송이 아니라 **계획한 시각**부터 잰다 (Coordinated Omission 회피) |
| 최대 RPS | 동시 32의 닫힌 루프 |

- 반복마다 시드 DB를 복제해 같은 상태에서 시작한다. PostgreSQL은 `fsync`를 켠 채로 둔다.
- 반복 직전 장비 CPU가 30% 아래로 내려가기를 최대 3분 기다리고, 그 값을 결과에 남긴다.
- 중앙값과 최소–최대를 보고하며 편차가 중앙값의 10%를 넘으면 ⚠를 붙인다.
- 오류가 1건이라도 있으면 결과를 기록하지 않는다.

## 한계

- 부하 생성기, 앱, DB가 한 장비를 나눠 쓴다.
- 도착률은 [`Workload`](src/main/java/dev/guseoh/bench/Workload.java)에 고정돼 있다. 대상이 그보다 느리면
  지연은 대기열 길이를 보여 줄 뿐이다.
