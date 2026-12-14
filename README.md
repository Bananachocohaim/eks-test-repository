# EKS Test Repository

Amazon EKS 배포 및 **관측 가능성(Observability) 스택 실습**을 위한 샘플 애플리케이션입니다. Spring Boot 백엔드와 React 프런트엔드가 Docker 이미지로 패키징되어 GitHub Actions를 통해 Amazon ECR로 올라가고, EKS 클러스터(`my-first-eks`, `ap-southeast-2`)에 배포되어 있습니다. 배포된 애플리케이션을 대상으로 로깅(Loki) · 메트릭(Prometheus/Grafana) · 분산 트레이싱(Tempo) 전체 파이프라인을 직접 구축하는 것이 이 프로젝트의 목표입니다.

## 개발 스펙 (Tech Stack)

| 영역 | 버전 | 비고 |
|---|---|---|
| Backend Framework | **Spring Boot 4.1.2** | Spring Framework 7.0.x 기반 |
| Language | **Java 21 (LTS)** | Virtual Threads(가상 스레드) 사용 (`spring.threads.virtual.enabled: true`) |
| Build Tool (Backend) | Gradle 8.14.3 (Kotlin DSL) | `backend/gradlew` 래퍼 포함 |
| 분산 트레이싱 | **Micrometer Tracing + OTLP** | `spring-boot-starter-opentelemetry`, Tempo로 직접 전송 |
| API 문서화 | **springdoc-openapi 3.2.0** | Swagger UI, `/v3/api-docs` |
| Frontend Framework | **React 19.3** | TypeScript, React Router (`react-router-dom`) |
| Frontend Build Tool | **Vite 8** | |
| Runtime (Frontend) | **Node.js 26 (LTS)** | 개발/빌드 환경 |
| 컨테이너 | Docker (멀티스테이지 빌드) | `backend/Dockerfile`, `frontend/Dockerfile` |
| 이미지 저장소 | Amazon ECR | `eks-test-backend`, `eks-test-frontend` 리포지토리 |
| CI | GitHub Actions | `.github/workflows/ci-build-push.yml` — `main` push 시 빌드/테스트/ECR push |
| 배포 플랫폼 | **Amazon EKS** (`my-first-eks`, ap-southeast-2) | Deployment / Service / Ingress(ALB), 수동 `kubectl apply` (CD 미구축) |
| 로그 수집/저장 | **Fluent Bit + Loki (S3 백엔드)** | |
| 메트릭/대시보드 | **Prometheus + Grafana** (kube-prometheus-stack) | |
| 분산 트레이스 저장 | **Tempo (S3 백엔드)** | |

## 접속 URL

### 로컬 개발 환경

| 화면/API | URL | 설명 |
|---|---|---|
| 프런트엔드 홈 | `http://localhost:5173/` | 백엔드 `/api/hello` 상태 카드 화면 |
| 프런트엔드 /hello | `http://localhost:5173/hello` | React Router로 만든 클라이언트 사이드 라우트 |
| 백엔드 API | `http://localhost:8080/api/hello` | 메시지, 가상 스레드 여부 등을 반환하는 REST API |
| 로깅/트레이싱 테스트 API | `http://localhost:8080/api/log-test` | info/warn/error 로그 + 트레이스 span 생성 |
| **Swagger UI** | `http://localhost:8080/swagger-ui/index.html` | 전체 API 명세를 웹 UI로 확인 |
| OpenAPI 스펙(JSON) | `http://localhost:8080/v3/api-docs` | |
| 백엔드 헬스체크 | `http://localhost:8080/actuator/health` | Spring Boot Actuator |

> 프런트엔드 개발 서버(`npm run dev`)는 `/api` 요청을 Vite 프록시로 `localhost:8080`(백엔드)에 전달합니다.

### 운영(EKS) 환경

```bash
kubectl get ingress eks-test-ingress
# ADDRESS 컬럼에 k8s-default-ekstesti-....elb.amazonaws.com 형태의 주소가 표시됨
```

| 경로 | 라우팅 대상 |
|---|---|
| `http://<ALB 주소>/` | frontend Service (React 화면) |
| `http://<ALB 주소>/api/*` | backend Service (Spring Boot API) |

모니터링 대시보드(Grafana)는 별도 LoadBalancer Service(`monitoring-grafana`, namespace `monitoring`)로 노출되어 있습니다:

