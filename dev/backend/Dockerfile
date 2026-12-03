# 북톡 백엔드 이미지 (배포: dev/deploy/docker-compose.yml)
# 1단계: Gradle로 실행 파일(jar)을 만든다. 테스트는 MySQL이 필요하므로 이미지 빌드에서는 돌리지 않는다(CI가 돌림).
FROM eclipse-temurin:25-jdk AS build
WORKDIR /src

# 의존성은 소스보다 먼저 받아 두어, 소스만 바뀌면 이 층을 다시 쓴다.
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN sed -i 's/\r$//' gradlew \
    && bash ./gradlew --no-daemon dependencies > /dev/null

COPY src src
RUN bash ./gradlew --no-daemon bootJar -x test \
    && cp "$(ls build/libs/*.jar | grep -v plain | head -n 1)" /app.jar

# 2단계: 실행에는 JRE만 있으면 된다.
FROM eclipse-temurin:25-jre
ENV TZ=Asia/Seoul
WORKDIR /app

# 업로드 표지(uploads/)와 로그(logs/)는 compose 볼륨에 둔다. 먼저 만들어 두어야 볼륨이 이 소유자를 물려받는다.
RUN useradd --system --no-create-home app \
    && mkdir -p /app/uploads /app/logs \
    && chown -R app:app /app
COPY --from=build --chown=app:app /app.jar /app/app.jar
USER app

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
