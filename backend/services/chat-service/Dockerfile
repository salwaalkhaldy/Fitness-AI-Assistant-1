# Build context is the REPOSITORY ROOT (so docs/SYSTEM_PROMPT.md is available):
#   docker build -f backend/services/chat-service/Dockerfile .
FROM maven:3.9-eclipse-temurin-21 AS build
# Keep the repo layout so the pom's ../../../docs resource path resolves.
WORKDIR /repo/backend/services/chat-service
COPY backend/services/chat-service/pom.xml .
RUN mvn -q -B dependency:go-offline
COPY docs/SYSTEM_PROMPT.md /repo/docs/SYSTEM_PROMPT.md
COPY backend/services/chat-service/src ./src
RUN mvn -q -B package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /repo/backend/services/chat-service/target/*.jar app.jar
EXPOSE 8083
ENTRYPOINT ["java", "-jar", "app.jar"]
