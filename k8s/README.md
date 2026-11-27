# egovframe-simple-homepage-template — 컨테이너/쿠버네티스 운영 안내

## 사전 요구 사항

| 도구 | 최소 버전 | 용도 |
|------|-----------|------|
| Docker | 24 이상 | 이미지 빌드 및 Compose 실행 |
| kubectl | 1.27 이상 | 쿠버네티스 배포 |
| (선택) minikube / Docker Desktop / kind | — | 로컬 클러스터 |

| 항목 | 값 |
|------|----|
| 리소스명(Deployment/Service/이미지/컨테이너) | `egovframe-simple-homepage-template` |
| 컨텍스트 경로 | `/egovframe-simple-homepage-template` |
| 컨테이너 포트 | `8080` |
| NodePort | `30080` |
| Secret(선택) | `egovframe-simple-homepage-template-secret` |

| 파일 | 설명 |
|------|------|
| `deployment.yml` | Deployment (replicas 1, RollingUpdate, readiness/liveness 프로브, root 가 아닌 계정 실행, Secret 주입, 첨부파일 볼륨) |
| `service.yml` | Service (NodePort 30080) |

---

## 1. 이미지 빌드

```bash
# 프로젝트 루트에서 실행
docker build -t egovframe-simple-homepage-template:5.1.0 .
```

멀티 스테이지 빌드로 Maven WAR 빌드 → 실행 이미지(Tomcat 10.1 / JDK 17)를 순서대로 생성합니다.  
빌드 캐시(`/root/.m2`)를 활용하려면 BuildKit을 활성화(`DOCKER_BUILDKIT=1`)하세요.

---

## 2. Docker Compose로 로컬 실행

```bash
# 실행
docker compose up -d --build

# 로그 확인
docker compose logs -f

# 중지 및 컨테이너 삭제
docker compose down
```

접속: http://localhost:8080/egovframe-simple-homepage-template/

| 환경 변수 | 기본값 | 설명 |
|-----------|--------|------|
| `APP_VERSION` | `5.1.0` | 빌드/실행할 이미지 태그 |
| `JAVA_OPTS` | `-Xms256m -Xmx512m -XX:+ExitOnOutOfMemoryError` | JVM 옵션 |
| `GLOBALS_FILE_ALGORITHMKEY` | `egovframe` | 첨부파일 ID 암호화 키 (운영 시 반드시 변경) |

첨부파일(`/upload/sht`)은 `upload` 명명 볼륨에 저장되어 컨테이너를 다시 만들어도 유지됩니다.

헬스 확인:
```bash
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8080/egovframe-simple-homepage-template/
```

---

## 3. 쿠버네티스 배포

### 3-1. 이미지 준비

`k8s/deployment.yml`의 `image` 값을 실제 레지스트리 경로로 변경합니다.

```yaml
# 예시
image: ghcr.io/<org>/egovframe-simple-homepage-template:5.1.0
```

로컬 클러스터는 환경에 따라 이미지를 적재합니다.

| 환경 | 이미지 적재 |
|------|-------------|
| minikube | `minikube image load egovframe-simple-homepage-template:5.1.0` |
| kind | `kind load docker-image egovframe-simple-homepage-template:5.1.0` |
| Docker Desktop | 별도 적재 불필요 (로컬 Docker 이미지 그대로 사용) |

> **참고**
> - 내장 HSQLDB(인메모리)와 로컬 세션을 사용하므로 Pod 재시작 시 데이터가 초기화되고, Pod 간 데이터·로그인 상태가 공유되지 않습니다. 외부 DB 연동 전까지 `replicas: 1`을 유지하세요.
> - 컨테이너는 root 가 아닌 계정(UID/GID 1000)으로 실행됩니다 (Dockerfile `USER`, deployment.yml `securityContext`).
> - 첨부파일(`/upload`)은 기본 `emptyDir` 이므로 Pod 재시작 시 삭제됩니다. 운영은 `deployment.yml` 주석의 PersistentVolumeClaim 으로 교체합니다.

### 3-2. 비밀값(Secret) 생성 (선택)

`globals.properties` 의 값은 환경변수(키를 대문자로, `.` → `_`)로 대체할 수 있습니다.
Deployment 는 아래 Secret 의 모든 키를 환경변수로 주입하며, Secret 이 없으면 기본값으로 기동합니다.

