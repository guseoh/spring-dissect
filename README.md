<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/assets/banner-dark.svg">
    <img src="docs/assets/banner-light.svg" width="760" alt="spring-dissect: Web, DI, AOP, ORM, DB, Cache, Storage 계층을 해부하는 연구소">
  </picture>
</p>

<p align="center"><b>하나의 Spring Boot 앱을 계층별로 뜯어내고, 갈아끼우고, 측정한다.</b></p>

<p align="center">
  <a href="https://github.com/guseoh/spring-dissect/actions/workflows/ci.yml"><img src="https://github.com/guseoh/spring-dissect/actions/workflows/ci.yml/badge.svg?branch=main" alt="CI"></a>
  <img src="https://img.shields.io/badge/Java-25%20LTS-orange.svg?logo=openjdk&logoColor=white" alt="Java 25 LTS">
  <img src="https://img.shields.io/badge/Spring%20Boot-4.2-6DB33F.svg?logo=springboot&logoColor=white" alt="Spring Boot 4.2">
  <img src="https://img.shields.io/badge/Gradle-9.9-02303A.svg?logo=gradle&logoColor=white" alt="Gradle 9.9">
  <img src="https://img.shields.io/badge/status-phase%200-red.svg" alt="status: phase 0">
</p>

> **현재 상태: Phase 0 (연구소 뼈대).** 기준선 앱 [`apps/baseline-shop`](apps/baseline-shop)은
> PostgreSQL에 연결해 기동하는 빈 Spring Boot 앱입니다. 도메인 API, 시드 데이터, `difftest/`,
> `bench/`, 대안 엔진은 **아직 없습니다.** 측정한 수치도 없습니다.
> 무엇이 어디까지 왔는지는 [로드맵](docs/roadmap.md)에 있습니다.

## Contents

