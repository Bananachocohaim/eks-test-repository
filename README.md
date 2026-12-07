# EKS Test Repository

Amazon EKS 배포 테스트를 위한 샘플 애플리케이션입니다. Spring Boot 백엔드와 React 프런트엔드로 구성되어 있으며, Docker 이미지로 패키징되어 GitHub Actions를 통해 Amazon ECR로 올라가고, 최종적으로 EKS 클러스터에 배포되는 것을 목표로 합니다.

## 개발 스펙 (Tech Stack)

| 영역 | 버전 | 비고 |
|---|---|---|
| Backend Framework | **Spring Boot 4.1.2** | Spring Framework 7.0.x 기반 |
| Language | **Java 21 (LTS)** | Virtual Threads(가상 스레드) 사용 (`spring.threads.virtual.enabled: true`) |
| Build Tool (Backend) | Gradle 8.14.3 (Kotlin DSL) | `backend/gradlew` 래퍼 포함 |
| Frontend Framework | **React 19.3** | TypeScript, React Router (`react-router-dom`) |
| Frontend Build Tool | **Vite 8** | |
| Runtime (Frontend) | **Node.js 26 (LTS)** | 개발/빌드 환경 |
| 컨테이너 | Docker (멀티스테이지 빌드) | `backend/Dockerfile`, `frontend/Dockerfile` |
| 이미지 저장소 | Amazon ECR | `eks-test-backend`, `eks-test-frontend` 리포지토리 |
| CI/CD | GitHub Actions | `.github/workflows/ci-build-push.yml` |
| 목표 배포 플랫폼 | Amazon EKS | Deployment / Service / Ingress(ALB) |

## 접속 URL

### 로컬 개발 환경

| 화면/API | URL | 설명 |
|---|---|---|
| 프런트엔드 홈 | `http://localhost:5173/` | 백엔드 `/api/hello` 상태 카드 화면 |
| 프런트엔드 /hello | `http://localhost:5173/hello` | React Router로 만든 클라이언트 사이드 라우트 (정적 안내 페이지) |
| 백엔드 API | `http://localhost:8080/api/hello` | 메시지, 가상 스레드 여부 등을 반환하는 REST API |
| 백엔드 헬스체크 | `http://localhost:8080/actuator/health` | Spring Boot Actuator |

> 프런트엔드 개발 서버(`npm run dev`)는 `/api` 요청을 Vite 프록시로 `localhost:8080`(백엔드)에 전달합니다. 두 서버를 동시에 띄운 상태에서 `localhost:5173`으로 접속하면 됩니다.

### 운영(EKS) 환경

아직 실제 AWS 환경에 배포되지 않아 **확정된 URL이 없습니다.** 배포가 완료되면 ALB(Application Load Balancer)가 자동으로 외부 도메인을 발급하며, 아래 명령으로 확인할 수 있습니다.

```bash
kubectl get ingress eks-test-ingress
# ADDRESS 컬럼에 <어떤이름>.elb.amazonaws.com 형태의 주소가 표시됨
```

배포 후에는 다음과 같은 경로 규칙으로 동작합니다.

| 경로 | 라우팅 대상 |
|---|---|
| `http://<ALB 주소>/` | frontend Service (React 화면) |
| `http://<ALB 주소>/api/*` | backend Service (Spring Boot API) |

## 애플리케이션 아키텍처

```
┌─────────────────────────────┐
│   사용자 브라우저             │
└──────────────┬───────────────┘
               │ HTTP
               ▼
┌─────────────────────────────┐
│  frontend/  (React 19.3)     │
│  - "/"      : 상태 카드 화면  │
│  - "/hello" : 안내 페이지     │
│  - /api/* 요청은 프록시/      │
│    Nginx로 백엔드에 전달      │
└──────────────┬───────────────┘
               │ GET /api/hello
               ▼
┌─────────────────────────────┐
│  backend/  (Spring Boot 4.1) │
│  - Tomcat 내장 서버 (:8080)   │
│  - Java 21 Virtual Threads   │
│  - REST: GET /api/hello      │
│    → message, javaVersion,   │
│      virtualThread, 등 반환  │
│  - Actuator: /actuator/health│
└───────────────────────────────┘
```

### CI/CD 및 배포 흐름

```
GitHub push (claude/planning-session-3bpxc7)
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
        │  kubectl apply -f k8s/   (현재는 미실행, 수동 예정)
        ▼
EKS 클러스터
  ├─ Backend Deployment/Service  (:8080)
  ├─ Frontend Deployment/Service (:80, Nginx)
  └─ Ingress / ALB
        │  /api/*  → backend
        │  /*      → frontend
        ▼
사용자 브라우저 (HTTP)
```

## 저장소 구조

```
eks-test-repository/
├── .github/workflows/
│   └── ci-build-push.yml                      # CI/CD 워크플로
├── backend/                                     # Spring Boot 4.1.2, Java 21
│   ├── build.gradle.kts
│   ├── settings.gradle.kts
│   ├── Dockerfile
│   ├── gradlew / gradlew.bat
│   └── src/
│       ├── main/java/com/example/ekstest/
│       │   ├── EksTestApplication.java         # 메인 클래스
│       │   └── HelloController.java            # GET /api/hello
│       ├── main/resources/application.yml      # virtual threads 활성화
│       └── test/java/com/example/ekstest/
│           └── HelloControllerTest.java        # 통합 테스트 (실제 서버 기동)
├── frontend/                                    # React 19.3 + Vite, Node 26
│   ├── package.json
│   ├── Dockerfile
│   ├── nginx.conf
│   ├── vite.config.ts                          # /api 프록시 → localhost:8080
│   └── src/
│       ├── main.tsx                            # BrowserRouter 설정
│       ├── App.tsx                             # 라우트 테이블 ("/", "/hello")
│       └── pages/
│           ├── HomePage.tsx                    # "/" 상태 카드 화면
│           └── HelloPage.tsx                   # "/hello" 안내 페이지
├── k8s/                                         # EKS 매니페스트
│   ├── backend-deployment.yaml
│   ├── backend-service.yaml
│   ├── frontend-deployment.yaml
│   ├── frontend-service.yaml
│   └── ingress.yaml
└── README.md
```

## 로컬 실행 방법

### Backend
```bash
cd backend
./gradlew bootRun
# http://localhost:8080/api/hello 확인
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

## 현재 진행 상태

- [x] Spring Boot 백엔드 / React 프런트엔드 구현
- [x] `/hello` 페이지 라우팅 추가
- [x] 백엔드 통합 테스트 (`HelloControllerTest`)
- [x] `backend/Dockerfile`, `frontend/Dockerfile` 작성 (멀티스테이지 빌드)
- [x] `k8s/` 매니페스트 작성 (이미지 주소는 ECR 리포지토리 URI로 교체 필요)
- [x] GitHub Actions CI/CD 워크플로 작성 (`.github/workflows/ci-build-push.yml`)
- [ ] GitHub Secrets에 AWS 자격증명 등록 (`AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `AWS_REGION`, `AWS_ACCOUNT_ID`) — **미완료, ECR push 단계가 여기서 실패 중**
- [ ] ECR에 이미지 최초 push 확인
- [ ] `k8s/*.yaml`의 이미지 주소를 실제 ECR 리포지토리 URI로 교체
- [ ] 실제 EKS 클러스터에 `kubectl apply -f k8s/` 수행
