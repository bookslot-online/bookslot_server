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

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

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

    @Override
    public void run(ApplicationArguments args) {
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

    private static final String PHOTO_HERO_STUDIO = "/assets/demo/hero-studio.svg";
    private static final String D = "/assets/demo/";

    private void attachDemoServiceCatalog() {
        String workspaceId = DEMO_WORKSPACE_ID;
        treatmentRepository.deleteById("trt_hands_paraffin");
        treatmentRepository.deleteById("trt_hands_russian");
        treatmentRepository.deleteById("trt_addon_paraffin");
        treatmentRepository.deleteById("trt_gel");
        treatmentRepository.deleteById("trt_hands_mens");
        treatmentRepository.deleteById("trt_feet_spa");
        treatmentRepository.deleteById("trt_feet_callus");
        treatmentRepository.deleteById("trt_feet_mens");
        treatmentRepository.deleteById("trt_addon_repair");
        treatmentRepository.deleteById("trt_addon_massage");
        treatmentRepository.deleteById("trt_addon_removal_combo");
        treatmentRepository.deleteById("trt_removal");
        treatmentRepository.deleteById("trt_rem_acrylic");
        treatmentRepository.deleteById("trt_rem_rescue");
        treatmentRepository.deleteById("trt_rem_soak");
        treatmentRepository.deleteById("trt_rem_infection");
        treatmentRepository.deleteById("trt_ext_refill_long");
        int sort = 0;
        for (DemoService service : demoServices()) {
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

    private static String photo(String file) {
        String stem = file.replace(".jpg", "").replace(".svg", "");
        String mapped = switch (stem) {
            case "velvet-mark", "velvet-logo", "velvet-wordmark" -> "velvet-mark.svg";
            case "hero-studio", "hero-working", "hero-waiting", "hero-tools", "hero-detail-work",
                 "hero-french", "hero-chrome", "hero-pedicure" -> "hero-studio.svg";
            case "svc-pedicure", "svc-pedicure-2", "svc-gel-pedicure", "svc-express-pedicure",
                 "svc-french-pedicure", "svc-kids-pedicure" -> "svc-pedicure.svg";
            case "svc-gel", "svc-gel-2", "svc-gel-extensions", "svc-gel-extensions-2",
                 "svc-acrylic-extensions", "svc-acrylic-extensions-2", "svc-soft-overlay",
                 "svc-fill-in", "svc-shorten-reshape", "svc-single-extension-repair",
                 "svc-builder-gel", "svc-builder-gel-2" -> "svc-gel.svg";
            case "svc-nail-art", "svc-nail-art-2", "svc-french-chrome", "svc-french-chrome-2",
                 "svc-full-chrome", "svc-full-chrome-2", "svc-cateye", "svc-cateye-2",
                 "svc-stamping", "svc-3d-charms", "svc-airbrush-ombre", "svc-minimalist-lines",
                 "svc-seasonal-autumn", "svc-seasonal-autumn-2", "svc-rhinestones",
                 "svc-rhinestones-2", "svc-chrome-powder", "svc-matte-top", "svc-bridal",
                 "svc-bridal-2", "svc-date-night", "svc-date-night-2", "svc-gel-art-pkg",
                 "svc-newset-art" -> "svc-nail-art.svg";
            default -> "svc-manicure.svg";
        };
        return D + mapped;
    }

    private static List<String> photos(String... files) {
        List<String> paths = new ArrayList<>();
        for (String file : files) {
            paths.add(photo(file));
        }
        return paths;
    }

    private static List<DemoService> demoServices() {
        return List.of(
                new DemoService("trt_manicure", "Hands", "Manicure", "Classic cuticle care, shape, and polish", 45000, 45, photo("svc-manicure.jpg"), photos("svc-manicure.jpg", "svc-manicure-2.jpg")),
                new DemoService("trt_hands_spa", "Hands", "Spa manicure", "Soak, scrub, mask, and a slower finish", 79000, 75, photo("svc-spa-manicure.jpg"), photos("svc-spa-manicure.jpg", "svc-spa-manicure-2.jpg")),
                new DemoService("trt_hands_express", "Hands", "Express manicure", "Shape, buff, and a quick colour — under lunch", 35000, 30, photo("svc-express-manicure.jpg"), photos("svc-express-manicure.jpg")),
                new DemoService("trt_hands_french", "Hands", "French manicure", "Clean smile line, sheer nude, and a sharp free edge", 69000, 70, photo("svc-french-manicure.jpg"), photos("svc-french-manicure.jpg", "svc-french-manicure-2.jpg")),
                new DemoService("trt_hands_shape", "Hands", "Shape & buff", "File, buff, and oil only — no polish", 25000, 20, photo("svc-shape-buff.jpg"), photos("svc-shape-buff.jpg")),
                new DemoService("trt_hands_builder", "Hands", "Builder gel overlay", "Strength on natural nails without length", 89000, 75, photo("svc-builder-gel.jpg"), photos("svc-builder-gel.jpg", "svc-builder-gel-2.jpg")),

                new DemoService("trt_pedicure", "Feet", "Pedicure", "Full foot care, shape, and polish", 55000, 50, photo("svc-pedicure.jpg"), photos("svc-pedicure.jpg", "svc-pedicure-2.jpg")),
                new DemoService("trt_feet_gel", "Feet", "Gel pedicure", "Gel colour on toes with a longer wear", 75000, 70, photo("svc-gel-pedicure.jpg"), photos("svc-gel-pedicure.jpg")),
                new DemoService("trt_feet_express", "Feet", "Express pedicure", "Shape, cuticle, and colour without the spa extras", 45000, 40, photo("svc-express-pedicure.jpg"), photos("svc-express-pedicure.jpg")),
                new DemoService("trt_feet_french", "Feet", "French pedicure", "Clean smile line on toes", 79000, 75, photo("svc-french-pedicure.jpg"), photos("svc-french-pedicure.jpg")),

                new DemoService("trt_ext_gel", "Extensions", "Gel extensions", "New set with gel tips or forms", 129000, 120, photo("svc-gel-extensions.jpg"), photos("svc-gel-extensions.jpg", "svc-gel-extensions-2.jpg")),
                new DemoService("trt_ext_acrylic", "Extensions", "Acrylic extensions", "New acrylic set for extra length", 139000, 130, photo("svc-acrylic-extensions.jpg"), photos("svc-acrylic-extensions.jpg", "svc-acrylic-extensions-2.jpg")),
                new DemoService("trt_ext_overlay", "Extensions", "Soft gel overlay", "Overlay on natural length", 99000, 90, photo("svc-soft-overlay.jpg"), photos("svc-soft-overlay.jpg")),
                new DemoService("trt_ext_fill", "Extensions", "Fill-in", "Infill for a grown-out set", 89000, 80, photo("svc-fill-in.jpg"), photos("svc-fill-in.jpg")),
                new DemoService("trt_ext_shorten", "Extensions", "Shorten & reshape", "Take length down and rebalance the apex", 45000, 40, photo("svc-shorten-reshape.jpg"), photos("svc-shorten-reshape.jpg")),
                new DemoService("trt_ext_repair_one", "Extensions", "Single extension repair", "Replace or rebuild one broken nail", 25000, 20, photo("svc-single-extension-repair.jpg"), photos("svc-single-extension-repair.jpg")),

                new DemoService("trt_art", "Nail art", "Nail art", "Hand-painted details on gel", 25000, 30, photo("svc-nail-art.jpg"), photos("svc-nail-art.jpg", "svc-nail-art-2.jpg")),
                new DemoService("trt_art_french_chrome", "Nail art", "French with chrome", "Smile line plus a thin chrome flash", 35000, 35, photo("svc-french-chrome.jpg"), photos("svc-french-chrome.jpg", "svc-french-chrome-2.jpg")),
                new DemoService("trt_art_chrome", "Nail art", "Full chrome set", "Mirror finish on all ten", 45000, 40, photo("svc-full-chrome.jpg"), photos("svc-full-chrome.jpg", "svc-full-chrome-2.jpg")),
                new DemoService("trt_art_cateye", "Nail art", "Cat-eye gel", "Magnetic cat-eye on the full set", 39000, 35, photo("svc-cateye.jpg"), photos("svc-cateye.jpg", "svc-cateye-2.jpg")),
                new DemoService("trt_art_stamping", "Nail art", "Stamping set", "Repeat pattern across all nails", 29000, 25, photo("svc-stamping.jpg"), photos("svc-stamping.jpg")),
                new DemoService("trt_art_3d", "Nail art", "3D charms", "Charms and sculpted details — two accent nails", 35000, 30, photo("svc-3d-charms.jpg"), photos("svc-3d-charms.jpg")),
                new DemoService("trt_art_airbrush", "Nail art", "Airbrush ombré", "Soft fade from cuticle to free edge", 42000, 40, photo("svc-airbrush-ombre.jpg"), photos("svc-airbrush-ombre.jpg")),
                new DemoService("trt_art_minimal", "Nail art", "Minimalist lines", "Thin hand-painted lines on two nails", 19000, 20, photo("svc-minimalist-lines.jpg"), photos("svc-minimalist-lines.jpg")),
                new DemoService("trt_art_seasonal", "Nail art", "Seasonal set", "Limited motif — currently autumn leaves and gold", 39000, 40, photo("svc-seasonal-autumn.jpg"), photos("svc-seasonal-autumn.jpg", "svc-seasonal-autumn-2.jpg")),

                new DemoService("trt_addon_stone", "Add-ons", "Rhinestones", "Crystals on up to four nails", 18000, 15, photo("svc-rhinestones.jpg"), photos("svc-rhinestones.jpg", "svc-rhinestones-2.jpg")),
                new DemoService("trt_addon_chrome", "Add-ons", "Chrome powder", "Add chrome to an existing gel", 12000, 10, photo("svc-chrome-powder.jpg"), photos("svc-chrome-powder.jpg", "svc-full-chrome.jpg")),
                new DemoService("trt_addon_matte", "Add-ons", "Matte top", "Swap shine for a velvet finish", 8000, 10, photo("svc-matte-top.jpg"), photos("svc-matte-top.jpg")),
                new DemoService("trt_addon_cuticle", "Add-ons", "Extra cuticle work", "Longer dry-manicure pass", 15000, 15, photo("svc-cuticle-work.jpg"), photos("svc-cuticle-work.jpg")),

                new DemoService("trt_pkg_hands_feet", "Packages", "Hands + feet", "Classic manicure and pedicure in one visit", 95000, 100, photo("svc-hands-feet.jpg"), photos("svc-hands-feet.jpg", "svc-manicure.jpg", "svc-pedicure.jpg")),
                new DemoService("trt_pkg_gel_art", "Packages", "Gel + art", "Full gel with two accent nails painted", 89000, 90, photo("svc-gel-art-pkg.jpg"), photos("svc-gel-art-pkg.jpg", "svc-nail-art.jpg")),
                new DemoService("trt_pkg_bridal", "Packages", "Bridal set", "Soft nude, clean shape, and a trial-friendly finish", 149000, 120, photo("svc-bridal.jpg"), photos("svc-bridal.jpg", "svc-bridal-2.jpg", "svc-french-manicure.jpg")),
                new DemoService("trt_pkg_date", "Packages", "Date-night gel", "Gel colour, one accent, and a short massage", 79000, 75, photo("svc-date-night.jpg"), photos("svc-date-night.jpg", "svc-date-night-2.jpg")),
                new DemoService("trt_pkg_extensions_art", "Packages", "New set + art", "Gel extensions with a full-set motif", 159000, 150, photo("svc-newset-art.jpg"), photos("svc-newset-art.jpg", "svc-gel-extensions.jpg")),

                new DemoService("trt_kids_mini", "Kids", "Mini manicure", "Gentle shape and peel-off polish, ages 6–12", 29000, 25, photo("svc-kids-mini.jpg"), photos("svc-kids-mini.jpg")),
                new DemoService("trt_kids_sparkle", "Kids", "Sparkle polish", "Glitter or a simple heart on two nails", 35000, 30, photo("svc-kids-sparkle.jpg"), photos("svc-kids-sparkle.jpg")),
                new DemoService("trt_kids_art", "Kids", "Simple art", "Stickers or one painted accent per hand", 19000, 20, photo("svc-kids-art.jpg"), photos("svc-kids-art.jpg")),
                new DemoService("trt_kids_pedicure", "Kids", "Mini pedicure", "Trim, file, and a fun colour on toes", 32000, 30, photo("svc-kids-pedicure.jpg"), photos("svc-kids-pedicure.jpg")));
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
            String lead = photo("svc-manicure.jpg");
            treatment.setCoverAssetPath(lead);
            treatment.setResultAssetPaths(new ArrayList<>(List.of(lead, photo("svc-gel.jpg"))));
            treatmentRepository.save(treatment);
        }
    }

    private static List<String> demoHeroSlides() {
        return List.of(
                PHOTO_HERO_STUDIO,
                photo("hero-working.jpg"),
                photo("hero-french.jpg"),
                photo("hero-chrome.jpg"),
                photo("hero-pedicure.jpg"),
                photo("hero-tools.jpg"),
                photo("hero-detail-work.jpg"),
                photo("hero-waiting.jpg"));
    }

    private void attachDemoHeroSlidesIfMissing() {
        workspaceRepository.findById(DEMO_WORKSPACE_ID).ifPresent(workspace -> {
            workspace.setHeroAssetPath(PHOTO_HERO_STUDIO);
            workspace.setHeroAssetPaths(new ArrayList<>(demoHeroSlides()));
            workspaceRepository.save(workspace);
        });
    }

    private void attachDemoPortfolio() {
        String workspaceId = DEMO_WORKSPACE_ID;
        record Item(String id, String file, String captionEn, String captionUk) {}
        List<Item> items = List.of(
                new Item("pf_oksana_01", "svc-french-manicure.jpg", "Classic French", "Класичний френч"),
                new Item("pf_oksana_02", "svc-gel.jpg", "Gel that lasts", "Гель, який тримається"),
                new Item("pf_oksana_03", "svc-full-chrome.jpg", "Mirror chrome", "Дзеркальний хром"),
                new Item("pf_oksana_04", "svc-nail-art.jpg", "Hand-painted florals", "Ручний розпис"),
                new Item("pf_oksana_05", "svc-cateye.jpg", "Cat-eye gel", "Котяче око"),
                new Item("pf_oksana_06", "svc-bridal.jpg", "Bridal nude", "Весільний нюд"),
                new Item("pf_oksana_07", "svc-gel-extensions.jpg", "Gel extensions", "Гелеві нарощування"),
                new Item("pf_oksana_08", "svc-pedicure.jpg", "Pedicure", "Педикюр"),
                new Item("pf_oksana_09", "svc-rhinestones.jpg", "Crystals", "Стрази"),
                new Item("pf_oksana_10", "svc-seasonal-autumn.jpg", "Autumn set", "Осінній сет"),
                new Item("pf_oksana_11", "svc-date-night.jpg", "Date-night gel", "Вечірній гель"),
                new Item("pf_oksana_12", "svc-airbrush-ombre.jpg", "Airbrush ombré", "Аерограф омбре"),
                new Item("pf_oksana_13", "svc-3d-charms.jpg", "3D charms", "3D шарми"),
                new Item("pf_oksana_14", "hero-studio.jpg", "The studio", "Студія"),
                new Item("pf_oksana_15", "svc-spa-manicure.jpg", "Spa manicure", "СПА-манікюр"),
                new Item("pf_oksana_16", "svc-acrylic-extensions.jpg", "Acrylic length", "Акрилова довжина"),
                new Item("pf_1", "svc-manicure.jpg", "Natural gloss", "Натуральний блиск"),
                new Item("pf_2", "svc-french-chrome.jpg", "French with chrome", "Френч із хромом"));
        int sort = 0;
        for (Item item : items) {
            BookslotPortfolioAsset asset = portfolioRepository.findById(item.id()).orElseGet(BookslotPortfolioAsset::new);
            asset.setId(item.id())
                    .setWorkspaceId(workspaceId)
                    .setAssetPath(photo(item.file()))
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