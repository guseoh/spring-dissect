# AGENTS.md

코딩 에이전트(Codex, Antigravity, Claude Code 등)가 이 저장소에서 지킬 규칙.
에이전트는 구현 · 하네스 · 측정을 맡고, 관찰 · 핵심 로직 · 설계 해부 · 트레이드오프 판단은 사용자가 주도한다.

## 핵심 규칙

- **빈 껍데기 금지**: 착수하지 않은 모듈의 폴더, 더미 클래스, 빈 `STUDY.md`를 미리 만들지 않는다.
- **Difftest 선행 게이트**: `difftest/` 또는 참조 모델 차분 테스트를 통과하지 못한 대안의 벤치마크 수치는
  결론으로 채택하지 않는다. 미구현 갭은 `docs/compat-ledger.md`에 적는다.
- **Kata 보호**: `core-cs/` Kata에서는 인터페이스 · 테스트 하네스 · `TODO`만 작성한다.
  사용자가 요청하기 전에 핵심 로직 정답을 채우지 않는다.
- **측정 재현성**: 모든 벤치마크 기록에 커밋 SHA, JDK 버전/옵션, 입력 크기 · 시드, 실행 명령,
  개선 효과가 사라지는 한계 조건을 남긴다.
- **학습 완료 분리**: 에이전트는 `구현 상태`만 갱신할 수 있다. `학습 상태`의 `정리 완료`는
  사용자의 능동 확인 이후에만 바꾼다.
- **가짜 수치 금지**: `README.md`에는 검증이 끝난 결과와 실제로 존재하는 문서 링크만 올린다.

## 진행 방식

작게 만들고 바로 `main`에 반영한다. 저장소를 보면 지금 무엇이 되는지 알 수 있어야 한다.

- **한 커밋 = 동작하는 한 단계.** `./gradlew build`가 통과한 뒤 커밋하고 바로 push한다.
- **Conventional Commits + scope**: `feat(shop): ...`, `test(difftest): ...`, `docs(compat): ...`
- **기록은 코드와 함께**: 상태가 바뀌면 같은 단계에서 `docs/roadmap.md`, `docs/compat-ledger.md`를 갱신한다.
- **push 후 CI 확인**: 실패하면 다음 작업보다 `fix` 커밋을 먼저 한다.
- **가짜 통과 금지**: 테스트를 비활성화해 통과시키지 않는다. 못 한 부분은 갭으로 적는다.
- Kata의 아직 실패하는 테스트는 `kata` 태그로 분리해 기본 빌드를 깨지 않는다.

## 작업 루프

1. **관찰**: 기준선을 먼저 실행해 JFR, SQL 로그, 지연 분포, 실패 반례에서 비용 원인을 찾는다.
2. **구현 · 교체**: `engines/`는 대안을 구현해 `difftest/`, `bench/`에 연결한다.
   `core-cs/`는 실패하는 Kata 테스트를 먼저 커밋한다.
3. **검증**: 동작 일치성 확인 → 5초 이내 스모크 → 결론이 확정되면 정식 측정 1회.
4. **해부 · 확인**: 조건을 하나 비틀거나 의도적 버그를 심어 사용자가 원인을 맞히게 한 뒤
   `STUDY.md`, `docs/compat-ledger.md`, `docs/roadmap.md`, `README.md`를 갱신한다.

중대형 엔진은 구현 세션과 분리된 컨텍스트에서 명세만 보고 반례 · 경계 테스트를 추가하는 독립 검수를 거친다.

## 저장소 구조

| 경로 | 내용 |
|---|---|
| `apps/baseline-shop/` | 공통 기준선 앱. 고정 API 계약 · 고정 시드 · 공통 PostgreSQL |
| `engines/<name>/` | 기준선 계층의 대안 구현 |
| `core-cs/<name>/` | 자료구조 · 동시성 · JVM 코어 |
| `difftest/`, `bench/`, `fuzz/` | 차분 테스트, 벤치마크, 반례 탐색 |
| `docs/` | 로드맵, 원장, 프로토콜 |

새 모듈은 착수할 때 만들고 `settings.gradle`에 등록한다.

## 명령

```bash
docker compose up -d --wait
./gradlew build
./gradlew :apps:baseline-shop:bootRun
./gradlew :difftest:run
./gradlew :bench:run --args=--smoke
```

## 빌드 규칙

- 기본 toolchain은 Java 25. Spring · Hibernate · 바이트코드 도구의 호환성 문제가 있는 모듈만
  모듈 단위로 Java 21을 재정의하고 이유를 남긴다.
- Lombok을 쓴다. 엔티티에는 `@Getter`, `@NoArgsConstructor(access = PROTECTED)`만 두고 `@Data`, `@Setter`는 쓰지 않는다.
  생성자 주입은 `@RequiredArgsConstructor`, DTO는 `record`. `core-cs/` Kata에는 쓰지 않는다.
- 테스트는 JUnit Jupiter. DB가 필요한 테스트는 Testcontainers PostgreSQL을 쓴다.
