FROM maven:3.9.11-eclipse-temurin-17 AS builder
WORKDIR /workspace
COPY . .
RUN mvn -pl ruoyi-admin -am clean package -DskipTests

FROM eclipse-temurin:17-jre
ENV TZ=Asia/Shanghai
WORKDIR /app
COPY --from=builder /workspace/ruoyi-admin/target/ruoyi-admin.jar app.jar
EXPOSE 11396
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
