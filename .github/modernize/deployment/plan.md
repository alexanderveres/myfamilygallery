# Containerization Plan — MyFamilyGallery

## Goal and scope

Prepare the upgraded Java application to build and run as a production container image. This is a local containerization task only: do not provision Azure resources, deploy, or modify application source code.

## Application/service detected

- **Service:** MyFamilyGallery, repository root (`D:/Projects/Private/GIT/myfamilygallery`)
- **Runtime:** Java 25, Spring Boot 4.2.0, Maven; Spring Boot executable JAR listens on port 8080.
- **UI build:** Vue 3/Vite, Node/npm. `npm run build` writes static UI assets under `src/main/resources/static`, and Maven packages them with the backend.
- **Persistent data:** Gallery files and JSON index are written below `GALLERY_STORAGE` (default `data/gallery`). This must be configured as a writable mounted volume when running the container to retain imported media.
- **External service dependencies:** None detected for basic execution; the application uses local filesystem storage and bundled city/country data.

## Files in scope

1. `Dockerfile` — multi-stage frontend/backend build and minimal Java runtime, using Java 25; launch the packaged Spring Boot JAR as a non-root user.
2. `.dockerignore` — exclude local build output, dependencies, repository metadata, editor files, and local gallery data from the image build context.
3. `.github/modernize/deployment/plan.md` — this execution plan.
4. `.github/modernize/deployment/progress.md` — task tracking.
5. `.github/modernize/deployment/summary.md` — completion summary.

No application source files, cloud/IaC files, or deployment resources are in scope.

## Execution and validation steps

1. Create a multi-stage Dockerfile that installs frontend dependencies reproducibly (`npm ci`), builds the UI, packages the Spring Boot application with Maven using Java 25, and copies only the executable JAR into a Java 25 runtime image. Configure port 8080 and a non-root runtime user.
2. Add `.dockerignore` so local `node_modules`, Maven `target`, local gallery data, and unrelated files are not included in the Docker build context.
3. Build the image locally using the repository Dockerfile. If Docker is unavailable, record that limitation and still run the available Maven/frontend build checks.
4. If the local Docker engine is available, start the image with a temporary writable data volume and verify the HTTP application responds on port 8080; stop and remove only the container created for this check.
5. Record validation outcomes and any limitations in progress and summary. Do not provision cloud resources or deploy.

## Container usage notes

- Expose/publish container port `8080`.
- Set `GALLERY_STORAGE` to a writable path and mount persistent storage there, for example `/var/lib/myfamilygallery`; do not bake gallery data into the image.
- No secrets are required for the described local execution.