```bash
kubectl create secret generic egovframe-simple-homepage-template-secret \
  --from-literal=GLOBALS_FILE_ALGORITHMKEY='<첨부파일 ID 암호화 키>'
# 외부 DB 사용 시 GLOBALS_PASSWORD 등 추가
```

Secret 변경 후에는 `kubectl rollout restart deployment/egovframe-simple-homepage-template` 로 재기동합니다.

### 3-3. 매니페스트 적용

```bash
kubectl apply -f k8s/service.yml
kubectl apply -f k8s/deployment.yml
```

### 3-4. 배포 상태 확인

```bash
# Pod 상태
kubectl get pods -l app.kubernetes.io/name=egovframe-simple-homepage-template

# Deployment 롤아웃 완료 대기
kubectl rollout status deployment/egovframe-simple-homepage-template

# 전체 확인
kubectl get all -l app.kubernetes.io/name=egovframe-simple-homepage-template

# 로그
kubectl logs -f deployment/egovframe-simple-homepage-template
```

---

## 4. 접속

> 세션 쿠키에 `Secure` 속성이 있으므로 로그인은 **HTTPS 또는 `localhost`** 에서만 유지됩니다.
> NodePort(HTTP) 로는 화면 조회만 확인하고, 로그인 시험은 아래 포트 포워딩(`localhost`)을 사용합니다.
> 클러스터 외부에 공개할 때는 TLS 를 적용한 Ingress(또는 LoadBalancer + TLS 종료)를 구성합니다.

### NodePort (service.yml 기준)

service.yml은 `type: NodePort`, `nodePort: 30080`로 설정되어 있습니다.  
클러스터 내부에서는 `egovframe-simple-homepage-template:8080`으로 접근할 수 있습니다.

| 환경 | 접속 URL |
|------|----------|
| minikube | `http://<minikube INTERNAL-IP>:30080/egovframe-simple-homepage-template/` (`kubectl get nodes -o wide` 로 INTERNAL-IP 확인) |
| Docker Desktop / kind | `http://localhost:30080/egovframe-simple-homepage-template/` |

> Apple Silicon Mac 에서 minikube + docker driver 를 사용하면 NodePort 로 연결되지 않을 수 있습니다.
> 이 경우 `minikube service egovframe-simple-homepage-template` 으로 로컬 터널을 구성하거나 아래 포트 포워딩을 사용합니다.

### 포트 포워딩 (개발/테스트 용)

```bash
kubectl port-forward service/egovframe-simple-homepage-template 8080:8080
```

접속: http://localhost:8080/egovframe-simple-homepage-template/

---

## 5. 헬스체크 확인

```bash
curl -s -o /dev/null -w "%{http_code}\n" http://localhost:8080/egovframe-simple-homepage-template/
```

정상 응답 예시:
HTTP 200 응답(메인 화면)

k8s Probe 설정 요약:

| Probe | 경로 | initialDelaySeconds | periodSeconds |
|-------|------|---------------------|---------------|
| readiness | /egovframe-simple-homepage-template/ | 30 | 10 |
| liveness | /egovframe-simple-homepage-template/ | 90 | 20 |

Pod가 `Running` 상태이고 `READY` 열이 `1/1`이면 정상입니다.

---

## 6. 확장 (외부 DB 구성 후)

레플리카를 늘리기 전에 다음을 먼저 구성합니다.

1. 외부 DB(MySQL, PostgreSQL 등) 사용 (`Globals.DbType`, `Globals.Url` 등 — 루트 [README](../README.md#데이터베이스) 참고)
2. 첨부파일 저장소(`/upload`)를 `ReadWriteMany` PersistentVolumeClaim 으로 공유
3. Ingress 세션 어피니티(sticky session) 또는 세션 클러스터링

```bash
kubectl scale deployment egovframe-simple-homepage-template --replicas=3
```

---

## 7. 삭제

```bash
kubectl delete -f k8s/deployment.yml
kubectl delete -f k8s/service.yml
kubectl delete secret egovframe-simple-homepage-template-secret --ignore-not-found
```

> 이전 버전 매니페스트(리소스명 `egov-simple-homepage`)로 배포한 리소스는 이름이 달라 함께 삭제되지 않으므로,
> 먼저 `kubectl delete deployment,service egov-simple-homepage` 와 `kubectl delete secret egov-simple-homepage-secret --ignore-not-found` 로 삭제한 뒤 다시 적용합니다.
