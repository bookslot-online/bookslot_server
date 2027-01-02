package com.panasiuk.pidkati.controller.bookslot;

import com.panasiuk.pidkati.dto.bookslot.TreatmentAdminDto;
import com.panasiuk.pidkati.dto.bookslot.TreatmentCategoryRewriteDto;
import com.panasiuk.pidkati.service.bookslot.BookslotAdminTreatmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/v1/bookslot/admin/treatments")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','SUPERADMIN','SALON_OWNER','SALON_ADMIN','STAFF')")
public class BookslotAdminTreatmentRestController {

    private final BookslotAdminTreatmentService treatmentService;

    @GetMapping
    public List<TreatmentAdminDto> list(@RequestParam String workspaceId) {
        return treatmentService.list(workspaceId);
    }

    @PostMapping
    public TreatmentAdminDto create(@RequestBody TreatmentAdminDto dto) {
        return treatmentService.create(dto);
    }

    @PostMapping("/categories")
    public List<TreatmentAdminDto> rewriteCategory(@RequestBody TreatmentCategoryRewriteDto dto) {
        return treatmentService.rewriteCategory(dto);
    }

    @PutMapping("/categories/register")
    public List<String> registerCategory(@RequestBody TreatmentCategoryRewriteDto dto) {
        return treatmentService.registerCategory(dto);
    }

    @PutMapping("/{id}")
    public TreatmentAdminDto replace(@PathVariable String id, @RequestBody TreatmentAdminDto dto) {
        return treatmentService.replace(id, dto);
    }

    @PostMapping(value = "/{id}/photos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public TreatmentAdminDto addPhoto(@PathVariable String id, @RequestParam MultipartFile file) {
        return treatmentService.addResultPhoto(id, file);
    }

    @DeleteMapping("/{id}")
    public void delete(@PathVariable String id) {
        treatmentService.delete(id);
    }
}