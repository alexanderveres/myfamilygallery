# MyFamilyGallery Frozen Behavior Specification

This specification is frozen for pre-modernization and post-modernization
verification. It describes externally observable behavior and representative
fixtures derived from the application source snapshot.

## TC-001: Distinct capture years

- Given assets with capture dates in 2024, 2023, null, and `"unknown"`
- When `GET /api/assets/years` is used
- Then return `["2024", "2023"]` in descending order
- Ignored values are null or strings that do not begin with a four-digit year

## TC-002: Filter before pagination

- Given 2 image assets and 3 non-matching assets
- When `GET /api/assets?type=image&page=1&size=1`
- Then return the second matching asset in `content`
- Return `totalElements=2` and `totalPages=2`
- Return `page=1` and `size=1`

## TC-003: Reject invalid pagination

- When `page=-1` is requested
- Then return HTTP 400 with `"Page must be zero or greater"`
- When `size=101` is requested
- Then return HTTP 400 with `"Page size must be between 1 and 100"`
- Zero or negative page sizes are also invalid

## TC-004: Search by city or country

- Given an asset in Tokyo, Japan
- When the text search is `"tokyo"`
- Then the asset is included
- When the location filter is `"japan"`
- Then the asset is included
- Matching is case-insensitive across city and country fields

## TC-005: Filter assets by type, orientation, year, month, location, and text

- Filters are case-insensitive for type and orientation
- Year matching uses the first four capture-date characters
- Month matching uses the month portion when the capture date is available
- Location matching checks location, city, and country
- Text matching checks original name, location, city, country, and device ID
- Capture-date sorting is newest-first, with null dates last

## TC-006: Import a folder with duplicate and skipped accounting

- Given regular files beneath the source folder
- Only supported image and video extensions are candidates
- Every candidate is hashed with SHA-256
- SHA-256 matches are duplicates and are not copied
- Import failures are counted as skipped
- Return `imported`, `duplicates`, `skipped`, and an appropriate message
- Save the asset index only after processing the folder

## TC-007: Store imported folder assets by capture year and month

- Given source files with no recognized EXIF or media capture date
- Use file modification time as the fallback capture date
- Store each asset under `assets/<year>/<month>/<timestamp-id>.<ext>`
- Create collision-safe IDs by appending `_1`, `_2`, and so on
- Persist one relative-path asset entry for each copied file
- The fallback capture date must preserve the asset's local year and month

## TC-008: Import duplicate uploads

- Given an upload whose SHA-256 hash already exists
- Return the existing asset without copying or adding a duplicate index entry
- Sanitized upload names contain only ASCII letters, digits, dots, underscores,
  and hyphens

## TC-009: Resolve and persist GPS location metadata

- Given saved coordinates `"51.507400, -0.127800"` or equivalent asset fields
- Enrich the asset with nearest populated-place city, country code, and country
- For this fixture, resolve `51.507400, -0.127800` to London, GB, and
  United Kingdom
- Persist the enrichment to `assets.json`
- Existing latitude/longitude values are reused
- Invalid or out-of-range coordinates are ignored

Fixture: `testdata/location-lookup.csv` and
`testdata/legacy-assets.json`.

## TC-010: Media capture-date precedence

- For images, prefer EXIF original date, then EXIF digitized date,
  then image IFD date, then XMP creation date
- For MOV/MP4-family videos, prefer QuickTime metadata creation date
- AVI prefers its original date tag
- MP4/MOV container creation dates are format-specific fallbacks
- Unsupported or missing dates fall back to file modification time

## TC-011: Asset dimensions and orientation

- Given JPEG metadata with width and height
- Set both dimension fields and orientation to `landscape` when width >= height,
  otherwise `portrait`
- If dimensions are unavailable, set orientation to `unknown`

## TC-012: Asset content and storage endpoints

- `GET /api/assets/{id}` returns the asset or HTTP 404
- `GET /api/assets/{id}/content` returns inline content with a detected media
  content type, or HTTP 404 if the asset or file is missing
- `POST /api/import/folder` imports a server-side folder
- `POST /api/import/files` accepts multipart files and returns imported assets
- `GET /api/storage` returns the configured absolute storage path
- Folder and upload operations reject null, blank, or invalid source folders
  where applicable
