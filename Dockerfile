# ---------- 阶段 1：构建 fat jar（Maven + JDK）----------
FROM maven:3.9-eclipse-temurin-21 AS build
COPY . /src
WORKDIR /src
RUN mvn -q -DskipTests clean package

# ---------- 阶段 2：运行环境（只要 JRE + git + jar）----------
FROM eclipse-temurin:21-jre
RUN apt-get update \
    && apt-get install -y --no-install-recommends git \
    && rm -rf /var/lib/apt/lists/* \
    && git config --global --add safe.directory /github/workspace
COPY --from=build /src/deepseek-code-review-sdk/target/deepseek-code-review-sdk-*-all.jar /app/review.jar
WORKDIR /github/workspace
ENTRYPOINT ["java", "-jar", "/app/review.jar"]
