package com.panasiuk.pidkati.config.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotPatron;
import com.panasiuk.pidkati.model.bookslot.BookslotPortfolioAsset;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.repository.bookslot.BookslotPatronRepository;
import com.panasiuk.pidkati.model.bookslot.WeeklyHourBlock;
import com.panasiuk.pidkati.repository.bookslot.BookslotPortfolioAssetRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class BookslotSeedRunner implements ApplicationRunner {

    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotTreatmentRepository treatmentRepository;
    private final BookslotPortfolioAssetRepository portfolioRepository;
    private final BookslotPatronRepository patronRepository;

    @Override
    public void run(ApplicationArguments args) {
        if (workspaceRepository.existsByHostLabel("oksananails")) {
            return;
        }
        String workspaceId = "ws_oksananails";
        BookslotWorkspace workspace = new BookslotWorkspace()
                .setId(workspaceId)
                .setHostLabel("oksananails")
                .setTitlesByLocale(Map.of(
                        "cs", "Oksana Nails",
                        "uk", "Oksana Nails",
                        "en", "Oksana Nails"))
                .setAboutByLocale(Map.of(
                        "cs", "Profesionální péče o nehty v srdci města.",
                        "uk", "Професійний догляд за нігтями.",
                        "en", "Professional nail care."))
                .setPhoneE164("+420777123456")
                .setInstagramHandle("oksananails")
                .setLogoAssetPath("/assets/demo/oksana-logo.svg")
                .setHeroAssetPath("/assets/demo/oksana-hero.jpg")
                .setAccentColorHex("#c9a27a")
                .setIanaTimeZone("Europe/Prague")
                .setWeeklyHours(List.of(
                        new WeeklyHourBlock().setDayOfWeek(1).setOpensAt("09:00").setClosesAt("18:00"),
                        new WeeklyHourBlock().setDayOfWeek(2).setOpensAt("09:00").setClosesAt("18:00"),
                        new WeeklyHourBlock().setDayOfWeek(3).setOpensAt("09:00").setClosesAt("18:00"),
                        new WeeklyHourBlock().setDayOfWeek(4).setOpensAt("09:00").setClosesAt("18:00"),
                        new WeeklyHourBlock().setDayOfWeek(5).setOpensAt("09:00").setClosesAt("18:00"),
                        new WeeklyHourBlock().setDayOfWeek(6).setClosed(true),
                        new WeeklyHourBlock().setDayOfWeek(7).setClosed(true)))
                .setPublished(true);
        workspaceRepository.save(workspace);

        treatmentRepository.saveAll(List.of(
                new BookslotTreatment()
                        .setId("trt_manicure")
                        .setWorkspaceId(workspaceId)
                        .setTitlesByLocale(Map.of("cs", "Manikúra", "en", "Manicure"))
                        .setDescriptionsByLocale(Map.of("cs", "Klasická manikúra", "en", "Classic manicure"))
                        .setPriceMinorUnits(45000)
                        .setDurationMinutes(45)
                        .setSortIndex(1)
                        .setPublished(true),
                new BookslotTreatment()
                        .setId("trt_gel")
                        .setWorkspaceId(workspaceId)
                        .setTitlesByLocale(Map.of("cs", "Gel lak", "en", "Gel polish"))
                        .setDescriptionsByLocale(Map.of("cs", "Dlouhotrvající gel lak", "en", "Long-lasting gel"))
                        .setPriceMinorUnits(65000)
                        .setDurationMinutes(60)
                        .setSortIndex(2)
                        .setPublished(true)));

        portfolioRepository.saveAll(List.of(
                new BookslotPortfolioAsset()
                        .setId("pf_1")
                        .setWorkspaceId(workspaceId)
                        .setAssetPath("/assets/demo/nail-1.jpg")
                        .setCaptionsByLocale(Map.of("en", "Natural nude"))
                        .setSortIndex(1)
                        .setPublished(true),
                new BookslotPortfolioAsset()
                        .setId("pf_2")
                        .setWorkspaceId(workspaceId)
                        .setAssetPath("/assets/demo/nail-2.jpg")
                        .setCaptionsByLocale(Map.of("en", "French style"))
                        .setSortIndex(2)
                        .setPublished(true)));

        if (!patronRepository.findByWorkspaceIdAndPhoneE164(workspaceId, "+420601123456").isPresent()) {
            patronRepository.saveAll(List.of(
                    new BookslotPatron()
                            .setId("ptr_demo_anna")
                            .setWorkspaceId(workspaceId)
                            .setGivenName("Anna")
                            .setFamilyName("Nová")
                            .setPhoneE164("+420601123456")
                            .setEmail("anna.demo@example.com"),
                    new BookslotPatron()
                            .setId("ptr_demo_eva")
                            .setWorkspaceId(workspaceId)
                            .setGivenName("Eva")
                            .setFamilyName("Svobodová")
                            .setPhoneE164("+420602987654")));
        }

        log.info("Seeded bookslot workspace oksananails ({})", workspaceId);
    }
}