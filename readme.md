# My Family Gallery

## Introduction
My Family Gallery is an application for organizing and archiving family photos and videos.

## Features
- Upload photos and videos from your browser, or import media from a folder accessible to the server.
- View photos and videos in a paginated gallery, with filters for media type, capture year and month, orientation, and location.
- Search by filename, city, country, or device.
- Read available media metadata, including capture date, dimensions, device, and GPS coordinates.
- Detect duplicate files by content hash and skip them during import.
- Resolve GPS coordinates to the nearest populated place and its country.

## Use cases

To add media, upload selected files in the browser or provide a folder path that is accessible to the server. The application copies new media into its storage directory, reads available metadata, and records the asset details in a JSON index. Files with duplicate content are skipped.

You can browse the library by media type, capture year or month, orientation, and location, and search by filename, city, country, or device. The stored media and JSON index can be backed up together using your usual file backup tools.

## Technical stack
- Backend: Java 25, Spring Boot, and Maven.
- UI: Vue 3 and Vite.
- Storage: media files on the local filesystem, with metadata in a JSON index (`assets.json`); no external database is used.

## Running the application

Prerequisites:
- Java 25+
- Maven 3.9+
- Node.js and npm

Build the UI and package the backend from the repository root:

```powershell
npm ci
npm run build
mvn package
```

Start the application (after building the UI):

```powershell
mvn spring-boot:run
```

Open `http://localhost:8080`.

Use **Upload files** to send selected photos or videos from your browser. **Import folder** takes a path on the server, not a folder path on the browser's computer. By default, imported files are stored under `data/gallery/assets/<year>/<month>` and their metadata and duplicate-detection hashes are saved in `data/gallery/assets.json`. Set the `GALLERY_STORAGE` environment variable or the `gallery.storage` Spring property to change the storage directory.

Available npm scripts:

- `npm run build` - build the Vue UI and copy its output into the Spring Boot static resources.
- `npm run dev` - start the Vite UI development server. The Vite configuration does not proxy API requests to the Spring Boot application.

## Running with Docker

Prerequisite: Docker Engine or Docker Desktop. From the repository root, build the image (the Dockerfile builds the UI and Java application):

```powershell
docker build --tag myfamilygallery:local .
```

Run it as a detached container named `myfamilygallery`, publishing host port `8080` to the application's container port `8080`:

```powershell
docker run --detach --name myfamilygallery --publish 8080:8080 --volume myfamilygallery-data:/var/lib/myfamilygallery myfamilygallery:local
```

Open `http://localhost:8080`. The named volume `myfamilygallery-data` persists imported assets and metadata across container replacements. The image defaults `GALLERY_STORAGE` to `/var/lib/myfamilygallery`, the mounted volume location. To use a different storage path, set `GALLERY_STORAGE` and mount persistent storage at that same container path; for example, replace the `--volume` argument with `--volume myfamilygallery-data:/gallery-data` and add `--env GALLERY_STORAGE=/gallery-data`.

The container runs as non-root UID/GID `10001` and listens on port `8080`. The current application configuration permits multipart uploads and requests up to `1GB` each. No additional runtime environment variables are required by the image.

Useful container commands:

```powershell
docker logs --follow myfamilygallery
docker stop myfamilygallery
docker start myfamilygallery
```

To remove the stopped container, run `docker rm myfamilygallery`. The named data volume is separate and is not removed with the container.

GPS coordinates are retained on each asset and matched to the nearest populated place in the bundled `src/main/resources/data/cities.csv` lookup. The associated country is stored with the asset, displayed in the gallery, and included in location filtering and search. Country capital coordinates are included in `countries.csv` for reference. Existing assets with saved GPS coordinates are enriched when the application starts.

Capture dates are read from available metadata: images prefer EXIF original/digitized dates, then the image IFD date and XMP creation dates; MOV, MP4, M4V, and 3GP files prefer QuickTime media creation metadata, then container creation times; AVI files use their original date tag when available. Other recognized metadata dates are also checked. If no supported capture date is present, the file modification time is used. Some video containers may not expose a recognized capture-date tag to the metadata reader.

The city and country CSVs are derived from the [GeoNames global gazetteer](https://www.geonames.org/), using its `cities500.zip` and `countryInfo.txt` downloads. GeoNames data is licensed under [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/); attribution: GeoNames (https://www.geonames.org/). The data is provided as-is and may not reflect every small settlement or boundary.

## REST API

- `GET /api/assets` - browse and filter assets; accepts `type`, `year`, `month`, `orientation`, `location`, and `q` (searches filename, city, country, and device), as well as `page` (zero-based, default `0`) and `size` (default `50`, maximum `100`). Returns a page containing `content`, `page`, `size`, `totalElements`, and `totalPages`.
- `GET /api/assets/years` - list the distinct capture years present in the library, newest first
- `GET /api/assets/{id}` - get asset metadata
- `GET /api/assets/{id}/content` - retrieve an asset
- `POST /api/import/folder` - import a folder on the server with body `{"folder":"C:\\path\\to\\photos"}`; recursively scans supported media files
- `POST /api/import/files` - multipart upload with `files`
- `GET /api/storage` - get the configured storage path
