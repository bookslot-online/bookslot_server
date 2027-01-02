package com.panasiuk.pidkati.model.bookslot;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import com.panasiuk.pidkati.service.bookslot.BookslotServiceCatalogLayout;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@ToString
@EqualsAndHashCode
@Accessors(chain = true)
@Document(collection = "bookslot_workspaces")
public class BookslotWorkspace {

    @Id
    private String id;

    @Indexed(unique = true)
    private String hostLabel;

    private Map<String, String> titlesByLocale = new LinkedHashMap<>();
    private Map<String, String> taglineByLocale = new LinkedHashMap<>();
    private Map<String, String> heroKickerByLocale = new LinkedHashMap<>();
    private Map<String, String> heroHintByLocale = new LinkedHashMap<>();
    /** Null means shown (legacy workspaces). */
    private Boolean heroKickerEnabled;
    /** Null means shown (legacy workspaces). */
    private Boolean heroHintEnabled;
    /** Null means shown only when owner slogan text already exists (legacy). */
    private Boolean heroTaglineEnabled;
    private Map<String, String> aboutByLocale = new LinkedHashMap<>();
    private String city;
    private Map<String, String> cityByLocale = new LinkedHashMap<>();
    /** Street and building shown on the public contact card. */
    private String addressLine;
    /** Google Place ID so the public contact link opens the exact Maps pin. */
    private String mapsPlaceId;
    private String phoneE164;
    private String instagramHandle;
    private String facebookHandle;
    private String tiktokHandle;
    private String youtubeHandle;
    private String pinterestHandle;
    private String telegramHandle;
    private String threadsHandle;
    private String xHandle;
    /** WhatsApp number shown on the site; independent of phoneE164. */
    private String whatsappHandle;
    private String logoAssetPath;
    private String heroAssetPath;
    private List<String> heroAssetPaths = new ArrayList<>();
    /** Per-slide contain/cover + focal point, aligned with heroAssetPaths. */
    private List<HeroSlideLayout> heroSlideLayouts = new ArrayList<>();
    private String accentColorHex;
    /** Optional button fill override when the site runs in light mode. */
    private String accentColorHexLight;
    /** Optional button fill override when the site runs in dark mode. */
    private String accentColorHexDark;
    /** Optional label color on accent buttons in light mode. */
    private String accentForegroundHexLight;
    /** Optional label color on accent buttons in dark mode. */
    private String accentForegroundHexDark;
    /** nothing | glass | clear | plaque — readability of hero copy on media. */
    private String heroTextMode;
    /** s | m | l — scale for the whole hero copy block. */
    private String heroTextSize;
    /** Hex color for kicker, title, tagline, city, and hint. */
    private String heroTextColor;
    /** 0–100, copy stack horizontal origin. Null = default 8. */
    private Double heroCopyX;
    /** 0–100, copy stack vertical origin. Null = default 82. */
    private Double heroCopyY;
    private String ianaTimeZone;
    /** ISO 4217 code for service prices unless a treatment overrides it. */
    private String defaultCurrency;
    private List<WeeklyHourBlock> weeklyHours = new ArrayList<>();
    /** Unpublished until onboarding :publish (or seed) sets this true. */
    private boolean published = false;
    /** Instant the owner accepted they are the publisher of this site (self-serve publish or claim). */
    private Instant contentResponsibilityAcceptedAt;
    /** Null = self-serve / legacy. UNCLAIMED = sales-provisioned, CLAIMED = bound to owner. */
    private String claimStatus;
    private String provisionedByUserId;
    private String ownerUserId;
    private Instant claimedAt;
    /** REPLACE_AUTO | KEEP_MANUAL | null until the owner remembers a choice. */
    private String contentRetranslatePolicy;
    /** Locale last used as Gemini source for owner copy. */
    private String contentSourceLocale;
    /** Locale ids the owner edited by hand, keyed by translatable field id. */
    private Map<String, List<String>> manualLocalesByField = new LinkedHashMap<>();
    /** Null = on. When false, the public site keeps large service cards. */
    private Boolean serviceCatalogEnabled;
    /** Minimum services before list layout; null = {@link BookslotServiceCatalogLayout#DEFAULT_MIN_COUNT}. */
    private Integer serviceCatalogMinCount;
    /** Photo card height preset on the public site; null = standard. */
    private String serviceCatalogDetailSize;
    /** Admin-defined group labels per UI locale (may exist before any service uses them). */
    private Map<String, List<String>> serviceGroupNamesByLocale = new LinkedHashMap<>();

    @CreatedDate
    private LocalDateTime createdAt;

    @LastModifiedDate
    private LocalDateTime updatedAt;

    public boolean heroKickerIsEnabled() {
        return Boolean.TRUE.equals(heroKickerEnabled);
    }

    public boolean heroHintIsEnabled() {
        return heroHintEnabled == null || heroHintEnabled;
    }

    public boolean heroTaglineIsEnabled() {
        if (heroTaglineEnabled != null) {
            return heroTaglineEnabled;
        }
        return hasOwnerTagline();
    }

    boolean hasOwnerTagline() {
        if (taglineByLocale == null || taglineByLocale.isEmpty()) {
            return false;
        }
        for (String value : taglineByLocale.values()) {
            if (value != null && !value.isBlank()) {
                return true;
            }
        }
        return false;
    }

    public boolean serviceCatalogIsEnabled() {
        return BookslotServiceCatalogLayout.isEnabled(serviceCatalogEnabled);
    }

    public int resolvedServiceCatalogMinCount() {
        return BookslotServiceCatalogLayout.sanitizeMinCount(serviceCatalogMinCount);
    }

    public String resolvedServiceCatalogDetailSize() {
        return BookslotServiceCatalogLayout.resolvedDetailSize(serviceCatalogDetailSize);
    }

    public List<String> resolvedHeroAssetPaths() {
        List<String> paths = heroAssetPaths != null ? new ArrayList<>(heroAssetPaths) : new ArrayList<>();
        paths.removeIf(path -> path == null || path.isBlank());
        if (paths.isEmpty() && heroAssetPath != null && !heroAssetPath.isBlank()) {
            paths.add(heroAssetPath);
        }
        return paths;
    }
}