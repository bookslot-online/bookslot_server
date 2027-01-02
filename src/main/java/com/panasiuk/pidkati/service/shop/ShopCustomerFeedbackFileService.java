package com.panasiuk.pidkati.service.shop;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@Slf4j
public class ShopCustomerFeedbackFileService {

  private static final int MAX_SCREENSHOTS = 5;
  private static final int MAX_BYTES_PER_IMAGE = 2 * 1024 * 1024;
  private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
      "image/png",
      "image/jpeg",
      "image/jpg",
      "image/webp",
      "image/gif");

  private final Path uploadRoot;

  public ShopCustomerFeedbackFileService(
      @Value("${shop.feedback.upload-dir:./data/feedback-uploads}") String uploadDir) {
    this.uploadRoot = Paths.get(uploadDir).toAbsolutePath().normalize();
    try {
      Files.createDirectories(uploadRoot);
      log.info("Feedback screenshot upload directory: {}", uploadRoot);
    } catch (IOException e) {
      throw new IllegalStateException("Failed to create feedback upload directory: " + uploadRoot, e);
    }
  }

  public List<String> saveScreenshots(String feedbackId, List<MultipartFile> screenshots) {
    if (screenshots == null || screenshots.isEmpty()) {
      return List.of();
    }
    List<MultipartFile> files = screenshots.stream()
        .filter(file -> file != null && !file.isEmpty())
        .toList();
    if (files.isEmpty()) {
      return List.of();
    }
    if (files.size() > MAX_SCREENSHOTS) {
      throw new IllegalArgumentException("Too many screenshots (max " + MAX_SCREENSHOTS + ")");
    }

    Path feedbackDir = uploadRoot.resolve(sanitizeId(feedbackId));
    try {
      Files.createDirectories(feedbackDir);
    } catch (IOException e) {
      throw new IllegalStateException("Failed to create feedback screenshot directory", e);
    }

    List<String> relativePaths = new ArrayList<>();
    int index = 0;
    for (MultipartFile file : files) {
      if (file.getSize() > MAX_BYTES_PER_IMAGE) {
        throw new IllegalArgumentException("Screenshot exceeds maximum size of 2 MB");
      }
      byte[] bytes;
      try {
        bytes = file.getBytes();
      } catch (IOException e) {
        throw new IllegalStateException("Failed to read screenshot", e);
      }
      if (bytes.length == 0) {
        continue;
      }
      if (bytes.length > MAX_BYTES_PER_IMAGE) {
        throw new IllegalArgumentException("Screenshot exceeds maximum size of 2 MB");
      }
      validateImageContent(file.getContentType(), bytes);
      String extension = extensionFor(file.getContentType(), file.getOriginalFilename(), bytes);
      String filename = index + "." + extension;
      Path target = feedbackDir.resolve(filename);
      try {
        Files.write(target, bytes);
      } catch (IOException e) {
        throw new IllegalStateException("Failed to write screenshot", e);
      }
      relativePaths.add(feedbackId + "/" + filename);
      index++;
    }
    return relativePaths;
  }

  public byte[] readScreenshot(String feedbackId, String filename) {
    Path file = uploadRoot.resolve(sanitizeId(feedbackId)).resolve(sanitizeFilename(filename)).normalize();
    if (!file.startsWith(uploadRoot)) {
      throw new IllegalArgumentException("Invalid screenshot path");
    }
    if (!Files.isRegularFile(file)) {
      throw new IllegalArgumentException("Screenshot not found");
    }
    try {
      return Files.readAllBytes(file);
    } catch (IOException e) {
      throw new IllegalStateException("Failed to read screenshot", e);
    }
  }

  public String contentTypeForFilename(String filename) {
    String lower = filename.toLowerCase(Locale.ROOT);
    if (lower.endsWith(".png")) {
      return "image/png";
    }
    if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
      return "image/jpeg";
    }
    if (lower.endsWith(".webp")) {
      return "image/webp";
    }
    if (lower.endsWith(".gif")) {
      return "image/gif";
    }
    return "application/octet-stream";
  }

  private void validateImageContent(String contentType, byte[] bytes) {
    String normalized = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT).trim();
    int semicolon = normalized.indexOf(';');
    if (semicolon > 0) {
      normalized = normalized.substring(0, semicolon).trim();
    }
    if (!normalized.isEmpty() && !ALLOWED_CONTENT_TYPES.contains(normalized)) {
      throw new IllegalArgumentException("Screenshot must be PNG, JPG, WEBP or GIF");
    }
    // WebP/GIF may not decode via ImageIO on all JDKs; trust mime + size when declared.
    if ("image/webp".equals(normalized) || "image/gif".equals(normalized)) {
      return;
    }
    try (InputStream in = new ByteArrayInputStream(bytes)) {
      BufferedImage image = ImageIO.read(in);
      if (image == null && (normalized.isEmpty() || normalized.startsWith("image/"))) {
        // Allow jpeg/png that ImageIO failed to probe only when content-type was explicit.
        if (normalized.isEmpty()) {
          throw new IllegalArgumentException("Screenshot must be a valid image");
        }
      }
    } catch (IOException e) {
      throw new IllegalArgumentException("Screenshot must be a valid image");
    }
  }

  private String extensionFor(String contentType, String originalFilename, byte[] bytes) {
    String normalized = contentType == null ? "" : contentType.toLowerCase(Locale.ROOT).trim();
    int semicolon = normalized.indexOf(';');
    if (semicolon > 0) {
      normalized = normalized.substring(0, semicolon).trim();
    }
    if (normalized.contains("png")) {
      return "png";
    }
    if (normalized.contains("webp")) {
      return "webp";
    }
    if (normalized.contains("gif")) {
      return "gif";
    }
    if (normalized.contains("jpeg") || normalized.contains("jpg")) {
      return "jpg";
    }
    if (originalFilename != null) {
      String lower = originalFilename.toLowerCase(Locale.ROOT);
      if (lower.endsWith(".png")) {
        return "png";
      }
      if (lower.endsWith(".webp")) {
        return "webp";
      }
      if (lower.endsWith(".gif")) {
        return "gif";
      }
      if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
        return "jpg";
      }
    }
    try (ByteArrayInputStream in = new ByteArrayInputStream(bytes)) {
      BufferedImage image = ImageIO.read(in);
      if (image != null) {
        return "png";
      }
    } catch (IOException ignored) {
      /* fall through */
    }
    return "jpg";
  }

  private String sanitizeId(String id) {
    if (id == null || id.isBlank()) {
      throw new IllegalArgumentException("feedbackId is required");
    }
    String trimmed = id.trim();
    if (!trimmed.matches("^[A-Za-z0-9_-]+$")) {
      throw new IllegalArgumentException("Invalid feedback id");
    }
    return trimmed;
  }

  private String sanitizeFilename(String filename) {
    if (filename == null || filename.isBlank()) {
      throw new IllegalArgumentException("filename is required");
    }
    String trimmed = filename.trim();
    if (!trimmed.matches("^[A-Za-z0-9._-]+$")) {
      throw new IllegalArgumentException("Invalid filename");
    }
    return trimmed;
  }
}
