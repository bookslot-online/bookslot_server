package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.PortfolioAssetAdminDto;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BookslotPortfolioUploadService {

    private static final Set<String> ALLOWED = Set.of(
            "image/jpeg", "image/png", "image/webp", "image/gif",
            "video/mp4", "video/webm", "video/quicktime");

    private final BookslotAdminPortfolioService portfolioService;
    private final BookslotWorkspaceGuard workspaceGuard;

    @Value("${bookslot.portfolio.upload-dir:./data/bookslot-uploads}")
    private String uploadDir;

    public String storeFile(String workspaceId, MultipartFile file) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "file_required");
        }
        String contentType = file.getContentType() == null ? "" : file.getContentType();
        if (!ALLOWED.contains(contentType)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "unsupported_media");
        }
        String ext = extension(contentType);
        String id = "pf_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
        Path dir = Path.of(uploadDir, workspaceId).toAbsolutePath().normalize();
        try {
            Files.createDirectories(dir);
            Path target = dir.resolve(id + ext);
            file.transferTo(target.toFile());
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "upload_failed");
        }
        return "/api/v1/bookslot/public/portfolio-files/" + workspaceId + "/" + id + ext;
    }

    public PortfolioAssetAdminDto store(String workspaceId, MultipartFile file, String caption) {
        String path = storeFile(workspaceId, file);
        String id = path.substring(path.lastIndexOf('/') + 1).replaceFirst("\\.[^.]+$", "");
        String text = caption == null ? "" : caption.trim();
        PortfolioAssetAdminDto dto = new PortfolioAssetAdminDto()
                .setId(id)
                .setWorkspaceId(workspaceId)
                .setAssetPath(path)
                .setCaptionsByLocale(text.isEmpty() ? Map.of() : Map.of("uk", text, "en", text, "cs", text))
                .setSortIndex(0)
                .setPublished(true);
        return portfolioService.create(dto);
    }

    public Resource load(String workspaceId, String filename) {
        if (!filename.matches("pf_[a-zA-Z0-9]{6,16}\\.(jpg|jpeg|png|webp|gif|mp4|webm|mov)")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid_filename");
        }
        Path file = Path.of(uploadDir, workspaceId, filename).toAbsolutePath().normalize();
        Path root = Path.of(uploadDir).toAbsolutePath().normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "file_not_found");
        }
        return new FileSystemResource(file);
    }

    private static String extension(String contentType) {
        return switch (contentType) {
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            case "image/gif" -> ".gif";
            case "video/mp4" -> ".mp4";
            case "video/webm" -> ".webm";
            case "video/quicktime" -> ".mov";
            default -> ".jpg";
        };
    }
}
