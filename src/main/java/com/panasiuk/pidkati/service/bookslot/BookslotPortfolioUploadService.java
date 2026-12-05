package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.PortfolioAssetAdminDto;
import com.panasiuk.pidkati.service.bookslot.storage.BookslotObjectStorage;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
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
    private final BookslotObjectStorage objectStorage;

    public String storeFile(String workspaceId, MultipartFile file) {
        workspaceGuard.assertCanAccessWorkspace(workspaceId);
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "file_required");
        }
        String contentType = file.getContentType() == null ? "" : file.getContentType();
        if (!ALLOWED.contains(contentType)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "unsupported_media");
        }
        BookslotPortfolioMediaLimits.assertWithinLimit(file, contentType);
        if (workspaceId == null || !workspaceId.matches("[A-Za-z0-9_-]{1,80}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "workspace_required");
        }
        String filename = "pf_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10) + extension(contentType);
        String key = workspaceId + "/" + filename;
        try (InputStream body = file.getInputStream()) {
            objectStorage.put(key, body, file.getSize(), contentType);
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "upload_failed");
        }
        String publicUrl = objectStorage.publicUrl(key);
        if (publicUrl != null && !publicUrl.isBlank()) {
            return publicUrl;
        }
        return "/api/v1/bookslot/public/portfolio-files/" + key;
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
        if (workspaceId == null || !workspaceId.matches("[A-Za-z0-9_-]{1,80}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "workspace_required");
        }
        if (!filename.matches("pf_[a-zA-Z0-9]{6,16}\\.(jpg|jpeg|png|webp|gif|mp4|webm|mov)")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invalid_filename");
        }
        return objectStorage.get(workspaceId + "/" + filename);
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
