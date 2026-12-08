<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/banner-dark.svg">
    <img src="docs/assets/banner-light.svg" width="760" alt="spring-dissect: Web, DI, AOP, ORM, DB, Cache, Storage 계층을 해부하는 연구소">
  </picture>
</p>

<p align="center"><b>하나의 Spring Boot 앱을 계층별로 뜯어내고, 갈아끼우고, 측정한다.</b></p>

<p align="center">
  <a href="https://github.com/guseoh/spring-dissect/actions/workflows/ci.yml"><img src="https://github.com/guseoh/spring-dissect/actions/workflows/ci.yml/badge.svg?branch=main" alt="CI"></a>
  <img src="https://img.shields.io/badge/status-phase%200-red.svg" alt="status: phase 0">
</p>

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/stack-dark.png">
    <img src="docs/assets/stack.png" width="1000" alt="Java 25 LTS, Spring Boot 4.2.0, Tomcat 11.0, Hibernate 7.4, PostgreSQL 18, Gradle 9.9.3, JUnit 6.1, Testcontainers 2.0">
  </picture>
</p>

**목차** · [소개](#소개) · [연구 지도](#연구-지도) · [검증과 측정](#검증과-측정) · [로드맵](#로드맵) · [문서](#문서)

## 소개

**실제 기준선 앱 하나를 중심에 두고**, 그 안의 계층(Web · DI · AOP · ORM · DB · 캐시 · 저장소)을
하나씩 대안으로 교체하거나 직접 구현하며, 그 아래의 CS · JVM 원리까지 **양방향**으로 해부하는
개인 엔지니어링 연구소입니다. Spring을 대체하려는 것이 아니라, 왜 그렇게 설계되었는지 알기 위해
바꿔 봅니다.

| 원칙 | 의미 |
|---|---|
| **구조 → 이유 → 트레이드오프 → 수치/반례** | 가설 기각이나 "개선 효과 없음"도 유효한 결과입니다. |
| **Bottom ↔ Top 양방향** | 위에서 만난 병목은 바닥까지 내려가고, 바닥에서 만든 부품은 위로 올립니다. |
| **정직한 검증** | `difftest`를 통과하지 못한 구현의 성능 수치는 인정하지 않습니다. |
| **직관과 재현 근거** | 외우는 대신 `STUDY.md`와 실행 가능한 테스트에 근거를 남깁니다. |
| **구현 완료 ≠ 학습 완료** | 에이전트가 구현을 끝내도, 직접 확인하기 전까지는 학습 완료가 아닙니다. |

## 연구 지도

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/lab-map-dark.png">
    <img src="docs/assets/lab-map.png" width="1000" alt="요청은 Client에서 Tomcat, Spring MVC, Hibernate, HikariCP를 거쳐 PostgreSQL로 흐른다. engines의 계획 모듈이 각 계층을 대체하고, core-cs의 계획 모듈이 engines에 부품을 제공한다.">
  </picture>
</p>

완주 목록이 아니라, 병목이나 호기심이 생긴 지점에서 위아래로 뻗어 나가는 지도입니다.

### Top-down · 계층 교체 (`engines/`)

| 계층 | 기준선의 문제 | 대안 · 자체 구현 | 검증 포인트 |
|---|---|---|---|
| **DI & 스타트업** | 클래스패스 스캔, 리플렉션, CGLIB | 수동 팩토리 ↔ 런타임 DI ↔ 컴파일 타임 팩토리 | 순환 참조 검출 시점, 스타트업, RSS |
| **AOP & 트랜잭션** | 프록시 내부 호출, 전파 오용 | 데코레이터, `TransactionTemplate` | 커밋 · 롤백 경계, 풀 고갈 |
| **Web & 스레드** | 플랫폼 스레드 풀, 블로킹 호출 | MVC ↔ Virtual Threads ↔ WebFlux | RPS, p99, RSS |
| **ORM & 영속성** | N+1, 메모리 페이징, OSIV | Fetch 전략, DTO, 경량 Unit of Work | SQL 횟수, 할당량, 커넥션 점유 |
| **DB 동시성** | 풀 스캔, OFFSET, 무잠금 차감 | 커버링 인덱스, Keyset, 락 전략 | `EXPLAIN ANALYZE`, 재고 불변식 |
| **캐시 · 메시징 · 저장소** | DB 직접 조회, 커밋 후 직접 발행 | Singleflight, Outbox, KV + WAL | 동시 미스, 유실 · 중복, `fsync` 비용 |

### Bottom-up · CS · JVM 코어 (`core-cs/`)

| 영역 | 연구 주제 |
|---|---|
| **컬렉션 · 자료구조** | 동적 배열과 캐시 지역성, `ArrayList` vs `LinkedList`, 박싱 할당 |
| **해시 · 동시성 맵** | 충돌과 트리화, `equals`/`hashCode` 반례, `ConcurrentHashMap` |
| **큐 · 힙 · 트리** | 원형 큐, 이진 힙, 정렬 트리를 직접 구현하고 OpenJDK와 대조 |
| **Java 언어 내부** | 문자열 연결, 예외 비용, Reflection vs `MethodHandle`, 직렬화, Zero-copy |
| **JVM · 동시성** | 락 · CAS, False Sharing, 스레드 풀 포화, `ScopedValue`, G1 vs ZGC |

핵심 로직(10~30줄)은 **Kata**로 직접 채웁니다. 실패하는 테스트를 먼저 두고 통과시킵니다.

## 검증과 측정

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/verification-dark.png">
    <img src="docs/assets/verification.png" width="1000" alt="기준선과 대안에 같은 요청을 보내 difftest로 비교한다. 일치하면 bench와 STUDY.md로 진행하고, 불일치하면 compat-ledger.md에 갭을 기록한다.">
  </picture>
</p>

| 구성 | `difftest` | 스타트업 | RSS 메모리 | RPS / p99 | SQL 수 |
|---|---|---:|---:|---:|---:|
| [`apps/baseline-shop`](apps/baseline-shop/STUDY.md) (기준선) | 기준 | 미측정 | 미측정 | 미측정 | **102** (주문 20건 목록) |

실행하지 않은 수치는 적지 않습니다. 수치에는 커밋 SHA, JDK 옵션, 입력 · 시드, 실행 명령,
**효과가 사라지는 조건**을 함께 남깁니다.

> [!NOTE]
> DB I/O가 지배적인 요청이나 충분히 워밍업된 JIT 핫 루프에서는 프레임워크 계층 최적화의 이점이
> 작아집니다. 효과가 없었던 조건과 기각된 가설도 똑같이 기록합니다.

## 로드맵

| 단계 | 목표 | 만들 모듈 | 상태 |
|---|---|---|---|
| **Phase 0** | 기준선 + 검증 골격 + 첫 기준 수치 | `apps/baseline-shop`, `difftest/`, `bench/` | 진행 중 |
| **Phase 1** | 첫 Bottom ↔ Top 사이클 | `engines/orm-persistence`, `core-cs/dynamic-array`, `core-cs/hash-table` | 계획 |
| **Phase 2** | 핵심 계층 교체 | `engines/di-aot`, `engines/web-runtime`, `core-cs/concurrency-primitives` | 계획 |
| **Phase 3** | 스토리지 · 인프라 심화 | `engines/storage-kv`, 캐시, Outbox | 계획 |

`engines/aop-tx`와 `fuzz/`는 필요할 때 추가합니다. 착수하지 않은 모듈은 폴더도 만들지 않습니다.

## 문서

| 문서 | 내용 |
|---|---|
| [bench](bench/README.md) | 측정 방법과 한계 |
| [difftest](difftest/README.md) | 기준선 ↔ 대안 비교 방법, 리포트 화면, 한계 |
| [baseline-shop STUDY](apps/baseline-shop/STUDY.md) | API 계약, 시드, 관찰한 병목, 남긴 결함 |
| [로드맵](docs/roadmap.md) | 주제별 구현 상태, 학습 상태, 다음 행동 |
| [호환성 · 벤치마크 원장](docs/compat-ledger.md) | 통과율, 알려진 갭, 측정 기록 |
| [검증 · 측정 프로토콜](docs/research-protocol.md) | 측정 방법, `STUDY.md` 양식, OpenJDK 참조 |
| [AGENTS.md](AGENTS.md) | 코딩 에이전트 작업 규칙 |

<sub>도식은 <a href="https://github.com/caru-ini/stack-diagram">stack-diagram</a>으로 생성했습니다. 원본은 <a href="docs/diagrams">docs/diagrams</a>에 있습니다. 각 로고는 해당 소유자의 상표입니다.</sub>