```bash
kubectl get svc monitoring-grafana -n monitoring
```

## 애플리케이션 & 관측 가능성 아키텍처

```mermaid
flowchart TB
    User(("사용자 브라우저"))
    ALB["ALB / Ingress<br/>eks-test-ingress"]
    FE["frontend Service<br/>React + Nginx"]
    BE["backend Service<br/>Spring Boot :8080"]
    NodeFS["EKS 노드 로컬 파일<br/>/var/log/containers/*.log"]
    FB["Fluent Bit<br/>(DaemonSet, 노드마다 1개)"]
    LOKI["Loki<br/>(StatefulSet, namespace: logging)"]
    TEMPO["Tempo<br/>(StatefulSet, namespace: tracing)"]
    PROM["Prometheus<br/>(kube-prometheus-stack, namespace: monitoring)"]
    GRAF["Grafana<br/>(namespace: monitoring)"]
    S3L[("S3: Loki 로그 저장")]
    S3T[("S3: Tempo 트레이스 저장")]

    User -->|HTTP| ALB
    ALB -->|"/*"| FE
    ALB -->|"/api/*"| BE
    FE -->|"GET /api/*"| BE

    BE -->|"Logback: 콘솔/파일 기록"| NodeFS
    NodeFS -->|"파일 tail (같은 노드만)"| FB
    FB -->|"push"| LOKI
    LOKI --> S3L

    BE -->|"OTLP/HTTP :4318, 직접 전송 (Fluent Bit 안 거침)"| TEMPO
    TEMPO --> S3T

    PROM -->|"스크랩: /actuator/prometheus"| BE
    PROM -->|"스크랩"| FE
    PROM -->|"node-exporter, kube-state-metrics 등 스크랩"| NodeFS

    GRAF -->|"LogQL"| LOKI
    GRAF -->|"TraceQL"| TEMPO
    GRAF -->|"PromQL"| PROM
```

### 구성요소 설명

| 구성요소 | 역할 | 비고 |
|---|---|---|
| **backend** | Spring Boot REST API, Logback으로 로그 기록 + Micrometer Tracing으로 trace/span 생성 | Deployment, `replicas: 2`, `topologySpreadConstraints`로 노드 분산 |
| **frontend** | React SPA, Nginx로 정적 파일 서빙 + `/api/*` 프록시 | Deployment, `replicas: 2`, 동일하게 노드 분산 |
| **Ingress (ALB)** | 외부 트래픽을 경로 기준으로 frontend/backend에 라우팅 | AWS Load Balancer Controller가 ALB 실제 생성 |
| **Fluent Bit** | 각 노드의 로컬 로그 파일(`/var/log/containers/*.log`)을 읽어 Loki로 전달하는 수집기 | DaemonSet — 노드마다 1개씩, 다른 노드 파일은 못 읽으므로 전 노드 커버 필수 |
| **Loki** | Fluent Bit가 보낸 로그를 받아 청크로 압축해 S3에 영구 저장, LogQL 쿼리 제공 | 로그 저장은 S3, 사람이 직접 보는 건 항상 Grafana를 거침 |
| **Tempo** | 애플리케이션이 OTLP로 직접 전송한 분산 트레이스(Span)를 받아 S3에 저장, TraceQL 쿼리 제공 | Fluent Bit를 거치지 않고 앱→Tempo 직접 통신 |
| **Prometheus** | backend/frontend/노드/쿠버네티스 리소스의 메트릭을 주기적으로 스크랩해 저장 | kube-prometheus-stack (Operator + node-exporter + kube-state-metrics 포함) |
| **Grafana** | Loki(로그) · Tempo(트레이스) · Prometheus(메트릭) 세 데이터소스를 한 화면에서 쿼리/시각화 | LoadBalancer Service로 외부 노출 |

### 로그와 트레이스가 서로 다른 경로를 타는 이유

- **로그**: 앱이 파일에 쓰기만 하고 끝 → 같은 노드에 있는 Fluent Bit가 "주워가는" 구조라서, Fluent Bit는 반드시 모든 노드에 있어야 함 (DaemonSet)
- **트레이스**: 앱이 네트워크로 Tempo에 직접 push → Kubernetes Service(ClusterIP)로 추상화되어 있어 Tempo의 실제 위치(노드)는 상관없음
- 둘 다 같은 **Trace ID**를 공유하도록 Micrometer Tracing이 자동으로 로그 MDC에 심어주기 때문에, Grafana에서 로그 한 줄 → 바로 그 trace의 Tempo 화면으로 연결해서 볼 수 있음

