package com.panasiuk.pidkati.model.bookslot;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Document("bookslot_workspace_settings")
@Getter
@Setter
@Accessors(chain = true)
public class BookslotWorkspaceSettings {

    @Id
    private String workspaceId;

    /** Inclusive calendar days from today; 0 = today only. */
    public static final int DEFAULT_BOOKING_LEAD_DAYS = 14;
    public static final int MIN_BOOKING_LEAD_DAYS = 0;
    /** Matches public availability max range (`from` + 45 days). */
    public static final int MAX_BOOKING_LEAD_DAYS = 45;

    private Integer bookingLeadDays = DEFAULT_BOOKING_LEAD_DAYS;
    private Integer reminderHoursBefore = 24;
    private Boolean allowGuestCancel = true;
    private Integer winBackDays = 60;
    private Integer noShowFeePercent = 50;
    private Integer pointsPerVisit = 10;

    private List<EmbeddedVoucher> vouchers = new ArrayList<>();
    private List<EmbeddedHotSlot> hotSlots = new ArrayList<>();
    private List<EmbeddedNotificationLog> notificationLog = new ArrayList<>();

    private Map<String, Boolean> channels = defaultChannels();
    private Map<String, Boolean> integrations = defaultIntegrations();

    public static int resolveLeadDays(Integer value) {
        if (value == null) {
            return DEFAULT_BOOKING_LEAD_DAYS;
        }
        if (value < MIN_BOOKING_LEAD_DAYS) {
            return MIN_BOOKING_LEAD_DAYS;
        }
        if (value > MAX_BOOKING_LEAD_DAYS) {
            return MAX_BOOKING_LEAD_DAYS;
        }
        return value;
    }

    public static Map<String, Boolean> defaultChannels() {
        Map<String, Boolean> m = new HashMap<>();
        m.put("web", true);
        m.put("google", false);
        m.put("instagram", true);
        m.put("qr", true);
        return m;
    }

    public static Map<String, Boolean> defaultIntegrations() {
        Map<String, Boolean> m = new HashMap<>();
        m.put("googleReserve", false);
        m.put("metaBooking", false);
        return m;
    }

    @Getter
    @Setter
    @Accessors(chain = true)
    public static class EmbeddedVoucher {
        private String id;
        private String code;
        private Integer amountCzk;
        private boolean active;
    }

    @Getter
    @Setter
    @Accessors(chain = true)
    public static class EmbeddedHotSlot {
        private String id;
        private String startsAt;
        private Integer discountPercent;
        private boolean published;
    }

    @Getter
    @Setter
    @Accessors(chain = true)
    public static class EmbeddedNotificationLog {
        private String id;
        private String channel;
        private String message;
        private String at;
    }
}