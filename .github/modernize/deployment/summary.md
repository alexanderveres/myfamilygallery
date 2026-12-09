# Containerization Summary — MyFamilyGallery

## Artifacts

- Added a root `Dockerfile` with separate Vue/Vite, Maven/Java 25 build stages and a Java 25 JRE runtime stage.
- Added `.dockerignore` to exclude local dependencies, build output, gallery data, and development metadata.

## Runtime configuration

- The image starts the Spring Boot executable JAR on port `8080` as UID/GID `10001`.
- `GALLERY_STORAGE` defaults to `/var/lib/myfamilygallery`, which is declared as a volume for persistent gallery files and metadata.
- UI assets are built into the application artifact; no external runtime service or secret is required for basic operation.
- No Azure resources were provisioned and no deployment was performed.

## Verification

- `npm.cmd run build`: succeeded.
- `mvn -B test`: succeeded; 8 tests passed.
- `mvn -B -DskipTests package`: succeeded; executable JAR generated.
- Docker image build and container HTTP check: not run. Docker CLI is installed, but it cannot connect to the Docker Desktop Linux engine (the engine named pipe is unavailable).

The Dockerfile and app packaging are prepared, but an actual image build/run remains to be verified once a Docker engine is running.