## CI/CD 및 배포 흐름

```
GitHub push (main)
        │
        ▼
GitHub Actions (.github/workflows/ci-build-push.yml)
  ├─ backend  : ./gradlew build  (컴파일 + JUnit 테스트)
  ├─ frontend : npm ci && npm run build
  └─ push-images (backend/frontend 성공 시에만 실행)
        │  AWS 자격증명 → ECR 로그인 → 리포지토리 생성(없으면) →
        │  docker build → docker push (:latest, :<커밋SHA>)
        ▼
Amazon ECR
  ├─ eks-test-backend
  └─ eks-test-frontend
        │  kubectl apply -f k8s/  +  kubectl rollout restart   (★ 현재 수동 수행, CD 파이프라인 미구축)
        ▼
EKS 클러스터 (my-first-eks)
  ├─ Backend/Frontend Deployment (topologySpreadConstraints로 노드 분산)
  ├─ Ingress / ALB
  └─ Fluent Bit / Loki / Tempo / Prometheus / Grafana (observability 스택)
```

> **main 브랜치는 보호되어 있습니다.** PR + CI(backend/frontend/push-images) 통과 + 최신 상태 유지가 머지 조건으로 걸려 있어, `main`에 직접 push가 불가능합니다. 실제 작업은 별도 브랜치에서 진행 후 PR로 머지합니다.

## 저장소 구조

```
eks-test-repository/
├── .github/workflows/
│   └── ci-build-push.yml                        # CI 워크플로 (main push 트리거)
├── backend/                                       # Spring Boot 4.1.2, Java 21
│   ├── build.gradle.kts
│   ├── settings.gradle.kts
│   ├── Dockerfile
│   ├── gradlew / gradlew.bat
│   └── src/
│       ├── main/java/com/example/ekstest/
│       │   ├── EksTestApplication.java           # 메인 클래스
│       │   ├── HelloController.java              # GET /api/hello
│       │   ├── LogTestController.java            # GET /api/log-test (로그/트레이스 테스트용)
│       │   └── config/OpenApiConfig.java         # Swagger/OpenAPI 메타데이터
│       ├── main/resources/application.yml        # virtual threads, tracing, OTLP 설정
│       └── test/java/com/example/ekstest/
│           └── HelloControllerTest.java           # 통합 테스트 (실제 서버 기동)
├── frontend/                                      # React 19.3 + Vite, Node 26
│   ├── package.json
│   ├── Dockerfile
│   ├── nginx.conf
│   ├── vite.config.ts                            # /api 프록시 → localhost:8080
│   └── src/
│       ├── main.tsx
│       ├── App.tsx
│       └── pages/
│           ├── HomePage.tsx
│           └── HelloPage.tsx
├── k8s/                                           # EKS 매니페스트
│   ├── backend-deployment.yaml                   # topologySpreadConstraints 포함
│   ├── backend-service.yaml
│   ├── frontend-deployment.yaml                  # topologySpreadConstraints 포함
│   ├── frontend-service.yaml
│   └── ingress.yaml
└── README.md
```

> Fluent Bit / Loki / Tempo / Prometheus / Grafana는 이 리포지토리의 매니페스트가 아니라, **Helm으로 클러스터에 직접 설치**되어 있습니다 (각각 `logging`, `tracing`, `monitoring`, `fluent-bit` 네임스페이스).

## 로컬 실행 방법

### Backend
```bash
cd backend
./gradlew bootRun
# http://localhost:8080/api/hello
# http://localhost:8080/swagger-ui/index.html  ← API 문서
```

### Frontend
```bash
cd frontend
npm install
npm run dev
# http://localhost:5173 접속
```

### 테스트
```bash
cd backend
./gradlew test
```

## API

전체 API 명세는 **Swagger UI**(`/swagger-ui/index.html`)에서 실시간으로 확인하는 것을 권장합니다. 아래는 주요 엔드포인트 요약입니다.

### `GET /api/hello`

