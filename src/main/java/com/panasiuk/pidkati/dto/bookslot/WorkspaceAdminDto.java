package com.panasiuk.pidkati.dto.bookslot;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.HeroSlideLayout;
import com.panasiuk.pidkati.model.bookslot.WeeklyHourBlock;
import com.panasiuk.pidkati.service.bookslot.BookslotCurrency;
import com.panasiuk.pidkati.service.bookslot.BookslotHeroSlideLayouts;
import com.panasiuk.pidkati.service.bookslot.BookslotHeroTextStyle;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@Accessors(chain = true)
public class WorkspaceAdminDto {
    private String id;
    private String hostLabel;
    private Map<String, String> titlesByLocale;
    private Map<String, String> taglineByLocale;
    private Map<String, String> heroKickerByLocale;
    private Map<String, String> heroHintByLocale;
    private Boolean heroKickerEnabled;
    private Boolean heroHintEnabled;
    private Boolean heroTaglineEnabled;
    private Map<String, String> aboutByLocale;
    private String city;
    private Map<String, String> cityByLocale;
    private String addressLine;
    private String mapsPlaceId;
    private String phoneE164;
    private String instagramHandle;
    private String facebookHandle;
    private String tiktokHandle;
    private String youtubeHandle;
    private String pinterestHandle;
    private String telegramHandle;
    private String threadsHandle;
    @JsonProperty("xHandle")
    private String xHandle;
    private String whatsappHandle;
    private String logoAssetPath;
    private String heroAssetPath;
    private List<String> heroAssetPaths;
    private List<HeroSlideLayout> heroSlideLayouts;
    private String accentColorHex;
    private String accentColorHexLight;
    private String accentColorHexDark;
    private String accentForegroundHexLight;
    private String accentForegroundHexDark;
    private String heroTextMode;
    private String heroTextSize;
    private String heroTextColor;
    private Double heroCopyX;
    private Double heroCopyY;
    private String ianaTimeZone;
    private List<WeeklyHourBlock> weeklyHours;
    private Boolean published;
    private String defaultCurrency;
    private String sourceLocale;
    private String retranslatePolicy;
    private Boolean rememberRetranslatePolicy;
    private Boolean forceTranslate;
    private Boolean translationQueued;
    private Map<String, List<String>> manualLocalesByField;
    private String contentRetranslatePolicy;
    private String contentSourceLocale;
    private Boolean serviceCatalogEnabled;
    private Integer serviceCatalogMinCount;
    private String serviceCatalogDetailSize;
    private Map<String, List<String>> serviceGroupNamesByLocale;

