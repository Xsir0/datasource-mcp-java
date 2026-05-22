# 构建阶段：显式安装 OpenJDK 21 和 Maven，避免基础镜像里的 JAVA_HOME 兼容问题
FROM alpine:3.20 AS build

RUN sed -i 's/dl-cdn.alpinelinux.org/mirrors.tuna.tsinghua.edu.cn/g' /etc/apk/repositories && \
    apk add --no-cache openjdk21 maven

ENV JAVA_HOME=/usr/lib/jvm/java-21-openjdk
ENV PATH="${JAVA_HOME}/bin:${PATH}"

WORKDIR /workspace

COPY ./settings.xml /root/.m2/settings.xml
COPY ./pom.xml ./pom.xml

RUN java -version && mvn -version && mvn -B -ntp -DskipTests dependency:go-offline

COPY ./src ./src

RUN mvn -B -ntp -DskipTests package

# 运行阶段：只安装 JRE
FROM alpine:3.20

RUN sed -i 's/dl-cdn.alpinelinux.org/mirrors.tuna.tsinghua.edu.cn/g' /etc/apk/repositories && \
    apk add --no-cache openjdk21-jre-headless

ENV JAVA_HOME=/usr/lib/jvm/java-21-openjdk
ENV PATH="${JAVA_HOME}/bin:${PATH}"

WORKDIR /app

COPY --from=build /workspace/target/database-mcp-4.0.0.jar /app/app.jar
COPY ./docker-entrypoint.sh /app/docker-entrypoint.sh

RUN mkdir -p /app/logs && chmod +x /app/docker-entrypoint.sh

ENV PORT=8000
ENV CONFIG_PATH=/app/config.yaml

EXPOSE 8000

ENTRYPOINT ["/app/docker-entrypoint.sh"]