```json
{
  "message": "Hello from Spring Boot on EKS test app!",
  "javaVersion": "21.0.13.1+2-1-24.04.1-Ubuntu",
  "virtualThread": true,
  "threadInfo": "VirtualThread[#43,tomcat-handler-6]/runnable@ForkJoinPool-1-worker-4",
  "serverTime": "2026-12-03T05:51:04.731979566Z"
}
```

- `virtualThread`: 요청을 처리한 스레드가 가상 스레드인지 여부

### `GET /api/log-test`

로깅/트레이싱 파이프라인 검증용 엔드포인트. 호출 시:

1. `INFO` 로그 (시작)
2. 중첩된 Micrometer `Observation`(`log-test.inner-work`) 안에서 `DEBUG` → 50ms sleep → `WARN` 로그
3. 의도적 예외 발생 → 스택트레이스 포함 `ERROR` 로그
4. `INFO` 로그 (종료)

모든 로그 줄은 **같은 Trace ID**를 공유하고, inner work 구간만 별도 **Span ID**로 구분됩니다. Grafana에서 아래로 검증 가능합니다:

- **Loki**: `{app="backend"} |= "log-test"` 쿼리로 4줄의 로그 검색
- **Tempo**: 같은 Trace ID로 검색 시 `log-test.inner-work` span이 부모 span 아래 중첩되어 표시

```json
{
  "message": "log-test completed, check Loki/Tempo",
  "serverTime": "2026-12-14T05:05:58.425527220Z"
}
```

### `GET /actuator/health`, `/actuator/prometheus`

Spring Boot Actuator — 헬스체크 및 Prometheus 스크랩 엔드포인트.

## 현재 진행 상태

### 애플리케이션

- [x] Spring Boot 백엔드 / React 프런트엔드 구현
- [x] `/hello` 페이지 라우팅 추가
- [x] 백엔드 통합 테스트 (`HelloControllerTest`)
- [x] `backend/Dockerfile`, `frontend/Dockerfile` 작성 (멀티스테이지 빌드)
- [x] Micrometer Tracing + OTLP(Tempo) 연동
- [x] Swagger/OpenAPI(springdoc) 연동
- [x] `/api/log-test` 로깅·트레이싱 테스트 API 추가

### CI/CD

- [x] GitHub Actions CI 워크플로 작성 및 정상 동작 확인 (`main` push 시 빌드/테스트/ECR push)
- [x] GitHub Secrets에 AWS 자격증명 등록, ECR push 성공 확인
- [x] 기본 브랜치를 `claude/planning-session-3bpxc7` → **`main`**으로 변경
- [x] `main` 브랜치 보호 규칙 설정 (PR 필수, CI 통과 필수, up-to-date 필수)
- [ ] **CD 파이프라인 미구축** — ECR push 이후 EKS 반영은 현재 수동 `kubectl apply` / `rollout restart`

### EKS 인프라

- [x] EKS 클러스터(`my-first-eks`) 생성 및 노드그룹(t3.small) 운영
- [x] `k8s/*.yaml`의 이미지 주소를 실제 ECR 리포지토리 URI로 교체
- [x] `kubectl apply -f k8s/`로 실제 클러스터 배포 완료
- [x] backend/frontend에 `topologySpreadConstraints` 적용 (노드 분산)
- [x] IAM OIDC 연동 + IRSA(Loki/Tempo/EBS CSI 각각 최소권한) 구성
- [x] EBS CSI 드라이버 설치, `gp3` 기본 StorageClass 구성

### 관측 가능성(Observability) 스택

- [x] S3 버킷 2개 생성 (Loki용/Tempo용, 7일 Lifecycle)
- [x] Loki 설치 (Helm, S3 백엔드) — `logging` 네임스페이스
- [x] Tempo 설치 (Helm, S3 백엔드) — `tracing` 네임스페이스
- [x] Prometheus + Grafana 설치 (kube-prometheus-stack) — `monitoring` 네임스페이스
- [x] Fluent Bit 설치 (DaemonSet, Loki로 로그 전달) — `fluent-bit` 네임스페이스
- [ ] Grafana에 Loki/Tempo 데이터소스 등록 및 대시보드 구성 (다음 단계)
- [ ] 로그-트레이스 상호 연결(Trace ID 클릭 시 Tempo로 이동) 동작 검증
