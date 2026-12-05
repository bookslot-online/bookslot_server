package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BookslotTreatmentCategoryCatalogTest {

    @Test
    void ensureKeepsOrderAndCaseInsensitiveUnique() {
        BookslotWorkspace workspace = new BookslotWorkspace().setId("ws");
        BookslotTreatmentCategoryCatalog.ensure(workspace, "uk", "Фото");
        BookslotTreatmentCategoryCatalog.ensure(workspace, "uk", "фото");
        BookslotTreatmentCategoryCatalog.ensure(workspace, "uk", "Візит");
        assertEquals(List.of("Фото", "Візит"), BookslotTreatmentCategoryCatalog.namesForLocale(workspace, "uk"));
    }

    @Test
    void categoryMatchesUsesSourceLocaleOnly() {
        BookslotTreatment treatment = new BookslotTreatment()
                .setCategoriesByLocale(new LinkedHashMap<>(Map.of("uk", "Фото", "en", "Photo")));
        assertTrue(BookslotAdminTreatmentService.categoryMatches(treatment, "Фото", "uk"));
        assertFalse(BookslotAdminTreatmentService.categoryMatches(treatment, "Photo", "uk"));
        assertTrue(BookslotAdminTreatmentService.categoryMatches(treatment, "Photo", "en"));
    }
}