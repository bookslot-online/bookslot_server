package com.panasiuk.pidkati.service.bookslot.i18n;

import com.panasiuk.pidkati.dto.bookslot.OwnerCopyLocaleTranslateFieldDto;
import com.panasiuk.pidkati.dto.bookslot.OwnerCopyLocaleTranslateRequest;
import com.panasiuk.pidkati.dto.bookslot.TreatmentAdminDto;
import com.panasiuk.pidkati.dto.bookslot.WorkspaceAdminDto;
import com.panasiuk.pidkati.exception.TranslationPolicyRequiredException;
import com.panasiuk.pidkati.model.bookslot.BookingQuestion;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OwnerCopyTranslationServiceTest {

    @Mock
    private OwnerCopyTranslator translator;

    @Test
    void applyWorkspace_translatesEnglishWhenSourceWasMislabeled() {
        String uk = "Бачу тебе і світ по особливому";
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setContentSourceLocale("en")
                .setTitlesByLocale(new LinkedHashMap<>(Map.of("en", "Savitska")))
                .setTaglineByLocale(new LinkedHashMap<>(Map.of(
                        "uk", uk,
                        "en", uk,
                        "cs", "Vidím tebe i svět zvláštním způsobem")));
        when(translator.translate(anyString(), any(), anyList()))
                .thenReturn(Map.of("tagline", Map.of(
                        "en", "I see you and the world in a special way",
                        "de", "Ich sehe dich und die Welt auf eine besondere Weise")));

        new OwnerCopyTranslationService(translator).applyWorkspace(workspace, new WorkspaceAdminDto()
                .setSourceLocale("en")
                .setForceTranslate(true)
                .setRetranslatePolicy(RetranslatePolicy.KEEP_MANUAL.name())
                .setTaglineByLocale(new LinkedHashMap<>(workspace.getTaglineByLocale())));

        assertEquals("I see you and the world in a special way", workspace.getTaglineByLocale().get("en"));
        assertEquals(uk, workspace.getTaglineByLocale().get("uk"));
        assertEquals("uk", workspace.getContentSourceLocale());
        verify(translator).translate(eq("uk"), any(), anyList());
    }

    @Test
    void translateLocale_returnsSingleTargetLanguage() {
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setTitlesByLocale(new LinkedHashMap<>(Map.of("uk", "Savitska Studio")));
        when(translator.translate(eq("uk"), eq("Savitska Studio"), anyList(), eq(List.of("en"))))
                .thenReturn(Map.of("title", Map.of("en", "Family photoshoot")));

        OwnerCopyLocaleTranslateRequest request = new OwnerCopyLocaleTranslateRequest()
                .setSourceLocale("uk")
                .setTargetLocale("en")
                .setFields(List.of(new OwnerCopyLocaleTranslateFieldDto()
                        .setId("title")
                        .setRole("treatment title")
                        .setSourceText("Сімейна фотосесія")));

        var response = new OwnerCopyTranslationService(translator).translateLocale(workspace, request);

        assertEquals("Family photoshoot", response.getValuesByField().get("title"));
    }

    @Test
    void translateLocale_requiresPolicyWhenTargetLocaleIsManual() {
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setTitlesByLocale(new LinkedHashMap<>(Map.of("uk", "Savitska")));

        OwnerCopyLocaleTranslateRequest request = new OwnerCopyLocaleTranslateRequest()
                .setSourceLocale("uk")
                .setTargetLocale("en")
                .setManualLocalesByField(Map.of("title", List.of("en")))
                .setFields(List.of(new OwnerCopyLocaleTranslateFieldDto()
                        .setId("title")
                        .setRole("treatment title")
                        .setSourceText("Сімейна фотосесія")));

        assertThrows(
                TranslationPolicyRequiredException.class,
                () -> new OwnerCopyTranslationService(translator).translateLocale(workspace, request));
    }

    @Test
    void persistWorkspaceSource_queuesTranslationWhenEnglishSlotHoldsUkrainian() {
        String uk = "Бачу тебе і світ по особливому";
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setContentSourceLocale("en")
                .setTaglineByLocale(new LinkedHashMap<>(Map.of("uk", uk, "en", uk)));

        OwnerCopyTranslationService.CopyPersistResult result =
                new OwnerCopyTranslationService(translator).persistWorkspaceSource(workspace, new WorkspaceAdminDto()
                        .setSourceLocale("en")
                        .setTaglineByLocale(new LinkedHashMap<>(Map.of("uk", uk, "en", uk))));

        assertTrue(result.needsTranslation());
        assertEquals(uk, workspace.getTaglineByLocale().get("uk"));
        assertEquals("uk", workspace.getContentSourceLocale());
    }

    @Test
    void persistTreatmentSource_copiesSourceLocalePromptOntoQuestion() {
        BookslotTreatment treatment = new BookslotTreatment().setId("trt_1");
        BookslotWorkspace workspace = new BookslotWorkspace().setId("ws");

        new OwnerCopyTranslationService(translator).persistTreatmentSource(
                treatment,
                new TreatmentAdminDto()
                        .setSourceLocale("uk")
                        .setBookingQuestions(List.of(new BookingQuestion()
                                .setId("q_loc")
                                .setRequired(true)
                                .setPromptByLocale(new LinkedHashMap<>(Map.of("uk", "Де зйомка?"))))),
                workspace);

        assertEquals(1, treatment.getBookingQuestions().size());
        assertEquals("Де зйомка?", treatment.getBookingQuestions().get(0).getPromptByLocale().get("uk"));
        assertEquals("q_loc", treatment.getBookingQuestions().get(0).getId());
    }

    @Test
    void persistTreatmentSource_copiesOptionPromptAndLabels() {
        BookslotTreatment treatment = new BookslotTreatment().setId("trt_1");
        BookslotWorkspace workspace = new BookslotWorkspace().setId("ws");

        new OwnerCopyTranslationService(translator).persistTreatmentSource(
                treatment,
                new TreatmentAdminDto()
                        .setSourceLocale("cs")
                        .setPricing(new com.panasiuk.pidkati.model.bookslot.BookslotTreatmentPricing()
                                .setMode(com.panasiuk.pidkati.model.bookslot.BookslotPricingMode.OPTIONS)
                                .setPromptByLocale(new LinkedHashMap<>(Map.of("cs", "Jaká je délka?")))
                                .setOptions(List.of(
                                        new com.panasiuk.pidkati.model.bookslot.TreatmentPriceOption()
                                                .setId("len3")
                                                .setLabelByLocale(new LinkedHashMap<>(Map.of("cs", "3 délka")))
                                                .setPriceMinorUnits(330000)
                                                .setDurationMinutes(120),
                                        new com.panasiuk.pidkati.model.bookslot.TreatmentPriceOption()
                                                .setId("len2")
                                                .setLabelByLocale(new LinkedHashMap<>(Map.of("cs", "2 délka")))
                                                .setPriceMinorUnits(280000)
                                                .setDurationMinutes(90)))),
                workspace);

        assertEquals("Jaká je délka?", treatment.getPricing().getPromptByLocale().get("cs"));
        assertEquals("3 délka", treatment.getPricing().getOptions().get(0).getLabelByLocale().get("cs"));
    }

    @Test
    void persistWorkspaceSource_sanitizesAboutHtml() {
        BookslotWorkspace workspace = new BookslotWorkspace().setId("ws");
        new OwnerCopyTranslationService(translator).persistWorkspaceSource(
                workspace,
                new WorkspaceAdminDto()
                        .setAboutByLocale(new LinkedHashMap<>(Map.of(
                                "uk",
                                "<p>Hi</p><script>alert(1)</script><a href=\"javascript:alert(1)\">x</a>"
                                        + "<a href=\"https://ok.example\">ok</a>"))));

        String about = workspace.getAboutByLocale().get("uk");
        assertTrue(about.contains("Hi"));
        assertFalse(about.toLowerCase().contains("script"));
        assertFalse(about.toLowerCase().contains("javascript"));
        assertTrue(about.contains("https://ok.example"));
    }

    @Test
    void persistWorkspaceSource_keepsEditedEnglishTitle() {
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setTitlesByLocale(new LinkedHashMap<>(Map.of(
                        "uk", "Перукар | Прага",
                        "en", "Перукар | Прага")));
        new OwnerCopyTranslationService(translator).persistWorkspaceSource(workspace, new WorkspaceAdminDto()
                .setSourceLocale("uk")
                .setManualLocalesByField(Map.of("salonTitle", List.of("en")))
                .setTitlesByLocale(new LinkedHashMap<>(Map.of(
                        "uk", "Перукар | Прага",
                        "en", "Hairdresser | Prague"))));
        assertEquals("Перукар | Прага", workspace.getTitlesByLocale().get("uk"));
        assertEquals("Hairdresser | Prague", workspace.getTitlesByLocale().get("en"));
        assertEquals(List.of("en"), workspace.getManualLocalesByField().get("salonTitle"));
    }

    @Test
    void persistWorkspaceSource_mergesSalonTitleForSourceLocaleOnly() {
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setTitlesByLocale(new LinkedHashMap<>(Map.of("cs", "Kadeřnictví Praha", "uk", "Kadeřnictví Praha")));
        new OwnerCopyTranslationService(translator).persistWorkspaceSource(workspace, new WorkspaceAdminDto()
                .setSourceLocale("uk")
                .setTitlesByLocale(new LinkedHashMap<>(Map.of("uk", "Перукарня Прага"))));
        assertEquals("Перукарня Прага", workspace.getTitlesByLocale().get("uk"));
        assertEquals("Kadeřnictví Praha", workspace.getTitlesByLocale().get("cs"));
    }

    @Test
    void persistWorkspaceSource_mergesCityByLocale() {
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setCity("Praha")
                .setCityByLocale(new LinkedHashMap<>(Map.of("cs", "Hlavní město Praha")));
        new OwnerCopyTranslationService(translator).persistWorkspaceSource(workspace, new WorkspaceAdminDto()
                .setSourceLocale("uk")
                .setCityByLocale(new LinkedHashMap<>(Map.of("uk", "Прага, столиця"))));
        assertEquals("Прага, столиця", workspace.getCityByLocale().get("uk"));
        assertEquals("Hlavní město Praha", workspace.getCityByLocale().get("cs"));
    }

    @Test
    void applyWorkspace_translatesSalonTitleAndCity() {
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setTitlesByLocale(new LinkedHashMap<>(Map.of("cs", "Kadeřnictví Praha")))
                .setCityByLocale(new LinkedHashMap<>(Map.of("cs", "Hlavní město Praha")));
        when(translator.translate(eq("cs"), any(), anyList()))
                .thenReturn(Map.of(
                        "salonTitle", Map.of("uk", "Перукарня Прага"),
                        "city", Map.of("uk", "Прага")));
        new OwnerCopyTranslationService(translator).applyWorkspace(workspace, new WorkspaceAdminDto()
                .setSourceLocale("cs")
                .setForceTranslate(true)
                .setRetranslatePolicy(RetranslatePolicy.KEEP_MANUAL.name())
                .setTitlesByLocale(new LinkedHashMap<>(workspace.getTitlesByLocale()))
                .setCityByLocale(new LinkedHashMap<>(workspace.getCityByLocale())));
        assertEquals("Перукарня Прага", workspace.getTitlesByLocale().get("uk"));
        assertEquals("Прага", workspace.getCityByLocale().get("uk"));
        assertEquals("Kadeřnictví Praha", workspace.getTitlesByLocale().get("cs"));
    }

    @Test
    void persistTreatmentSource_sanitizesDescriptionHtml() {
        BookslotTreatment treatment = new BookslotTreatment().setId("trt_1");
        BookslotWorkspace workspace = new BookslotWorkspace().setId("ws");
        new OwnerCopyTranslationService(translator).persistTreatmentSource(
                treatment,
                new TreatmentAdminDto()
                        .setDescriptionsByLocale(new LinkedHashMap<>(Map.of(
                                "uk", "<p>Cut</p><script>alert(1)</script>"))),
                workspace);

        String description = treatment.getDescriptionsByLocale().get("uk");
        assertTrue(description.contains("Cut"));
        assertFalse(description.toLowerCase().contains("script"));
    }
}
