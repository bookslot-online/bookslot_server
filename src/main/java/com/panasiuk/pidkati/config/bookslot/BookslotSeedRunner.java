package com.panasiuk.pidkati.config.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotPatron;
import com.panasiuk.pidkati.model.bookslot.BookslotPortfolioAsset;
import com.panasiuk.pidkati.model.bookslot.BookslotPricingMode;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatment;
import com.panasiuk.pidkati.model.bookslot.BookslotTreatmentPricing;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.HeroSlideLayout;
import com.panasiuk.pidkati.repository.bookslot.BookslotPatronRepository;
import com.panasiuk.pidkati.model.bookslot.WeeklyHourBlock;
import com.panasiuk.pidkati.repository.bookslot.BookslotPortfolioAssetRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotTreatmentRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.bookslot.storage.BookslotObjectStorage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class BookslotSeedRunner implements ApplicationRunner {

    static final String DEMO_WORKSPACE_ID = "ws_oksananails";
    static final String DEMO_HOST_LABEL = "velvetnails";
    static final String DEMO_TITLE = "Velvet Nails";
    static final String DEMO_LOGO = "/assets/demo/velvet-mark.svg";

    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotTreatmentRepository treatmentRepository;
    private final BookslotPortfolioAssetRepository portfolioRepository;
    private final BookslotPatronRepository patronRepository;
    private final BookslotObjectStorage objectStorage;

    private String PHOTO_HERO_STUDIO;
    private String PHOTO_HERO_HANDS;
    private String PHOTO_HERO_SPA;
    private String PHOTO_HERO_ART;
    private String PHOTO_HERO_EVENING;
    private String IMG_MANICURE;
    private String IMG_FRENCH;
    private String IMG_SPA;
    private String IMG_PEDICURE;
    private String IMG_GEL;
    private String IMG_EXTENSIONS;
    private String IMG_NAIL_ART;
    private String IMG_ADDON;
    private String IMG_KIDS;

    @Override
    public void run(ApplicationArguments args) {
        loadDemoMedia();
        BookslotWorkspace workspace = workspaceRepository.findById(DEMO_WORKSPACE_ID)
                .or(() -> workspaceRepository.findByHostLabel(DEMO_HOST_LABEL))
                .or(() -> workspaceRepository.findByHostLabel("oksananails"))
                .orElseGet(this::newDemoWorkspace);
        applyDemoBranding(workspace);
        workspaceRepository.save(workspace);
        attachDemoServicePhotosIfMissing();
        attachDemoHeroSlidesIfMissing();
        attachDemoServiceCatalog();
        attachDemoPortfolio();
        seedDemoPatronsIfMissing();
        log.info("Seeded bookslot workspace {} ({})", DEMO_HOST_LABEL, DEMO_WORKSPACE_ID);
    }

    private BookslotWorkspace newDemoWorkspace() {
        return new BookslotWorkspace()
                .setId(DEMO_WORKSPACE_ID)
                .setPhoneE164("+420555010404")
                .setHeroAssetPath(PHOTO_HERO_STUDIO)
                .setHeroAssetPaths(demoHeroSlides())
                .setHeroSlideLayouts(demoHeroLayouts(demoHeroSlides().size()))
                .setAccentColorHex("#c9a27a")
                .setIanaTimeZone("Europe/Prague")
                .setDefaultCurrency("CZK")
                .setWeeklyHours(List.of(
                        new WeeklyHourBlock().setDayOfWeek(1).setOpensAt("09:00").setClosesAt("18:00"),
                        new WeeklyHourBlock().setDayOfWeek(2).setOpensAt("09:00").setClosesAt("18:00"),
                        new WeeklyHourBlock().setDayOfWeek(3).setOpensAt("09:00").setClosesAt("18:00"),
                        new WeeklyHourBlock().setDayOfWeek(4).setOpensAt("09:00").setClosesAt("18:00"),
                        new WeeklyHourBlock().setDayOfWeek(5).setOpensAt("09:00").setClosesAt("18:00"),
                        new WeeklyHourBlock().setDayOfWeek(6).setClosed(true),
                        new WeeklyHourBlock().setDayOfWeek(7).setClosed(true)))
                .setPublished(true)
                .setContentResponsibilityAcceptedAt(Instant.parse("2026-12-09T00:00:00Z"));
    }

    private void applyDemoBranding(BookslotWorkspace workspace) {
        workspace
                .setHostLabel(DEMO_HOST_LABEL)
                .setTitlesByLocale(Map.of(
                        "cs", DEMO_TITLE,
                        "uk", DEMO_TITLE,
                        "en", DEMO_TITLE))
                .setAboutByLocale(demoAboutByLocale())
                .setCity("Praha")
                .setAddressLine("Fiktivní 1")
                .setPhoneE164("+420555010404")
                .setInstagramHandle(DEMO_HOST_LABEL)
                .setFacebookHandle(DEMO_HOST_LABEL)
                .setTiktokHandle(DEMO_HOST_LABEL)
                .setYoutubeHandle(DEMO_HOST_LABEL)
                .setPinterestHandle(DEMO_HOST_LABEL)
                .setTelegramHandle(DEMO_HOST_LABEL)
                .setThreadsHandle(DEMO_HOST_LABEL)
                .setXHandle(DEMO_HOST_LABEL)
                .setLogoAssetPath(DEMO_LOGO);
        if (workspace.getContentResponsibilityAcceptedAt() == null) {
            workspace.setContentResponsibilityAcceptedAt(Instant.parse("2026-12-09T00:00:00Z"));
        }
    }

    private void seedDemoPatronsIfMissing() {
        if (patronRepository.findByWorkspaceIdAndPhoneE164(DEMO_WORKSPACE_ID, "+420601123456").isPresent()) {
            return;
        }
        patronRepository.saveAll(List.of(
                new BookslotPatron()
                        .setId("ptr_demo_anna")
                        .setWorkspaceId(DEMO_WORKSPACE_ID)
                        .setGivenName("Anna")
                        .setFamilyName("Nová")
                        .setPhoneE164("+420601123456")
                        .setEmail("anna.demo@example.com"),
                new BookslotPatron()
                        .setId("ptr_demo_eva")
                        .setWorkspaceId(DEMO_WORKSPACE_ID)
                        .setGivenName("Eva")
                        .setFamilyName("Svobodová")
                        .setPhoneE164("+420602987654")));
    }

    private void loadDemoMedia() {
        PHOTO_HERO_STUDIO = webp("pf_herostudio.webp");
        PHOTO_HERO_HANDS = webp("pf_herohands.webp");
        PHOTO_HERO_SPA = webp("pf_herospa.webp");
        PHOTO_HERO_ART = webp("pf_heroart.webp");
        PHOTO_HERO_EVENING = webp("pf_heroevening.webp");
        IMG_MANICURE = svg("pf_svcmanicure.svg");
        IMG_FRENCH = svg("pf_svcfrench.svg");
        IMG_SPA = svg("pf_svcspa.svg");
        IMG_PEDICURE = svg("pf_svcpedicure.svg");
        IMG_GEL = svg("pf_svcgel.svg");
        IMG_EXTENSIONS = svg("pf_svcextensions.svg");
        IMG_NAIL_ART = svg("pf_svcnailart.svg");
        IMG_ADDON = svg("pf_svcaddon.svg");
        IMG_KIDS = svg("pf_svckids.svg");
    }

    private String webp(String filename) {
        return BookslotDemoMedia.storeClasspath(objectStorage, DEMO_WORKSPACE_ID, filename, "image/webp");
    }

    private String svg(String filename) {
        return BookslotDemoMedia.storeClasspath(objectStorage, DEMO_WORKSPACE_ID, filename, "image/svg+xml");
    }

    private void attachDemoServiceCatalog() {
        String workspaceId = DEMO_WORKSPACE_ID;
        List<DemoService> services = demoServices();
        Set<String> keep = services.stream().map(DemoService::id).collect(Collectors.toSet());
        for (BookslotTreatment existing : treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc(workspaceId)) {
            if (!keep.contains(existing.getId())) {
                treatmentRepository.deleteById(existing.getId());
            }
        }
        int sort = 0;
        for (DemoService service : services) {
            upsertDemoTreatment(
                    service.id(),
                    workspaceId,
                    service.title(),
                    service.description(),
                    service.priceMinorUnits(),
                    service.durationMinutes(),
                    service.cover(),
                    service.photos(),
                    service.category(),
                    ++sort);
        }
    }

    private static List<String> photos(String... files) {
        LinkedHashSet<String> paths = new LinkedHashSet<>();
        for (String file : files) {
            if (file != null && !file.isBlank()) {
                paths.add(file);
            }
        }
        return new ArrayList<>(paths);
    }

    private List<DemoService> demoServices() {
        return List.of(
                new DemoService("trt_manicure", "Hands", "Manicure", "Classic cuticle care, shape, and polish", 45000, 45,
                        IMG_MANICURE, photos(IMG_MANICURE, IMG_FRENCH, IMG_SPA)),
                new DemoService("trt_hands_french", "Hands", "French manicure", "Clean smile line, sheer nude, and a sharp free edge", 69000, 70,
                        IMG_FRENCH, photos(IMG_FRENCH, IMG_MANICURE, IMG_NAIL_ART)),

                new DemoService("trt_pedicure", "Feet", "Pedicure", "Full foot care, shape, and polish", 55000, 50,
                        IMG_PEDICURE, photos(IMG_PEDICURE, IMG_SPA, IMG_MANICURE)),

                new DemoService("trt_ext_gel", "Extensions", "Gel extensions", "New set with gel tips or forms", 129000, 120,
                        IMG_EXTENSIONS, photos(IMG_EXTENSIONS, IMG_GEL, IMG_NAIL_ART)),

                new DemoService("trt_art", "Nail art", "Nail art", "Hand-painted details on gel", 25000, 30,
                        IMG_NAIL_ART, photos(IMG_NAIL_ART, IMG_ADDON, IMG_FRENCH)),

                new DemoService("trt_addon_stone", "Add-ons", "Rhinestones", "Crystals on up to four nails", 18000, 15,
                        IMG_ADDON, photos(IMG_ADDON, IMG_NAIL_ART, IMG_KIDS)),

                new DemoService("trt_pkg_hands_feet", "Packages", "Hands + feet", "Classic manicure and pedicure in one visit", 95000, 100,
                        IMG_SPA, photos(IMG_SPA, IMG_MANICURE, IMG_PEDICURE)),

                new DemoService("trt_kids_mini", "Kids", "Mini manicure", "Gentle shape and peel-off polish, ages 6–12", 29000, 25,
                        IMG_KIDS, photos(IMG_KIDS, IMG_MANICURE, IMG_ADDON)));
    }

    private record DemoService(
            String id,
            String category,
            String title,
            String description,
            long priceMinorUnits,
            int durationMinutes,
            String cover,
            List<String> photos) {
    }

    private void upsertDemoTreatment(
            String id,
            String workspaceId,
            String title,
            String description,
            long price,
            int minutes,
            String cover,
            List<String> photos,
            String category,
            int sortIndex) {
        BookslotTreatment treatment = treatmentRepository.findById(id).orElseGet(BookslotTreatment::new);
        treatment
                .setId(id)
                .setWorkspaceId(workspaceId)
                .setTitlesByLocale(sameText(title))
                .setDescriptionsByLocale(sameText(description))
                .setPriceMinorUnits(price)
                .setDurationMinutes(minutes)
                .setCoverAssetPath(cover)
                .setResultAssetPaths(new ArrayList<>(photos))
                .setCategoriesByLocale(sameText(category))
                .setSortIndex(sortIndex)
                .setPublished(true);
        BookslotTreatmentPricing.applyMirrors(treatment, new BookslotTreatmentPricing()
                .setMode(BookslotPricingMode.FIXED)
                .setAmountMinorUnits(price)
                .setDurationMinutes(minutes));
        treatmentRepository.save(treatment);
    }

    private static Map<String, String> sameText(String value) {
        return Map.of("en", value, "uk", value, "cs", value);
    }

    private void attachDemoServicePhotosIfMissing() {
        for (BookslotTreatment treatment : treatmentRepository.findByWorkspaceIdOrderBySortIndexAsc(DEMO_WORKSPACE_ID)) {
            if (treatment.getResultAssetPaths() != null && !treatment.getResultAssetPaths().isEmpty()) {
                continue;
            }
            treatment.setCoverAssetPath(IMG_MANICURE);
            treatment.setResultAssetPaths(photos(IMG_MANICURE, IMG_GEL, IMG_NAIL_ART));
            treatmentRepository.save(treatment);
        }
    }

    private List<String> demoHeroSlides() {
        return photos(
                PHOTO_HERO_STUDIO,
                PHOTO_HERO_HANDS,
                PHOTO_HERO_SPA,
                PHOTO_HERO_ART,
                PHOTO_HERO_EVENING);
    }

    private static List<HeroSlideLayout> demoHeroLayouts(int count) {
        List<HeroSlideLayout> layouts = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            layouts.add(new HeroSlideLayout().setFit("cover").setFocusX(50d).setFocusY(42d).setScale(1d));
        }
        return layouts;
    }

    private void attachDemoHeroSlidesIfMissing() {
        workspaceRepository.findById(DEMO_WORKSPACE_ID).ifPresent(workspace -> {
            List<String> slides = demoHeroSlides();
            workspace.setHeroAssetPath(PHOTO_HERO_STUDIO);
            workspace.setHeroAssetPaths(new ArrayList<>(slides));
            workspace.setHeroSlideLayouts(demoHeroLayouts(slides.size()));
            workspaceRepository.save(workspace);
        });
    }

    private void attachDemoPortfolio() {
        String workspaceId = DEMO_WORKSPACE_ID;
        record Item(String id, String file, String captionEn, String captionUk) {}
        List<Item> items = List.of(
                new Item("pf_oksana_01", IMG_FRENCH, "Classic French", "Класичний френч"),
                new Item("pf_oksana_02", IMG_GEL, "Gel that lasts", "Гель, який тримається"),
                new Item("pf_oksana_04", IMG_NAIL_ART, "Hand-painted florals", "Ручний розпис"),
                new Item("pf_oksana_07", IMG_EXTENSIONS, "Gel extensions", "Гелеві нарощування"),
                new Item("pf_oksana_08", IMG_PEDICURE, "Pedicure", "Педикюр"),
                new Item("pf_oksana_09", IMG_ADDON, "Crystals", "Стрази"),
                new Item("pf_oksana_14", PHOTO_HERO_STUDIO, "The studio", "Студія"),
                new Item("pf_oksana_15", IMG_SPA, "Spa manicure", "СПА-манікюр"),
                new Item("pf_1", IMG_MANICURE, "Natural gloss", "Натуральний блиск"),
                new Item("pf_kids", IMG_KIDS, "Kids set", "Дитячий сет"));
        Set<String> keep = items.stream().map(Item::id).collect(Collectors.toSet());
        for (BookslotPortfolioAsset existing : portfolioRepository.findByWorkspaceIdOrderBySortIndexAsc(workspaceId)) {
            if (!keep.contains(existing.getId())) {
                portfolioRepository.deleteById(existing.getId());
            }
        }
        int sort = 0;
        for (Item item : items) {
            BookslotPortfolioAsset asset = portfolioRepository.findById(item.id()).orElseGet(BookslotPortfolioAsset::new);
            asset.setId(item.id())
                    .setWorkspaceId(workspaceId)
                    .setAssetPath(item.file())
                    .setCaptionsByLocale(Map.of("en", item.captionEn(), "uk", item.captionUk(), "cs", item.captionEn()))
                    .setSortIndex(++sort)
                    .setPublished(true);
            portfolioRepository.save(asset);
        }
    }

    private static Map<String, String> demoAboutByLocale() {
        return Map.of(
                "en", """
                        <p>Velvet Nails is a quiet studio in Prague for people who care how their hands look on an ordinary Tuesday — not only on the day they book.</p>
                        <p>We work <strong>one guest at a time</strong>. No overlapping dryers, no rushed cuticles, and enough space to get the shape right. Come for a classic manicure or a gel that should still look clean at day ten.</p>
                        <p>Pick a time online, we confirm the slot, and you walk in to an hour that is actually yours.</p>
                        <h3>In the studio</h3>
                        <ul>
                        <li>Manicure and gel polish, finished by hand</li>
                        <li>Shapes that survive a keyboard, the gym, and real life</li>
                        <li>Freshly sterilised tools at every visit</li>
                        <li>Booking in about a minute — no phone tag</li>
                        </ul>
                        """,
                "uk", """
                        <p>Velvet Nails — тиха студія в Празі для тих, кому важливо, як виглядають руки у звичайний вівторок, а не лише в день запису.</p>
                        <p>Працюємо з <strong>однією гостею за раз</strong>. Без сусіднього апарата, без поспіху на кутикулах і з часом, щоб форма сіла як треба. Класичний манікюр або гель, який має виглядати чисто й на десятий день.</p>
                        <p>Обираєте час онлайн — ми підтверджуємо слот, і година в студії належить лише вам.</p>
                        <h3>У студії</h3>
                        <ul>
                        <li>Манікюр і гель-лак, які робляться руками, не конвеєром</li>
                        <li>Форми під реальне життя — клавіатура, зал, діти</li>
                        <li>Стерильні інструменти на кожен візит</li>
                        <li>Запис за хвилину, без дзвінків «а є віконце?»</li>
                        </ul>
                        """,
                "cs", """
                        <p>Velvet Nails je klidné studio v Praze pro lidi, kterým záleží, jak vypadají ruce v obyčejné úterý — nejen v den návštěvy.</p>
                        <p>Věnujeme se <strong>jednomu hostu najednou</strong>. Žádné souběžné vysoušeče, žádný spěch na kůžičkách a dost času na správný tvar. Klasická manikúra nebo gel, který má vypadat čistě i desátý den.</p>
                        <p>Termín si vyberete online, my ho potvrdíme a hodina ve studiu je opravdu vaše.</p>
                        <h3>Ve studiu</h3>
                        <ul>
                        <li>Manikúra a gel lak, dokončené ručně</li>
                        <li>Tvary, které vydrží klávesnici, posilovnu i běžný den</li>
                        <li>Sterilní nástroje u každé návštěvy</li>
                        <li>Rezervace zhruba za minutu, bez telefonování</li>
                        </ul>
                        """);
    }
}