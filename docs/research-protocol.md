# 검증 · 측정 · 학습 프로토콜

## 검증

- **차분**: 동일 연산열 · HTTP 요청을 기준선과 대안에 재생해 상태 코드, 응답 본문, DB 최종 행이
  처음 갈라지는 지점을 찾는다.
- **속성 · 퍼징**: 시드를 고정하고 최소 실패 입력(shrunk counterexample)을 보존한다.
- **장애 · 동시성**: 시간 · 난수 주입, 배리어, 장애 주입으로 동시성과 복구 경계를 확인한다.

## 2단 측정

1. **탐색 스모크 (5초 이내)**: 연산 · SQL 카운터, 단축 JMH/부하로 가설을 빠르게 반복한다.
2. **정식 측정 (확정 시 1회)**: 동일 SHA · JDK · 옵션 · 시드에서 비교군을 교차 실행한다.
   - **JMH**: fork 3, warmup 5, measurement 5, iteration 1초. Blackhole이나 반환값으로 데드 코드
     제거를 막고 fork 편차를 기록한다.
   - **서비스 · DB 부하**: 계획 전송 시각과 실제 전송 시각을 구분해 Coordinated Omission을 피한다.
     p50 · p95 · p99, 표본 수, 오류율, 타임아웃, 독립 3회 반복을 보고한다.

## `STUDY.md` 양식

| 섹션 | 내용 |
|---|---|
| 1. 관찰한 현상과 핵심 결론 | 병목 · 장애, 비교 수치, 성립 조건과 한계 |
| 2. 내부 구조와 설계 이유 | 기준선이 왜 이렇게 설계되었는지, 대안의 핵심 코드 (커밋 SHA 링크) |
| 3. 실행 흐름과 반례 | 대표 입력의 상태 전이, 보장이 깨지는 반례 (표 · Mermaid) |
| 4. 트레이드오프와 측정 결과 | 얻은 것과 잃은 것, 재현 명령 · 환경, 실제 구현과 1:1 대조 |
| 5. 핵심 요약과 다음 질문 | 내 언어의 한 문단 요약, 능동 확인에서 짚은 점, 다음 질문 |

## OpenJDK 참조 기준

기준 태그는 `jdk-25+36`. 실제 연구 때는 로컬 실행 JDK 태그를 함께 기록한다.

| 자체 구현 | OpenJDK 참조 | 대조 포인트 |
|---|---|---|
| 동적 배열 | [ArrayList](https://github.com/openjdk/jdk/blob/jdk-25%2B36/src/java.base/share/classes/java/util/ArrayList.java) | `add`, `grow`의 확장 트리거와 복사, 용량 전략 |
| 원형 큐 | [ArrayDeque](https://github.com/openjdk/jdk/blob/jdk-25%2B36/src/java.base/share/classes/java/util/ArrayDeque.java) | 래핑 후 확장 시 논리적 순서 보존 |
| 해시 테이블 | [HashMap](https://github.com/openjdk/jdk/blob/jdk-25%2B36/src/java.base/share/classes/java/util/HashMap.java) | `putVal`, `resize`, 트리화, 재배치 |
| 동시성 맵 | [ConcurrentHashMap](https://github.com/openjdk/jdk/blob/jdk-25%2B36/src/java.base/share/classes/java/util/concurrent/ConcurrentHashMap.java) | 빈 버킷 CAS, 버킷 `synchronized`, `CounterCell` |
| 이진 힙 | [PriorityQueue](https://github.com/openjdk/jdk/blob/jdk-25%2B36/src/java.base/share/classes/java/util/PriorityQueue.java) | `offer`, `poll`, `siftDown`, 동률 처리 |
| 정렬 인덱스 | [TreeMap](https://github.com/openjdk/jdk/blob/jdk-25%2B36/src/java.base/share/classes/java/util/TreeMap.java) | `fixAfterInsertion` 회전 · 재색칠, 범위 질의 |
