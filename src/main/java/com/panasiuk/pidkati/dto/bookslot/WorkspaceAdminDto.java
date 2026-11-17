package com.panasiuk.pidkati.dto.bookslot;

import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.WeeklyHourBlock;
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
    private Map<String, String> aboutByLocale;
    private String city;
    private String phoneE164;
    private String instagramHandle;
    private String logoAssetPath;
    private String heroAssetPath;
    private String accentColorHex;
    private String ianaTimeZone;
    private List<WeeklyHourBlock> weeklyHours;
    private Boolean published;

    public static WorkspaceAdminDto fromEntity(BookslotWorkspace w) {
        return new WorkspaceAdminDto()
                .setId(w.getId())
                .setHostLabel(w.getHostLabel())
                .setTitlesByLocale(w.getTitlesByLocale() != null ? new LinkedHashMap<>(w.getTitlesByLocale()) : new LinkedHashMap<>())
                .setTaglineByLocale(w.getTaglineByLocale() != null ? new LinkedHashMap<>(w.getTaglineByLocale()) : new LinkedHashMap<>())
                .setAboutByLocale(w.getAboutByLocale() != null ? new LinkedHashMap<>(w.getAboutByLocale()) : new LinkedHashMap<>())
                .setCity(w.getCity())
                .setPhoneE164(w.getPhoneE164())
                .setInstagramHandle(w.getInstagramHandle())
                .setLogoAssetPath(w.getLogoAssetPath())
                .setHeroAssetPath(w.getHeroAssetPath())
                .setAccentColorHex(w.getAccentColorHex())
                .setIanaTimeZone(w.getIanaTimeZone())
                .setWeeklyHours(w.getWeeklyHours() != null ? new ArrayList<>(w.getWeeklyHours()) : new ArrayList<>())
                .setPublished(w.isPublished());
    }
}