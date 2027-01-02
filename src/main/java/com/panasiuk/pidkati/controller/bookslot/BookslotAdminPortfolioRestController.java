package com.panasiuk.pidkati.controller.bookslot;

import com.panasiuk.pidkati.dto.bookslot.PortfolioAssetAdminDto;
import com.panasiuk.pidkati.service.bookslot.BookslotAdminPortfolioService;
import com.panasiuk.pidkati.service.bookslot.BookslotPortfolioUploadService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1/bookslot/admin/portfolio")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','SUPERADMIN','SALON_OWNER','SALON_ADMIN','STAFF')")
public class BookslotAdminPortfolioRestController {

    private final BookslotAdminPortfolioService portfolioService;
    private final BookslotPortfolioUploadService uploadService;

    @GetMapping
    public List<PortfolioAssetAdminDto> list(@RequestParam String workspaceId) {
        return portfolioService.list(workspaceId);
    }

    @PostMapping
    public PortfolioAssetAdminDto create(@RequestBody PortfolioAssetAdminDto dto) {
        return portfolioService.create(dto);
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PortfolioAssetAdminDto upload(
            @RequestParam String workspaceId,
            @RequestParam MultipartFile file,
            @RequestParam(required = false) String caption) {
        return uploadService.store(workspaceId, file, caption);
    }

    @PutMapping("/{id}")
    public PortfolioAssetAdminDto replace(@PathVariable String id, @RequestBody PortfolioAssetAdminDto dto) {
        return portfolioService.replace(id, dto);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable String id) {
        portfolioService.delete(id);
    }
}