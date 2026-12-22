# The whole app in one container for a free host with 0.1 CPU and 512 MB. Build from the top folder:
#   docker build -f deploy/free/Dockerfile .
FROM node:22-alpine AS web
WORKDIR /web
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend .
RUN npm run build

FROM eclipse-temurin:21-jdk AS app
WORKDIR /app
COPY backend/.mvn .mvn
COPY backend/mvnw backend/pom.xml ./
RUN ./mvnw -B -q dependency:go-offline
COPY backend/src src
RUN ./mvnw -B -q package -DskipTests && java -Djarmode=tools -jar target/preppilot-backend.jar extract --destination out

# Java 25 can store loaded classes in a file. That cuts the start from 5 minutes to about 1 on such a small server.
# The file only fits the exact Java, files and paths it was made with, so it is made here.
FROM eclipse-temurin:25-jre AS run
RUN useradd --system preppilot
WORKDIR /app
COPY --from=app /app/out ./
COPY --from=web /web/dist web
COPY deploy/free/start.sh ./

FROM run AS cache
RUN apt-get update -qq && apt-get install -qq -y postgresql curl >/dev/null
COPY deploy/free/make-cache.sh /
RUN sh /make-cache.sh

FROM run
COPY --from=cache /app/classes.aot ./
USER preppilot
EXPOSE 8080
ENTRYPOINT ["sh", "/app/start.sh"]