- [What is this?](#what-is-this)
- [Getting started](#getting-started)
- [Benchmarks](#benchmarks)
- [무엇을 뜯어보는가](#무엇을-뜯어보는가)
- [Where the gains are small](#where-the-gains-are-small)
- [Module map](#module-map)
- [Compatibility ledger](#compatibility-ledger)
- [Roadmap](#roadmap)
- [Documentation](#documentation)
- [FAQ](#faq)

## What is this?

흩어진 학습 예제 모음이나 교과서 요약집이 아닙니다. **실제 기준선 앱 하나를 중심에 두고**, 그 안의
계층(Web · DI · AOP · ORM · DB · 캐시 · 저장소)을 하나씩 대안으로 교체하거나 직접 구현하며,
그 아래의 CS · JVM 원리까지 **양방향**으로 해부하는 개인 엔지니어링 연구소입니다.

검증 방식은 [rlaope/spring-ultrafast](https://github.com/rlaope/spring-ultrafast)의
`difftest` · `compat` · `bench` · `fuzz`를 Java/Spring에 맞춰 적용합니다.

```mermaid
flowchart TB
    APP["apps/baseline-shop<br/>Spring Boot · Tomcat · JPA · HikariCP"]
    ENG["engines/<br/>계층별 대안 · 자체 구현"]
    CS["core-cs/<br/>자료구조 · 동시성 · JVM"]
    CHECK["difftest/ → bench/<br/>동작이 같은지 먼저, 수치는 그다음"]

    APP -- "Top-down: 프로파일링으로 병목 발견" --> ENG
    CS -- "Bottom-up: 직접 구현한 부품 연결" --> ENG
    ENG -- "바닥 원리가 궁금해지면" --> CS
    ENG --> CHECK
    APP --> CHECK
```

### 5가지 연구 원칙

1. **구조 → 설계 이유 → 트레이드오프 → 수치/반례.** 가설 기각이나 "개선 효과 없음"도 유효한 결과입니다.
2. **Bottom ↔ Top 양방향.** 위에서 만난 병목은 바닥까지 내려가고, 바닥에서 만든 부품은 위로 올립니다.
3. **정직한 검증.** `difftest`를 통과하지 못한 구현의 성능 수치는 인정하지 않습니다.
4. **암기보다 직관과 재현 근거.** 세부 근거는 `STUDY.md`와 실행 가능한 테스트에 남깁니다.
5. **구현 완료 ≠ 학습 완료.** 에이전트가 구현을 끝내도, 직접 확인하기 전까지는 학습 완료가 아닙니다.

## Getting started

JDK 25와 Docker가 필요합니다. Gradle은 포함된 wrapper를 사용합니다.

```bash
git clone https://github.com/guseoh/spring-dissect.git
cd spring-dissect

docker compose up -d --wait               # PostgreSQL
./gradlew :apps:baseline-shop:bootRun     # 기준선 앱
curl localhost:8080/actuator/health       # {"status":"UP", ...}
```

```bash
./gradlew build                           # 전체 테스트 (Testcontainers, Docker 필요)
```

Windows PowerShell에서는 `./gradlew` 대신 `.\gradlew.bat`, `curl` 대신 `curl.exe`를 씁니다.

## Benchmarks

**아직 측정한 수치가 없습니다.** 실행하지 않은 수치는 적지 않습니다.

| 구성 | `difftest` | 스타트업 | RSS 메모리 | RPS / p99 | SQL 수 |
|---|---|---:|---:|---:|---:|
| `apps/baseline-shop` (기준선) | 기준 | 미측정 | 미측정 | 미측정 | 미측정 |

모든 수치는 `difftest` 통과 후 동일 장비 · 교차 실행으로 측정하며, 커밋 SHA, JDK 버전/옵션,
입력 크기 · 시드, 실행 명령, **효과가 사라지는 조건**을 함께 남깁니다.
방법은 [검증 · 측정 프로토콜](docs/research-protocol.md)에 있습니다.

## 무엇을 뜯어보는가

완주 목록이 아니라, 병목이나 호기심이 생긴 지점에서 위아래로 뻗어 나가는 **연구 지도**입니다.

### Top-down: 계층 교체 (`engines/`)

| 계층 | 기준선의 구조와 문제 | 대안 · 자체 구현 | 검증 포인트 |
|---|---|---|---|
| **DI & 스타트업** | 클래스패스 스캔, 리플렉션 빈 조립, CGLIB | 수동 팩토리 ↔ 런타임 DI ↔ Annotation Processor 컴파일 타임 팩토리 | 순환 참조 검출 시점, 스타트업, RSS |
| **AOP & 트랜잭션** | 동적 프록시, 내부 호출 · 전파 오용 | 데코레이터/코드 생성, `TransactionTemplate`, `REQUIRES_NEW` 풀 데드락 재현 | 커밋 · 롤백 경계, 풀 고갈, 호출 오버헤드 |
| **Web & 스레드** | Tomcat 플랫폼 스레드 풀, 블로킹 클라이언트 | MVC ↔ Virtual Threads ↔ WebFlux | 동일 하류 지연에서 RPS, p99, RSS |
| **ORM & 영속성** | N+1, 메모리 페이징, OSIV, `IDENTITY` batch | Fetch 전략, DTO 프로젝션, 자체 경량 Unit of Work | SQL 횟수, 할당량, 커넥션 점유 시간 |
| **DB 인덱스 · 동시성** | 풀 스캔, OFFSET 페이징, 무잠금 재고 차감 | 커버링 인덱스, Keyset 페이징, 비관적/낙관적/분산 락 | `EXPLAIN ANALYZE`, 재고 불변식, p99 |
| **캐시 · 메시징 · 저장소** | DB 직접 조회, 커밋 후 직접 발행 | Singleflight, Transactional Outbox, 로그 구조 KV + WAL | 동시 미스 수, 유실 · 중복 범위, `fsync` 비용 |

### Bottom-up: CS · JVM 코어 (`core-cs/`)

| 영역 | 연구 주제 |
|---|---|
| **컬렉션 · 자료구조** | 동적 배열과 캐시 지역성, `ArrayList` vs `LinkedList`, 박싱 할당 |
| **해시 · 동시성 맵** | 충돌과 트리화, `equals`/`hashCode` 반례, `ConcurrentHashMap`의 CAS · 부분 락 |
| **큐 · 힙 · 트리** | 원형 큐, 이진 힙, 정렬 트리를 직접 구현하고 OpenJDK와 대조 |
| **Java 언어 내부** | 문자열 연결, 예외 비용, Reflection vs `MethodHandle`, 직렬화, Zero-copy |
| **JVM · 동시성** | 락 · CAS, False Sharing, 스레드 풀 포화, `ThreadLocal` vs `ScopedValue`, G1 vs ZGC |

핵심 로직(10~30줄)은 **Kata**로 직접 채웁니다. 실패하는 테스트를 먼저 두고 통과시킵니다.

## Where the gains are small

- **DB I/O가 지배적인 요청.** 쿼리에 수 ms를 쓰면 마이크로초 단위의 프레임워크 최적화는 잘 보이지 않습니다.
- **워밍업된 JIT 핫 루프.** HotSpot C2는 충분히 빠릅니다. 차이가 워밍업 구간에만 있을 수 있습니다.
- **생태계와 유지보수.** 직접 만든 경량 엔진은 학습용 대안이며 Spring의 대체재가 아닙니다.

개선이 큰 조건뿐 아니라 **효과가 사라지는 조건과 기각된 가설**도 똑같이 기록합니다.

## Module map

실제로 착수한 모듈만 만들고 `settings.gradle`에 등록합니다. 빈 껍데기는 두지 않습니다.

| 모듈 | 역할 | 상태 |
|---|---|---|
| [`apps/baseline-shop`](apps/baseline-shop) | 모든 Top-down 실험의 공통 기준선 | **뼈대** |
| `difftest/` | 기준선 ↔ 대안의 HTTP 응답 · DB 최종 상태 대조 | 계획 (Phase 0) |
| `bench/` | 스타트업 · RSS · RPS · p99 · SQL 수 비교 | 계획 (Phase 0) |
| `engines/orm-persistence` | JPA 튜닝 ↔ 경량 Unit of Work / JDBC | 계획 (Phase 1) |
| `core-cs/dynamic-array`, `core-cs/hash-table` | 첫 Bottom-up 해부 | 계획 (Phase 1) |
| `engines/di-aot`, `engines/web-runtime` | 컴파일 타임 DI, 스레드 모델 비교 | 계획 (Phase 2) |
| `core-cs/concurrency-primitives` | 락 · CAS · False Sharing | 계획 (Phase 2) |
| `engines/storage-kv` | 로그 구조 KV + WAL / 그룹 커밋 | 계획 (Phase 3) |
| `engines/aop-tx` | 프록시 · 전파 · 커넥션 경계 | 계획 (시점 미정) |
| `fuzz/` | jqwik / Jazzer 반례 탐색 | 계획 (필요할 때) |

## Compatibility ledger

대안 구현이 기준선과 **같게 동작하는지**가 정답 기준입니다. 통과율과 알려진 갭은
[`docs/compat-ledger.md`](docs/compat-ledger.md)에서 관리합니다. 아직 대안 구현이 없습니다.

## Roadmap

| 단계 | 목표 | 상태 |
|---|---|---|
| **Phase 0** 연구소 뼈대 | 최소 기준선 + 차분 · 벤치마크 골격 + 첫 기준 수치 | 진행 중 |
| **Phase 1** 첫 Bottom ↔ Top 사이클 | ORM 병목 개선 + 동적 배열 · 해시 테이블 | 계획 |
| **Phase 2** 핵심 계층 교체 | 컴파일 타임 DI, 스레드 모델, 동시성 코어 | 계획 |
| **Phase 3** 스토리지 · 인프라 | KV + WAL, 캐시, Outbox | 계획 |

## Documentation

- [연구 로드맵과 진행 상태](docs/roadmap.md)
- [호환성 · 벤치마크 원장](docs/compat-ledger.md)
- [검증 · 측정 · 학습 프로토콜](docs/research-protocol.md)
- [코딩 에이전트 작업 규칙](AGENTS.md)

작성이 끝난 `STUDY.md`만 여기에 색인합니다. 아직 없습니다.

## FAQ

**Spring을 대체하려는 프로젝트인가요?**
아닙니다. Spring이 왜 이렇게 설계되었는지 알기 위해 일부 계층을 바꿔 보는 연구소입니다.

**spring-ultrafast와 무엇이 다른가요?**
spring-ultrafast는 Spring 프로그래밍 모델을 Rust로 재구현합니다. 이 저장소는 JVM에 머물면서
계층을 하나씩 바꾸고 비교합니다. 검증 방식만 참고합니다.

**효과가 없었던 실험도 남기나요?**
남깁니다. "효과 없음"과 기각된 가설도 조건 · 재현 명령과 함께 기록합니다.
