package com.panasiuk.pidkati.dto.bookslot;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.WeeklyHourBlock;
import com.panasiuk.pidkati.service.bookslot.BookslotCurrency;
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
    private Map<String, String> aboutByLocale;
    private String city;
    private String addressLine;
    private String mapsPlaceId;
    private String phoneE164;
    private String instagramHandle;
    private String facebookHandle;
    private String tiktokHandle;
    private String youtubeHandle;
    private String pinterestHandle;
    private String telegramHandle;
    @JsonProperty("xHandle")
    private String xHandle;
    private String logoAssetPath;
    private String heroAssetPath;
    private List<String> heroAssetPaths;
    private String accentColorHex;
    private String heroTextMode;
    private String heroTextSize;
    private String heroTextColor;
    private String ianaTimeZone;
    private List<WeeklyHourBlock> weeklyHours;
    private Boolean published;
    private String defaultCurrency;
    private String sourceLocale;
    private String retranslatePolicy;
    private Boolean rememberRetranslatePolicy;
    private Boolean forceTranslate;
    private Map<String, List<String>> manualLocalesByField;
    private String contentRetranslatePolicy;
    private String contentSourceLocale;

    public static WorkspaceAdminDto fromEntity(BookslotWorkspace w) {
        return new WorkspaceAdminDto()
                .setId(w.getId())
                .setHostLabel(w.getHostLabel())
                .setTitlesByLocale(w.getTitlesByLocale() != null ? new LinkedHashMap<>(w.getTitlesByLocale()) : new LinkedHashMap<>())
                .setTaglineByLocale(w.getTaglineByLocale() != null ? new LinkedHashMap<>(w.getTaglineByLocale()) : new LinkedHashMap<>())
                .setHeroKickerByLocale(w.getHeroKickerByLocale() != null ? new LinkedHashMap<>(w.getHeroKickerByLocale()) : new LinkedHashMap<>())
                .setHeroHintByLocale(w.getHeroHintByLocale() != null ? new LinkedHashMap<>(w.getHeroHintByLocale()) : new LinkedHashMap<>())
                .setAboutByLocale(w.getAboutByLocale() != null ? new LinkedHashMap<>(w.getAboutByLocale()) : new LinkedHashMap<>())
                .setCity(w.getCity())
                .setAddressLine(w.getAddressLine())
                .setMapsPlaceId(w.getMapsPlaceId())
                .setPhoneE164(w.getPhoneE164())
                .setInstagramHandle(w.getInstagramHandle())
                .setFacebookHandle(w.getFacebookHandle())
                .setTiktokHandle(w.getTiktokHandle())
                .setYoutubeHandle(w.getYoutubeHandle())
                .setPinterestHandle(w.getPinterestHandle())
                .setTelegramHandle(w.getTelegramHandle())
                .setXHandle(w.getXHandle())
                .setLogoAssetPath(w.getLogoAssetPath())
                .setHeroAssetPath(w.resolvedHeroAssetPaths().stream().findFirst().orElse(w.getHeroAssetPath()))
                .setHeroAssetPaths(w.resolvedHeroAssetPaths())
                .setAccentColorHex(w.getAccentColorHex())
                .setHeroTextMode(BookslotHeroTextStyle.sanitizeMode(w.getHeroTextMode()))
                .setHeroTextSize(BookslotHeroTextStyle.sanitizeSize(w.getHeroTextSize()))
                .setHeroTextColor(BookslotHeroTextStyle.sanitizeColor(w.getHeroTextColor(), w.getHeroTextMode()))
                .setIanaTimeZone(w.getIanaTimeZone())
                .setWeeklyHours(w.getWeeklyHours() != null ? new ArrayList<>(w.getWeeklyHours()) : new ArrayList<>())
                .setPublished(w.isPublished())
                .setDefaultCurrency(BookslotCurrency.sanitizeOrDefault(w.getDefaultCurrency()))
                .setManualLocalesByField(w.getManualLocalesByField() != null
                        ? copyManuals(w.getManualLocalesByField())
                        : new LinkedHashMap<>())
                .setContentRetranslatePolicy(w.getContentRetranslatePolicy())
                .setContentSourceLocale(w.getContentSourceLocale());
    }

    private static Map<String, List<String>> copyManuals(Map<String, List<String>> manuals) {
        Map<String, List<String>> copy = new LinkedHashMap<>();
        manuals.forEach((field, locales) ->
                copy.put(field, locales != null ? new ArrayList<>(locales) : new ArrayList<>()));
        return copy;
    }
}