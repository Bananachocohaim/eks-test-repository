# EKS Test Repository

Amazon EKS 배포 테스트를 위한 샘플 애플리케이션입니다. Spring Boot 백엔드와 React 프런트엔드로 구성되어 있으며, 최종적으로 Docker 이미지로 패키징되어 EKS 클러스터에 배포되는 것을 목표로 합니다.

## 개발 스펙 (Tech Stack)

| 영역 | 버전 | 비고 |
|---|---|---|
| Backend Framework | **Spring Boot 4.1.2** | Spring Framework 7.0.x 기반 |
| Language | **Java 21 (LTS)** | Virtual Threads(가상 스레드) 사용 (`spring.threads.virtual.enabled: true`) |
| Build Tool (Backend) | Gradle 8.14.3 (Kotlin DSL) | `backend/gradlew` 래퍼 포함 |
| Frontend Framework | **React 19.3** | TypeScript |
| Frontend Build Tool | **Vite 8** | `npm create vite@latest -- --template react-ts` 기반 |
| Runtime (Frontend) | **Node.js 26 (LTS)** | 개발/빌드 환경 |
| 목표 배포 플랫폼 | Amazon EKS | 컨테이너(Docker) 기반 배포 |

> 참고: 당초 계획은 Java 25(LTS)였으나, 현재 빌드 환경 제약으로 Java 21(LTS)로 진행했습니다. Spring Boot 4.1.2의 최소 요구사항(Java 17)과 Virtual Threads 기능 모두 Java 21에서 완전히 충족됩니다.

## 애플리케이션 아키텍처

```
┌─────────────────────────────┐
│   사용자 브라우저             │
└──────────────┬───────────────┘
               │ HTTP
               ▼
┌─────────────────────────────┐
│  frontend/  (React 19.3)     │
│  - Vite dev server (:5173)   │
│  - 화면: 백엔드 상태 카드 1개  │
│  - /api/* 요청은 Vite 프록시  │
│    로 백엔드에 전달           │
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

### (향후 확장) EKS 배포 흐름

```
backend/, frontend/ 소스
        │  docker build
        ▼
Docker 이미지 (backend-image, frontend-image)
        │  docker push
        ▼
Amazon ECR
        │  kubectl apply (k8s/ manifests)
        ▼
EKS 클러스터
  ├─ Backend Deployment/Service  (:8080)
  ├─ Frontend Deployment/Service (:80, Nginx)
  └─ Ingress / ALB
        │  /api/*  → backend
        │  /*      → frontend
        ▼
사용자 브라우저 (HTTPS)
```

## 저장소 구조

```
eks-test-repository/
├── backend/                                   # Spring Boot 4.1.2, Java 21
│   ├── build.gradle.kts
│   ├── settings.gradle.kts
│   ├── gradlew / gradlew.bat
│   └── src/main/
│       ├── java/com/example/ekstest/
│       │   ├── EksTestApplication.java        # 메인 클래스
│       │   └── HelloController.java           # GET /api/hello
│       └── resources/application.yml          # virtual threads 활성화
├── frontend/                                   # React 19.3 + Vite, Node 26
│   ├── package.json
│   ├── vite.config.ts                         # /api 프록시 → localhost:8080
│   └── src/
│       ├── App.tsx                             # 상태 카드 화면
│       └── App.css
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

프런트엔드 개발 서버는 `/api` 요청을 Vite 프록시를 통해 `localhost:8080`(백엔드)으로 전달하므로, 두 서버를 동시에 띄운 상태에서 브라우저로 확인하면 됩니다.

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

## 다음 단계 (미구현)

- [ ] `backend/Dockerfile`, `frontend/Dockerfile` 작성 (멀티스테이지 빌드)
- [ ] `k8s/` 디렉터리에 Deployment / Service / Ingress 매니페스트 작성
- [ ] GitHub Actions CI/CD 워크플로 (`.github/workflows/`) 추가
  - PR 시: 빌드 + 테스트
  - main merge 시: 이미지 빌드 + ECR push + EKS 반영
