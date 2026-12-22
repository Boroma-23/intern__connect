package com.internconnect.common;

import com.internconnect.config.AppProperties;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.LinkOption;
import java.util.Set;
import java.util.UUID;

@Service
public class FileStorageService {
    private static final Set<String> ALLOWED_EXTENSIONS = Set.of("png", "jpg", "jpeg", "webp", "gif", "mp4", "webm", "pdf");
    private static final long MAX_BYTES = 10L * 1024L * 1024L;
    private final Path baseDir;

    public FileStorageService(AppProperties props) {
        this.baseDir = Paths.get(props.getStorage().getUploadDir()).toAbsolutePath().normalize();
    }

    public StoredFile store(MultipartFile file, String folder) {
        if (file == null || file.isEmpty()) {
            throw ApiException.badRequest("Uploaded file is empty.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw ApiException.badRequest("File exceeds maximum allowed size of 10 MB.");
        }
        String original = StringUtils.cleanPath(file.getOriginalFilename() == null ? "file" : file.getOriginalFilename());
        int dot = original.lastIndexOf('.');
        String ext = dot >= 0 ? original.substring(dot + 1).toLowerCase() : "";
        if (!ALLOWED_EXTENSIONS.contains(ext)) {
            throw ApiException.badRequest("Unsupported file type: " + ext);
        }
        try {
            Path targetDir = baseDir.resolve(folder).normalize();
            if (!targetDir.startsWith(baseDir)) {
                throw ApiException.badRequest("Invalid upload path.");
            }
            Files.createDirectories(targetDir);
            Path realBase = baseDir.toRealPath();
            Path realTargetDir = targetDir.toRealPath();
            if (!realTargetDir.startsWith(realBase)) {
                throw ApiException.badRequest("Invalid upload directory.");
            }
            String storedName = UUID.randomUUID() + "." + ext;
            Path target = realTargetDir.resolve(storedName).normalize();
            if (!target.startsWith(targetDir)) {
                throw ApiException.badRequest("Invalid file destination.");
            }
            file.transferTo(target);
            String url = "/api/v1/files/" + folder + "/" + storedName;
            return new StoredFile(storedName, file.getContentType() == null ? "application/octet-stream" : file.getContentType(), file.getSize(), url, ext);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to store uploaded file", e);
        }
    }

    public Path resolve(String folder, String filename) {
        Path p = baseDir.resolve(folder).resolve(filename).normalize();
        if (!p.startsWith(baseDir) || !Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)) {
            throw ApiException.notFound("File not found.");
        }
        try {
            Path realBase = baseDir.toRealPath();
            Path realFile = p.toRealPath();
            if (!realFile.startsWith(realBase) || !Files.isRegularFile(realFile, LinkOption.NOFOLLOW_LINKS)) {
                throw ApiException.notFound("File not found.");
            }
            return realFile;
        } catch (IOException e) {
            throw ApiException.notFound("File not found.");
        }
    }

    public record StoredFile(String fileName, String contentType, long sizeBytes, String url, String extension) {}
}
