package com.myfamilygallery.service;

import com.drew.imaging.ImageMetadataReader;
import com.drew.lang.GeoLocation;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.ExifIFD0Directory;
import com.drew.metadata.exif.ExifSubIFDDirectory;
import com.drew.metadata.exif.GpsDirectory;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.myfamilygallery.model.Asset;
import com.myfamilygallery.model.ImportResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Stream;

@Service
public class GalleryService {
    private static final Set<String> MEDIA_EXTENSIONS = Set.of(
            "jpg", "jpeg", "png", "gif", "bmp", "webp", "heic", "heif", "tif", "tiff",
            "mp4", "mov", "m4v", "avi", "mkv", "wmv", "mpg", "mpeg", "webm", "3gp");
    private static final DateTimeFormatter ASSET_ID_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS");
    private final Path storage;
    private final Path assetsRoot;
    private final Path indexFile;
    private final ObjectMapper mapper;
    private final List<Asset> assets = Collections.synchronizedList(new ArrayList<>());
    private final List<City> cities;
    private final Map<String, String> countries;

    public GalleryService(@Value("${gallery.storage:data/gallery}") String storagePath) throws IOException {
        storage = Paths.get(storagePath).toAbsolutePath().normalize();
        assetsRoot = storage.resolve("assets");
        indexFile = storage.resolve("assets.json");
        Files.createDirectories(assetsRoot);
        mapper = new ObjectMapper();
        mapper.enable(SerializationFeature.INDENT_OUTPUT);
        cities = loadCities();
        countries = loadCountries();
        load();
    }

    private void load() throws IOException {
        if (!Files.exists(indexFile)) return;
        try (InputStream in = Files.newInputStream(indexFile)) {
            assets.addAll(mapper.readValue(in, new TypeReference<List<Asset>>() {}));
        }
        boolean enriched = false;
        for (Asset asset : assets) enriched |= resolveLocation(asset);
        if (enriched) save();
    }

