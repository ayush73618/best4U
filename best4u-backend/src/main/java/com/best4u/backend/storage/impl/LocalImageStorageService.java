package com.best4u.backend.storage.impl;

import com.best4u.backend.common.ApiException;
import com.best4u.backend.storage.ImageStorageService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Local-disk implementation behind the ImageStorageService interface, so
// moving to S3/R2 means one new class. Files here don't survive a redeploy
// to a fresh container: mount a volume or switch to object storage in production.
@Service
public class LocalImageStorageService implements ImageStorageService {

    private static final int MAX_FILES = 10;

    @Value("${best4u.upload.dir}")
    private String uploadDir;

    @Value("${best4u.upload.public-path}")
    private String publicPath;

    @Override
    public List<String> storeAll(List<MultipartFile> files) throws IOException {
        if (files == null || files.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "At least one image is required.");
        }
        if (files.size() > MAX_FILES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "You can upload at most " + MAX_FILES + " images.");
        }
        List<String> urls = new ArrayList<>();
        for (MultipartFile file : files) {
            urls.add(storeOne(file));
        }
        return urls;
    }

    private String storeOne(MultipartFile file) throws IOException {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "One of the uploaded files is empty.");
        }
        // The extension comes from the file's real content (magic bytes), never from
        // the client-supplied name or content-type, so .html/.svg can't be stored.
        String extension = detectExtension(file);
        if (extension == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "\"" + file.getOriginalFilename() + "\" isn't a supported image (JPEG, PNG, GIF or WebP).");
        }

        Path dir = Path.of(uploadDir);
        Files.createDirectories(dir);

        String filename = UUID.randomUUID() + extension;
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, dir.resolve(filename), StandardCopyOption.REPLACE_EXISTING);
        }
        return publicPath + "/" + filename;
    }

    private String detectExtension(MultipartFile file) throws IOException {
        byte[] h = new byte[12];
        int n;
        try (InputStream in = file.getInputStream()) {
            n = in.readNBytes(h, 0, h.length);
        }
        if (n >= 3 && (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF) return ".jpg";
        if (n >= 8 && (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G') return ".png";
        if (n >= 6 && h[0] == 'G' && h[1] == 'I' && h[2] == 'F' && h[3] == '8') return ".gif";
        if (n >= 12 && h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P') return ".webp";
        return null;
    }
}
