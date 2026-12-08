# 연구 로드맵 및 진행 상태

- **구현 상태**: `계획 → 구현·스모크 → difftest·측정 완료` (중대형 엔진은 `설계`, `분리 검수` 포함)
- **학습 상태**: `대기 → 코드 해부 → 능동 확인 → 정리 완료` (최종 전환은 사용자만)

| 주제 | 축 | 구현 상태 | 학습 상태 | STUDY | 다음 행동 |
|---|---|---|---|---|---|
| `apps/baseline-shop` | Top | 구현·스모크 (API · 시드) | 대기 | [STUDY](../apps/baseline-shop/STUDY.md) | 데스크탑에서 [정식 측정](../bench/README.md#정식-측정-절차) |
| `bench/` | 검증 | 구현·스모크 | 대기 | - | 정식 측정 |
| `difftest/` | 검증 | 구현·스모크 (기준선 자체 비교) | 대기 | - | 첫 대안 엔진 연결 |

## 단계

| 단계 | 목표 | 산출물 | 완료 기준 |
|---|---|---|---|
| **Phase 0** | 최소 기준선과 검증 뼈대 | 문서, `apps/baseline-shop`, `difftest/`, `bench/` | 기준선 기동 + 첫 SQL · 스타트업 · RSS · p99 기록 |
| **Phase 1** | 첫 Bottom ↔ Top 사이클 | `engines/orm-persistence`, `core-cs/dynamic-array`, `core-cs/hash-table` | `difftest` 통과 + Before/After + Kata 통과 + 첫 `STUDY.md` |
| **Phase 2** | 핵심 계층 교체 | `engines/di-aot`, `engines/web-runtime`, `core-cs/concurrency-primitives` | 계층 교체별 스타트업 · 메모리 · RPS · p99 비교표 |
| **Phase 3** | 스토리지 · 인프라 심화 | `engines/storage-kv`, 캐시 + Singleflight, Outbox 중 관심 순 | 장애 주입 복구 검증 + 원장 누적 |

## Phase 0 남은 일

- [x] 저장소 뼈대, 문서, CI
- [x] `apps/baseline-shop` 기동 뼈대와 공통 PostgreSQL
- [x] 고정 HTTP API 계약
- [x] 고정 시드 데이터
- [x] `difftest/` 최소 시나리오 재생기
- [x] `bench/` 최소 측정 스크립트
- [ ] 첫 SQL · 스타트업 · RSS · p99 기준 수치

## 확장 연구 메뉴판

호기심이 생기면 독립 항목으로 추가한다: NIO 프레임 전송기(역압), 일관 해싱, Circuit Breaker,
고정 리더 복제, Java 부분집합 타입 검사기, 바이트코드 인터프리터, 메모리 질의 실행기, 문서 검색(BM25/벡터).
