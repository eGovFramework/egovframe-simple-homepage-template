# syntax=docker/dockerfile:1.7
#########################################################
# 목적 : egovframe-simple-homepage-template WAR 를 구동하는 도커 이미지 생성 (멀티 스테이지 빌드)
#   1단계(build)   : Maven 으로 WAR 빌드 (사전에 mvn package 불필요)
#   2단계(runtime) : Tomcat 10.1(Jakarta EE 10 / Servlet 6.0) 에 WAR 배포, root 가 아닌 계정(UID/GID 1000)으로 구동
#   컨텍스트 경로 : /egovframe-simple-homepage-template (WAR 파일명)
# 실행방법 : 프로젝트 루트디렉토리에서(Dockerfile 경로) 아래 명령어 실행
# (명령어) docker build -t egovframe-simple-homepage-template:5.1.0 .
# 접속 URL : http://localhost:8080/egovframe-simple-homepage-template/
#########################################################

# ---------- Build ----------
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace

COPY pom.xml ./
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -ntp dependency:go-offline

COPY src ./src
# 내장 HSQL DB 초기화 스크립트 (pom.xml 에서 classpath:/db/hsql 로 패키징)
COPY DATABASE/hsql ./DATABASE/hsql
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -ntp -DskipTests -Dmaven.javadoc.skip=true -Dpmd.skip=true package && \
    cp target/*.war /workspace/app.war

# ---------- Runtime ----------
# 베이스 이미지 : tomcat 10.1-jdk17-temurin (Jakarta EE 10 / Servlet 6.0)
FROM tomcat:10.1-jdk17-temurin AS runtime

LABEL org.opencontainers.image.title="egovframe-simple-homepage-template" \
      org.opencontainers.image.version="5.1.0" \
      org.opencontainers.image.url="https://www.egovframe.go.kr" \
      org.opencontainers.image.licenses="Apache-2.0"

# root 가 아닌 계정(UID/GID 1000)으로 구동 (컨테이너 탈취 시 피해 범위 축소, k8s runAsUser 와 동일)
# 베이스 이미지(Ubuntu 24.04)에 UID/GID 1000 계정이 이미 있으므로 계정을 만들지 않고 번호로 지정
# 첨부파일 저장 경로(Globals.fileStorePath = /upload/sht) 생성
RUN mkdir -p /upload/sht \
    && chown -R 1000:1000 /usr/local/tomcat /upload

WORKDIR /usr/local/tomcat
COPY --from=build --chown=1000:1000 /workspace/app.war /usr/local/tomcat/webapps/egovframe-simple-homepage-template.war
USER 1000:1000

# 첨부파일 저장소 (운영은 볼륨 마운트)
VOLUME ["/upload"]

ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError" \
    TZ=Asia/Seoul

# 웹서버 포트
EXPOSE 8080

# 헬스체크
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD wget -qO- http://127.0.0.1:8080/egovframe-simple-homepage-template/ > /dev/null || exit 1

# 컨테이너 시작 시 Tomcat 구동
ENTRYPOINT ["catalina.sh","run"]
