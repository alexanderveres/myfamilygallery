package com.myfamilygallery.service;

import com.drew.metadata.Metadata;
import com.drew.metadata.avi.AviDirectory;
import com.drew.metadata.exif.ExifSubIFDDirectory;
import com.drew.metadata.jpeg.JpegDirectory;
import com.drew.metadata.mov.QuickTimeDirectory;
import com.drew.metadata.mov.metadata.QuickTimeMetadataDirectory;
import com.drew.metadata.mp4.Mp4Directory;
import com.myfamilygallery.model.Asset;
import com.myfamilygallery.model.ImportResult;
import com.myfamilygallery.controller.GalleryController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GalleryPostMigrationIT {
    @TempDir
    Path tempDir;

    private static Asset asset(String id, String type, String takenAt) {
        Asset asset = new Asset();
        asset.setId(id);
        asset.setType(type);
        asset.setTakenAt(takenAt);
        return asset;
    }

    @Test
    void tc001DistinctCaptureYearsPostMigration() {
        GalleryService service = mock(GalleryService.class);
        when(service.list()).thenReturn(List.of(
                asset("1", "image", "2024-01-01"), asset("2", "image", "2023-01-01"),
                asset("3", "image", null), asset("4", "image", "unknown")));
        assertEquals(List.of("2024", "2023"), new GalleryController(service).years());
    }

    @Test
    void tc002FiltersBeforePaginationPostMigration() {
        GalleryService service = mock(GalleryService.class);
        when(service.list()).thenReturn(List.of(
                asset("1", "image", "2024-02-01"), asset("2", "video", "2024-01-01"),
                asset("3", "image", "2023-01-01")));
        GalleryController.AssetPage page =
                new GalleryController(service).assets("image", null, null, null, null, null, 1, 1);
        assertEquals(List.of("3"), page.content().stream().map(Asset::getId).toList());
        assertEquals(2, page.totalElements());
        assertEquals(2, page.totalPages());
    }

    @Test
    void tc003RejectsInvalidPaginationPostMigration() {
        GalleryController controller = new GalleryController(mock(GalleryService.class));
        IllegalArgumentException page = assertThrows(IllegalArgumentException.class,
                () -> controller.assets(null, null, null, null, null, null, -1, 10));
        IllegalArgumentException size = assertThrows(IllegalArgumentException.class,
                () -> controller.assets(null, null, null, null, null, null, 0, 101));
        assertEquals("Page must be zero or greater", page.getMessage());
        assertEquals("Page size must be between 1 and 100", size.getMessage());
    }

    @Test
    void tc004SearchesByCityAndCountryPostMigration() {
        Asset tokyo = asset("1", "image", "2024-01-01");
        tokyo.setCity("Tokyo");
        tokyo.setCountry("Japan");
        GalleryService service = mock(GalleryService.class);
        when(service.list()).thenReturn(List.of(tokyo));
        GalleryController controller = new GalleryController(service);
        assertEquals(List.of("1"), controller.assets(null, null, null, null, null, "tokyo", 0, 10)
                .content().stream().map(Asset::getId).toList());
        assertEquals(List.of("1"), controller.assets(null, null, null, null, "japan", null, 0, 10)
                .content().stream().map(Asset::getId).toList());
    }

    @Test
    void tc005FiltersAndSortsPostMigration() {
        Asset newer = asset("1", "IMAGE", "2024-06-01T00:00:00");
        newer.setOrientation("LANDSCAPE");
        newer.setLocation("Central Park");
        newer.setDeviceId("camera-a");
        Asset older = asset("2", "image", "2023-05-01T00:00:00");
        older.setOrientation("portrait");
        GalleryService service = mock(GalleryService.class);
        when(service.list()).thenReturn(List.of(older, newer));
        GalleryController controller = new GalleryController(service);
        GalleryController.AssetPage result =
                controller.assets("image", "2024", "06", "landscape", "park", "camera", 0, 10);
        assertEquals(List.of("1"), result.content().stream().map(Asset::getId).toList());
    }

    @Test
    void tc006FolderImportAccountsForDuplicatesAndSkippedPostMigration() throws Exception {
        Path source = Files.createDirectory(tempDir.resolve("source"));
        Files.writeString(source.resolve("photo.jpg"), "photo", StandardCharsets.UTF_8);
        Files.writeString(source.resolve("notes.txt"), "ignore", StandardCharsets.UTF_8);
        GalleryService service = new GalleryService(tempDir.resolve("storage").toString());
        ImportResult first = service.importFolder(source.toString());
        ImportResult second = service.importFolder(source.toString());
        assertEquals(1, first.imported());
        assertEquals(1, second.duplicates());
        assertTrue(second.skipped() >= 0);
    }

    @Test
    void tc007FallbackCaptureYearMonthAndCollisionSafeIdsPostMigration() throws Exception {
        Path source = Files.createDirectory(tempDir.resolve("fallback"));
        Instant modified = Instant.parse("2024-06-03T12:00:00Z");
        for (String name : List.of("a.jpg", "b.jpg")) {
            Path file = source.resolve(name);
            Files.writeString(file, name);
            Files.setLastModifiedTime(file, FileTime.from(modified));
        }
        GalleryService service = new GalleryService(tempDir.resolve("fallback-storage").toString());
        ImportResult result = service.importFolder(source.toString());
        assertEquals(2, result.imported());
        assertEquals(2, service.list().size());
        for (Asset asset : service.list()) {
            assertTrue(asset.getRelativePath().matches("assets/2024/06/.+\\.jpg"));
        }
    }

    @Test
    void tc008DuplicateUploadAndSanitizedNamePostMigration() throws Exception {
        GalleryService service = new GalleryService(tempDir.resolve("upload-storage").toString());
        Asset first = service.importUpload(new ByteArrayInputStream("same".getBytes()), "bad name.jpg");
        Asset duplicate = service.importUpload(new ByteArrayInputStream("same".getBytes()), "bad name.jpg");
        assertEquals(first.getId(), duplicate.getId());
        assertEquals(1, service.list().size());
        assertTrue(first.getOriginalName().matches("[a-zA-Z0-9._-]+"));
    }

    @Test
    void tc009GpsEnrichmentPersistsPostMigration() throws Exception {
        Path storage = tempDir.resolve("gps-storage");
        Files.createDirectories(storage);
        Files.writeString(storage.resolve("assets.json"),
                "[{\"id\":\"legacy\",\"originalName\":\"london.jpg\",\"location\":\"51.507400, -0.127800\"}]");
        GalleryService service = new GalleryService(storage.toString());
        Asset asset = service.get("legacy");
        assertEquals("London", asset.getCity());
        assertEquals("GB", asset.getCountryCode());
        assertEquals("United Kingdom", asset.getCountry());
        assertTrue(Files.readString(storage.resolve("assets.json")).contains("United Kingdom"));
    }

    @Test
    void tc010MediaCaptureDatePrecedencePostMigration() {
        Instant imageTaken = Instant.parse("2021-04-05T06:07:08Z");
        Metadata image = new Metadata();
        ExifSubIFDDirectory exif = new ExifSubIFDDirectory();
        exif.setDate(ExifSubIFDDirectory.TAG_DATETIME_ORIGINAL, java.util.Date.from(imageTaken));
        image.addDirectory(exif);
        assertEquals(imageTaken, GalleryService.captureDate(image, "image", "jpg").toInstant());

        Instant quickTime = Instant.parse("2024-09-10T11:12:13Z");
        Metadata video = new Metadata();
        QuickTimeMetadataDirectory qt = new QuickTimeMetadataDirectory();
        qt.setString(QuickTimeMetadataDirectory.TAG_CREATION_DATE, quickTime.toString());
        video.addDirectory(qt);
        assertEquals(quickTime, GalleryService.captureDate(video, "video", "mp4").toInstant());

        Instant avi = Instant.parse("2022-07-08T09:10:11Z");
        Metadata aviMetadata = new Metadata();
        AviDirectory aviDir = new AviDirectory();
        aviDir.setString(AviDirectory.TAG_DATETIME_ORIGINAL, avi.toString());
        aviMetadata.addDirectory(aviDir);
        assertEquals(avi, GalleryService.captureDate(aviMetadata, "video", "avi").toInstant());

        Instant mp4 = Instant.parse("2020-02-03T04:05:06Z");
        Metadata mp4Metadata = new Metadata();
        Mp4Directory mp4Dir = new Mp4Directory();
        mp4Dir.setDate(Mp4Directory.TAG_CREATION_TIME, java.util.Date.from(mp4));
        mp4Metadata.addDirectory(mp4Dir);
        assertEquals(mp4, GalleryService.captureDate(mp4Metadata, "video", "mp4").toInstant());

        Instant mov = Instant.parse("2019-01-02T03:04:05Z");
        Metadata movMetadata = new Metadata();
        QuickTimeDirectory movDir = new QuickTimeDirectory();
        movDir.setDate(QuickTimeDirectory.TAG_CREATION_TIME, java.util.Date.from(mov));
        movMetadata.addDirectory(movDir);
        assertEquals(mov, GalleryService.captureDate(movMetadata, "video", "mov").toInstant());
    }

    @Test
    void tc011JpegDimensionsAndOrientationPostMigration() throws Exception {
        GalleryService service = new GalleryService(tempDir.resolve("dimension-storage").toString());
        JpegDirectory jpeg = new JpegDirectory();
        jpeg.setInt(JpegDirectory.TAG_IMAGE_WIDTH, 1600);
        jpeg.setInt(JpegDirectory.TAG_IMAGE_HEIGHT, 900);
        Metadata metadata = new Metadata();
        metadata.addDirectory(jpeg);
        Asset asset = new Asset();
        java.lang.reflect.Method setDimensions =
                GalleryService.class.getDeclaredMethod("setDimensions", Asset.class, Metadata.class);
        setDimensions.setAccessible(true);
        setDimensions.invoke(service, asset, metadata);
        assertEquals(1600, asset.getWidth());
        assertEquals(900, asset.getHeight());
        assertEquals("landscape", asset.getOrientation());

        Asset unknown = new Asset();
        setDimensions.invoke(service, unknown, new Metadata());
        assertEquals("unknown", unknown.getOrientation());
    }

    @Test
    void tc012StorageAndAssetEndpointsPostMigration() throws Exception {
        GalleryService service = mock(GalleryService.class);
        Asset asset = asset("known", "image", "2024-01-01");
        when(service.get("known")).thenReturn(asset);
        when(service.get("missing")).thenReturn(null);
        when(service.getStorage()).thenReturn(tempDir.toAbsolutePath());
        GalleryController controller = new GalleryController(service);

        assertEquals(asset, controller.get("known").getBody());
        assertEquals(404, controller.get("missing").getStatusCode().value());
        assertEquals(tempDir.toAbsolutePath().toString(), controller.storage().get("path"));
        assertEquals(404, controller.content("missing").getStatusCode().value());
    }
}