    public static WorkspaceAdminDto fromEntity(BookslotWorkspace w) {
        return new WorkspaceAdminDto()
                .setId(w.getId())
                .setHostLabel(w.getHostLabel())
                .setTitlesByLocale(w.getTitlesByLocale() != null ? new LinkedHashMap<>(w.getTitlesByLocale()) : new LinkedHashMap<>())
                .setTaglineByLocale(w.getTaglineByLocale() != null ? new LinkedHashMap<>(w.getTaglineByLocale()) : new LinkedHashMap<>())
                .setHeroKickerByLocale(w.getHeroKickerByLocale() != null ? new LinkedHashMap<>(w.getHeroKickerByLocale()) : new LinkedHashMap<>())
                .setHeroHintByLocale(w.getHeroHintByLocale() != null ? new LinkedHashMap<>(w.getHeroHintByLocale()) : new LinkedHashMap<>())
                .setHeroKickerEnabled(w.heroKickerIsEnabled())
                .setHeroHintEnabled(w.heroHintIsEnabled())
                .setHeroTaglineEnabled(w.heroTaglineIsEnabled())
                .setAboutByLocale(w.getAboutByLocale() != null ? new LinkedHashMap<>(w.getAboutByLocale()) : new LinkedHashMap<>())
                .setCity(w.getCity())
                .setCityByLocale(w.getCityByLocale() != null ? new LinkedHashMap<>(w.getCityByLocale()) : new LinkedHashMap<>())
                .setAddressLine(w.getAddressLine())
                .setMapsPlaceId(w.getMapsPlaceId())
                .setPhoneE164(w.getPhoneE164())
                .setInstagramHandle(w.getInstagramHandle())
                .setFacebookHandle(w.getFacebookHandle())
                .setTiktokHandle(w.getTiktokHandle())
                .setYoutubeHandle(w.getYoutubeHandle())
                .setPinterestHandle(w.getPinterestHandle())
                .setTelegramHandle(w.getTelegramHandle())
                .setThreadsHandle(w.getThreadsHandle())
                .setXHandle(w.getXHandle())
                .setWhatsappHandle(w.getWhatsappHandle())
                .setLogoAssetPath(w.getLogoAssetPath())
                .setHeroAssetPath(w.resolvedHeroAssetPaths().stream().findFirst().orElse(w.getHeroAssetPath()))
                .setHeroAssetPaths(w.resolvedHeroAssetPaths())
                .setHeroSlideLayouts(BookslotHeroSlideLayouts.align(w.resolvedHeroAssetPaths(), w.getHeroSlideLayouts()))
                .setAccentColorHex(w.getAccentColorHex())
                .setAccentColorHexLight(w.getAccentColorHexLight())
                .setAccentColorHexDark(w.getAccentColorHexDark())
                .setAccentForegroundHexLight(w.getAccentForegroundHexLight())
                .setAccentForegroundHexDark(w.getAccentForegroundHexDark())
                .setHeroTextMode(BookslotHeroTextStyle.sanitizeMode(w.getHeroTextMode()))
                .setHeroTextSize(BookslotHeroTextStyle.sanitizeSize(w.getHeroTextSize()))
                .setHeroTextColor(BookslotHeroTextStyle.sanitizeColor(w.getHeroTextColor(), w.getHeroTextMode()))
                .setHeroCopyX(BookslotHeroTextStyle.sanitizeCopyPercent(w.getHeroCopyX(), BookslotHeroTextStyle.DEFAULT_COPY_X))
                .setHeroCopyY(BookslotHeroTextStyle.sanitizeCopyPercent(w.getHeroCopyY(), BookslotHeroTextStyle.DEFAULT_COPY_Y))
                .setIanaTimeZone(w.getIanaTimeZone())
                .setWeeklyHours(w.getWeeklyHours() != null ? new ArrayList<>(w.getWeeklyHours()) : new ArrayList<>())
                .setPublished(w.isPublished())
                .setDefaultCurrency(BookslotCurrency.sanitizeOrDefault(w.getDefaultCurrency()))
                .setManualLocalesByField(w.getManualLocalesByField() != null
                        ? copyManuals(w.getManualLocalesByField())
                        : new LinkedHashMap<>())
                .setContentRetranslatePolicy(w.getContentRetranslatePolicy())
                .setContentSourceLocale(w.getContentSourceLocale())
                .setServiceCatalogEnabled(w.serviceCatalogIsEnabled())
                .setServiceCatalogMinCount(w.resolvedServiceCatalogMinCount())
                .setServiceCatalogDetailSize(w.resolvedServiceCatalogDetailSize())
                .setServiceGroupNamesByLocale(copyCatalog(w.getServiceGroupNamesByLocale()));
    }

    private static Map<String, List<String>> copyCatalog(Map<String, List<String>> catalog) {
        Map<String, List<String>> copy = new LinkedHashMap<>();
        if (catalog == null) {
            return copy;
        }
        catalog.forEach((locale, names) ->
                copy.put(locale, names != null ? new ArrayList<>(names) : new ArrayList<>()));
        return copy;
    }

    private static Map<String, List<String>> copyManuals(Map<String, List<String>> manuals) {
        Map<String, List<String>> copy = new LinkedHashMap<>();
        manuals.forEach((field, locales) ->
                copy.put(field, locales != null ? new ArrayList<>(locales) : new ArrayList<>()));
        return copy;
    }
}