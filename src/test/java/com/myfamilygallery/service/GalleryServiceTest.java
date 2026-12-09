package com.myfamilygallery.service;

import com.myfamilygallery.model.Asset;
import com.drew.metadata.Metadata;
import com.drew.metadata.avi.AviDirectory;
import com.drew.metadata.exif.ExifSubIFDDirectory;
import com.drew.metadata.mov.QuickTimeDirectory;
import com.drew.metadata.mov.metadata.QuickTimeMetadataDirectory;
import com.drew.metadata.mp4.Mp4Directory;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GalleryServiceTest {
    @TempDir
    Path tempDir;

    @Test
    void createsTimestampIdsInYearAndMonthFoldersAndAvoidsCollisions() throws Exception {
        Path source = Files.createDirectory(tempDir.resolve("source"));
        Instant modifiedAt = Instant.parse("2024-06-03T12:00:00Z");
        for (String fileName : Set.of("first.jpg", "second.jpg")) {
            Path file = source.resolve(fileName);
            Files.write(file, fileName.getBytes());
            Files.setLastModifiedTime(file, FileTime.from(modifiedAt));
        }

        Path storage = tempDir.resolve("storage");
        GalleryService gallery = new GalleryService(storage.toString());
        gallery.importFolder(source.toString());

        LocalDateTime captureDateTime = LocalDateTime.ofInstant(modifiedAt, ZoneId.systemDefault());
        String timestamp = captureDateTime.format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS"));
        String year = captureDateTime.format(DateTimeFormatter.ofPattern("yyyy"));
        String month = captureDateTime.format(DateTimeFormatter.ofPattern("MM"));
        Set<String> ids = gallery.list().stream().map(Asset::getId).collect(Collectors.toSet());

        assertEquals(Set.of(timestamp, timestamp + "_1"), ids);
        for (Asset asset : gallery.list()) {
            assertEquals("assets/" + year + "/" + month + "/" + asset.getId() + ".jpg",
                    asset.getRelativePath());
            assertTrue(Files.isRegularFile(storage.resolve(asset.getRelativePath())));
        }
    }

    @Test
    void resolvesAndPersistsCityAndCountryForExistingGpsCoordinates() throws Exception {
        Path storage = tempDir.resolve("storage");
        Files.createDirectories(storage);
        Files.writeString(storage.resolve("assets.json"), """
                [{
                  "id":"legacy",
                  "originalName":"london.jpg",
                  "location":"51.507400, -0.127800"
                }]
                """);

        GalleryService gallery = new GalleryService(storage.toString());
        Asset resolved = gallery.get("legacy");
        Asset persisted = JsonMapper.builder().build().readValue(
                storage.resolve("assets.json"),
                new TypeReference<java.util.List<Asset>>() {}).get(0);

        assertEquals("London", resolved.getCity());
        assertEquals("United Kingdom", resolved.getCountry());
        assertEquals("GB", resolved.getCountryCode());
        assertEquals(51.5074, resolved.getLatitude());
        assertEquals(-0.1278, resolved.getLongitude());
        assertEquals(resolved.getCity(), persisted.getCity());
        assertEquals(resolved.getCountry(), persisted.getCountry());
    }

    @Test
    void selectsCaptureDateAccordingToAssetTypeAndVideoFormat() {
        Instant imageTaken = Instant.parse("2021-04-05T06:07:08Z");
        Instant mediaCreated = Instant.parse("2024-09-10T11:12:13Z");
        Metadata metadata = new Metadata();
        ExifSubIFDDirectory exif = new ExifSubIFDDirectory();
        exif.setDate(ExifSubIFDDirectory.TAG_DATETIME_ORIGINAL, java.util.Date.from(imageTaken));
        metadata.addDirectory(exif);
        QuickTimeMetadataDirectory quickTime = new QuickTimeMetadataDirectory();
        quickTime.setString(QuickTimeMetadataDirectory.TAG_CREATION_DATE, mediaCreated.toString());
        metadata.addDirectory(quickTime);

        assertEquals(imageTaken, GalleryService.captureDate(metadata, "image", "jpg").toInstant());
        assertEquals(mediaCreated, GalleryService.captureDate(metadata, "video", "mp4").toInstant());
    }

    @Test
    void usesFormatSpecificFallbackDatesForAviAndMp4() {
        Instant aviCreated = Instant.parse("2022-07-08T09:10:11Z");
        Metadata aviMetadata = new Metadata();
        AviDirectory avi = new AviDirectory();
        avi.setString(AviDirectory.TAG_DATETIME_ORIGINAL, "2022-07-08T09:10:11Z");
        aviMetadata.addDirectory(avi);
        assertEquals(aviCreated, GalleryService.captureDate(aviMetadata, "video", "avi").toInstant());

        Instant mp4Created = Instant.parse("2020-02-03T04:05:06Z");
        Metadata mp4Metadata = new Metadata();
        Mp4Directory mp4 = new Mp4Directory();
        mp4.setDate(Mp4Directory.TAG_CREATION_TIME, java.util.Date.from(mp4Created));
        mp4Metadata.addDirectory(mp4);
        assertEquals(mp4Created, GalleryService.captureDate(mp4Metadata, "video", "mp4").toInstant());

        Instant movCreated = Instant.parse("2019-01-02T03:04:05Z");
        Metadata movMetadata = new Metadata();
        QuickTimeDirectory quickTime = new QuickTimeDirectory();
        quickTime.setDate(QuickTimeDirectory.TAG_CREATION_TIME, java.util.Date.from(movCreated));
        movMetadata.addDirectory(quickTime);
        assertEquals(movCreated, GalleryService.captureDate(movMetadata, "video", "mov").toInstant());
    }
}