    private List<City> loadCities() throws IOException {
        List<City> result = new ArrayList<>();
        try (InputStream input = getClass().getResourceAsStream("/data/cities.csv")) {
            if (input == null) throw new IOException("Missing location data: /data/cities.csv");
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
                reader.readLine();
                String line;
                while ((line = reader.readLine()) != null) {
                    List<String> row = parseCsvLine(line);
                    if (row.size() < 4) continue;
                    try {
                        double latitude = Double.parseDouble(row.get(1));
                        double longitude = Double.parseDouble(row.get(2));
                        if (!validCoordinates(latitude, longitude)) continue;
                        double latitudeRadians = Math.toRadians(latitude);
                        double longitudeRadians = Math.toRadians(longitude);
                        long population = row.size() > 4 && !row.get(4).isBlank()
                                ? Long.parseLong(row.get(4)) : 0;
                        result.add(new City(row.get(0), row.get(3), population,
                                Math.cos(latitudeRadians) * Math.cos(longitudeRadians),
                                Math.cos(latitudeRadians) * Math.sin(longitudeRadians),
                                Math.sin(latitudeRadians)));
                    } catch (NumberFormatException exception) {
                        throw new IOException("Invalid city coordinates in /data/cities.csv", exception);
                    }
                }
            }
        }
        if (result.isEmpty()) throw new IOException("No city records found in /data/cities.csv");
        return List.copyOf(result);
    }

    private Map<String, String> loadCountries() throws IOException {
        Map<String, String> result = new HashMap<>();
        try (InputStream input = getClass().getResourceAsStream("/data/countries.csv")) {
            if (input == null) throw new IOException("Missing location data: /data/countries.csv");
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
                reader.readLine();
                String line;
                while ((line = reader.readLine()) != null) {
                    List<String> row = parseCsvLine(line);
                    if (row.size() < 2) continue;
                    result.put(row.get(0), row.get(1));
                }
            }
        }
        if (result.isEmpty()) throw new IOException("No country records found in /data/countries.csv");
        return Map.copyOf(result);
    }

    private static List<String> parseCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char character = line.charAt(i);
            if (character == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    field.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (character == ',' && !quoted) {
                fields.add(field.toString());
                field.setLength(0);
            } else {
                field.append(character);
            }
        }
        fields.add(field.toString());
        return fields;
    }

    private boolean resolveLocation(Asset asset) {
        boolean changed = false;
        if (asset.getLatitude() == null || asset.getLongitude() == null) {
            double[] coordinates = parseCoordinates(asset.getLocation());
            if (coordinates != null) {
                asset.setLatitude(coordinates[0]);
                asset.setLongitude(coordinates[1]);
                changed = true;
            }
        }
        if (asset.getLatitude() == null || asset.getLongitude() == null ||
                !validCoordinates(asset.getLatitude(), asset.getLongitude())) return changed;

        City nearest = nearestCity(asset.getLatitude(), asset.getLongitude());
        if (nearest == null) return changed;
        if (asset.getCity() == null) {
            asset.setCity(nearest.name());
            changed = true;
        }
        if (asset.getCountryCode() == null) {
            asset.setCountryCode(nearest.countryCode());
            changed = true;
        }
        if (asset.getCountry() == null) {
            String country = countries.get(nearest.countryCode());
            if (country != null) {
                asset.setCountry(country);
                changed = true;
            }
        }
        return changed;
    }

    private City nearestCity(double latitude, double longitude) {
        double latitudeRadians = Math.toRadians(latitude);
        double longitudeRadians = Math.toRadians(longitude);
        double x = Math.cos(latitudeRadians) * Math.cos(longitudeRadians);
        double y = Math.cos(latitudeRadians) * Math.sin(longitudeRadians);
        double z = Math.sin(latitudeRadians);
        City nearest = null;
        double nearestDotProduct = Double.NEGATIVE_INFINITY;
        for (City city : cities) {
            double dotProduct = x * city.x() + y * city.y() + z * city.z();
            if (dotProduct > nearestDotProduct ||
                    (dotProduct == nearestDotProduct && nearest != null && city.population() > nearest.population())) {
                nearest = city;
                nearestDotProduct = dotProduct;
            }
        }
        return nearest;
    }

    private static double[] parseCoordinates(String location) {
        if (location == null) return null;
        String[] parts = location.split(",", -1);
        if (parts.length != 2) return null;
        try {
            double latitude = Double.parseDouble(parts[0].trim());
            double longitude = Double.parseDouble(parts[1].trim());
            return validCoordinates(latitude, longitude) ? new double[] { latitude, longitude } : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static boolean validCoordinates(double latitude, double longitude) {
        return Double.isFinite(latitude) && Double.isFinite(longitude) &&
                latitude >= -90 && latitude <= 90 && longitude >= -180 && longitude <= 180;
    }

    private record City(String name, String countryCode, long population, double x, double y, double z) {}

    private synchronized void save() throws IOException {
        Path temp = storage.resolve("assets.json.tmp");
        try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
            mapper.writeValue(writer, assets);
        }
        Files.move(temp, indexFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    public synchronized List<Asset> list() {
        return new ArrayList<>(assets);
    }

    public synchronized Asset get(String id) {
        return assets.stream().filter(asset -> asset.getId().equals(id)).findFirst().orElse(null);
    }

    public synchronized ImportResult importFolder(String folder) throws IOException {
        if (folder == null || folder.isBlank()) throw new IllegalArgumentException("A folder path is required");
        Path source = Paths.get(folder).toAbsolutePath().normalize();
        if (!Files.isDirectory(source)) throw new IllegalArgumentException("Folder does not exist or is not a directory");
        int imported = 0, duplicates = 0, skipped = 0;
        try (Stream<Path> paths = Files.walk(source)) {
            List<Path> files = paths.filter(Files::isRegularFile)
                    .filter(path -> MEDIA_EXTENSIONS.contains(extension(path).toLowerCase(Locale.ROOT)))
                    .toList();
            for (Path file : files) {
                try {
                    String hash = sha256(file);
                    if (assets.stream().anyMatch(asset -> hash.equals(asset.getSha256()))) {
                        duplicates++;
                        continue;
                    }
                    Asset asset = createAsset(file, hash);
                    assets.add(asset);
                    imported++;
                } catch (Exception ex) {
                    skipped++;
                }
            }
        }
        save();
        return new ImportResult(imported, duplicates, skipped,
                imported == 0 ? "No new assets found" : "Imported " + imported + " asset(s)");
    }

    public synchronized Asset importUpload(InputStream input, String originalName) throws Exception {
        String safeName = Paths.get(originalName).getFileName().toString().replaceAll("[^a-zA-Z0-9._-]", "_");
        Path staged = Files.createTempFile("myfamilygallery-", "-" + safeName);
        Files.copy(input, staged, StandardCopyOption.REPLACE_EXISTING);
        try {
            String hash = sha256(staged);
            Asset existing = assets.stream().filter(asset -> hash.equals(asset.getSha256())).findFirst().orElse(null);
            if (existing != null) return existing;
            Asset asset = createAsset(staged, hash, safeName);
            assets.add(asset);
            save();
            return asset;
        } finally {
            Files.deleteIfExists(staged);
        }
    }

    private Asset createAsset(Path file, String hash) throws IOException {
        return createAsset(file, hash, file.getFileName().toString());
    }

    private Asset createAsset(Path file, String hash, String originalName) throws IOException {
        String extension = extension(Paths.get(originalName));
        Instant captureTime = captureTime(file);
        LocalDateTime captureDateTime = LocalDateTime.ofInstant(captureTime, ZoneId.systemDefault());
        String year = captureDateTime.format(DateTimeFormatter.ofPattern("yyyy"));
        String month = captureDateTime.format(DateTimeFormatter.ofPattern("MM"));
        Path destinationDir = assetsRoot.resolve(year).resolve(month);
        Files.createDirectories(destinationDir);
        String id = uniqueId(captureDateTime, destinationDir, extension);
        Path destination = destinationDir.resolve(id + (extension.isEmpty() ? "" : "." + extension));
        Files.copy(file, destination);

        Asset asset = new Asset();
        asset.setId(id);
        asset.setOriginalName(originalName);
        asset.setRelativePath(storage.relativize(destination).toString().replace('\\', '/'));
        asset.setType(isImage(originalName) ? "image" : "video");
        asset.setSize(Files.size(destination));
        asset.setSha256(hash);
        asset.setImportedAt(Instant.now().toString());

        try {
            Metadata metadata = ImageMetadataReader.readMetadata(destination.toFile());
            ExifSubIFDDirectory exif = metadata.getFirstDirectoryOfType(ExifSubIFDDirectory.class);
            ExifIFD0Directory ifd0 = metadata.getFirstDirectoryOfType(ExifIFD0Directory.class);
            if (exif != null) {
                Date date = exif.getDateOriginal();
                if (date != null) {
                    asset.setTakenAt(date.toInstant().toString());
                }
            }
            if (asset.getTakenAt() == null) {
                asset.setTakenAt(LocalDateTime.ofInstant(Files.getLastModifiedTime(destination).toInstant(),
                        ZoneId.systemDefault()).toString());
            }
            if (ifd0 != null) {
                asset.setDeviceId(first(ifd0.getDescription(ExifIFD0Directory.TAG_MAKE),
                        ifd0.getDescription(ExifIFD0Directory.TAG_MODEL)));
            }
            GpsDirectory gps = metadata.getFirstDirectoryOfType(GpsDirectory.class);
            if (gps != null) {
                GeoLocation geo = gps.getGeoLocation();
                if (geo != null && validCoordinates(geo.getLatitude(), geo.getLongitude())) {
                    asset.setLatitude(geo.getLatitude());
                    asset.setLongitude(geo.getLongitude());
                    asset.setLocation(String.format(Locale.ROOT, "%.6f, %.6f",
                            geo.getLatitude(), geo.getLongitude()));
                    resolveLocation(asset);
                }
            }
        } catch (Exception ignored) {
            asset.setTakenAt(LocalDateTime.ofInstant(Files.getLastModifiedTime(destination).toInstant(),
                    ZoneId.systemDefault()).toString());
        }
        setDimensions(asset, destination);
        return asset;
    }

    private void setDimensions(Asset asset, Path file) {
        try {
            Metadata metadata = ImageMetadataReader.readMetadata(file.toFile());
            com.drew.metadata.MetadataException.class.getName();
            com.drew.metadata.jpeg.JpegDirectory jpeg =
                    metadata.getFirstDirectoryOfType(com.drew.metadata.jpeg.JpegDirectory.class);
            if (jpeg != null) {
                asset.setWidth(jpeg.getImageWidth());
                asset.setHeight(jpeg.getImageHeight());
            }
        } catch (Exception ignored) {
        }
        if (asset.getWidth() != null && asset.getHeight() != null) {
            asset.setOrientation(asset.getWidth() >= asset.getHeight() ? "landscape" : "portrait");
        } else {
            asset.setOrientation("unknown");
        }
    }

    private Instant captureTime(Path file) throws IOException {
        try {
            Metadata metadata = ImageMetadataReader.readMetadata(file.toFile());
            ExifSubIFDDirectory exif = metadata.getFirstDirectoryOfType(ExifSubIFDDirectory.class);
            Date date = exif == null ? null : exif.getDateOriginal();
            if (date != null) return date.toInstant();
        } catch (Exception ignored) {
        }
        return Files.getLastModifiedTime(file).toInstant();
    }

    private String uniqueId(LocalDateTime captureDateTime, Path destinationDir, String extension) {
        String base = captureDateTime.format(ASSET_ID_FORMAT);
        String id = base;
        int suffix = 1;
        while (idExists(id, destinationDir, extension)) {
            id = base + "_" + suffix++;
        }
        return id;
    }

    private boolean idExists(String id, Path destinationDir, String extension) {
        if (assets.stream().anyMatch(asset -> id.equals(asset.getId()))) return true;
        String fileName = id + (extension.isEmpty() ? "" : "." + extension);
        return Files.exists(destinationDir.resolve(fileName));
    }

    private static String sha256(Path file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = Files.newInputStream(file)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) digest.update(buffer, 0, read);
        }
        StringBuilder result = new StringBuilder();
        for (byte value : digest.digest()) result.append(String.format("%02x", value));
        return result.toString();
    }

    private static String extension(Path path) {
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot >= 0 ? name.substring(dot + 1) : "";
    }

    private static boolean isImage(String name) {
        String ext = "." + extension(Paths.get(name)).toLowerCase(Locale.ROOT);
        return Set.of(".jpg", ".jpeg", ".png", ".gif", ".bmp", ".webp", ".heic", ".heif", ".tif", ".tiff").contains(ext);
    }

    private static String first(String... values) {
        for (String value : values) if (value != null && !value.isBlank()) return value.trim();
        return null;
    }

    public Resource content(Asset asset) {
        Path file = storage.resolve(asset.getRelativePath());
        if (!Files.isRegularFile(file)) return null;
        return new FileSystemResource(file);
    }

    public Path getStorage() {
        return storage;
    }
}
