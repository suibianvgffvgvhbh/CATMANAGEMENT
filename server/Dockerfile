# ---------- 构建阶段 ----------
FROM maven:3.8-eclipse-temurin-11 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package

# ---------- 运行阶段 ----------
FROM eclipse-temurin:11-jre
WORKDIR /app
COPY --from=build /app/target/xiaomiao-server.jar app.jar

# 上传文件目录（容器内持久化挂载点）
VOLUME /data/uploads

ENV JAVA_OPTS="-Xms256m -Xmx512m" \
    DB_URL="jdbc:mysql://mysql:3306/xiaomiao?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&useSSL=false&allowPublicKeyRetrieval=true" \
    DB_USER=root \
    DB_PASS=root123456 \
    UPLOAD_DIR=/data/uploads

EXPOSE 8080
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
