# syntax=docker/dockerfile:1
FROM maven:3.9-eclipse-temurin-17 AS build
ARG SERVICE
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.m2 mvn -B -q -pl ${SERVICE} -am package -Dmaven.test.skip=true

FROM eclipse-temurin:17-jre-alpine
ARG SERVICE
LABEL org.opencontainers.image.authors="Othmane Lamdala, Hiba Zakari, Walid Louane" \
      org.opencontainers.image.version="1.0"
WORKDIR /app
COPY --from=build /src/${SERVICE}/target/*.jar app.jar
RUN adduser -D appuser
USER appuser
CMD ["java", "-jar", "app.jar"]
