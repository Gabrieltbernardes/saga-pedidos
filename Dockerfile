# syntax=docker/dockerfile:1
# Um Dockerfile para os três serviços: escolha qual com --build-arg SERVICE=order-service

# ---- Estágio 1: build com JDK ----
FROM eclipse-temurin:21-jdk AS build
ARG SERVICE
WORKDIR /app

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY common-events/ common-events/
COPY common-infra/ common-infra/
COPY order-service/ order-service/
COPY inventory-service/ inventory-service/
COPY payment-service/ payment-service/

# O cache do ~/.m2 é compartilhado entre os builds dos três serviços.
# Os testes rodam no CI (job "build"), não aqui.
RUN --mount=type=cache,target=/root/.m2 \
    chmod +x mvnw && ./mvnw -B -q -pl ${SERVICE} -am package -DskipTests

# ---- Estágio 2: runtime só com JRE e usuário sem privilégios ----
FROM eclipse-temurin:21-jre
ARG SERVICE
WORKDIR /app
RUN useradd --system --uid 1001 app
COPY --from=build /app/${SERVICE}/target/${SERVICE}.jar app.jar
USER app
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
