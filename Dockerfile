FROM node:22-bookworm-slim AS ui-build
WORKDIR /workspace

COPY package.json package-lock.json ./
RUN npm ci
COPY vite.config.js ./
COPY scripts/ ./scripts/
COPY src/main/ui/ ./src/main/ui/
RUN npm run build

FROM maven:3.9-eclipse-temurin-25 AS app-build
WORKDIR /workspace

COPY pom.xml ./
COPY src/ ./src/
COPY --from=ui-build /workspace/src/main/resources/static/ ./src/main/resources/static/
RUN mvn -B -DskipTests package

FROM eclipse-temurin:25-jre-alpine AS runtime
WORKDIR /app

RUN addgroup -S -g 10001 gallery \
    && adduser -S -D -H -u 10001 -G gallery gallery \
    && mkdir -p /var/lib/myfamilygallery \
    && chown -R 10001:10001 /app /var/lib/myfamilygallery

COPY --from=app-build --chown=10001:10001 /workspace/target/*.jar /app/app.jar

ENV GALLERY_STORAGE=/var/lib/myfamilygallery
EXPOSE 8080
VOLUME ["/var/lib/myfamilygallery"]
USER 10001:10001
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
