package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.common.utils.ExceptionDiagnostics;
import com.panasiuk.pidkati.config.OAuthProperties;
import com.panasiuk.pidkati.config.bookslot.BookslotNotificationProperties;
import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.bookslot.i18n.AppLocales;
import com.panasiuk.pidkati.service.email.EmailService;
import com.panasiuk.pidkati.service.email.dto.EmailRequest;
import com.panasiuk.pidkati.service.email.template.EmailTemplateService;
import com.panasiuk.pidkati.service.email.template.EmailTemplateService.EmailContent;
import com.panasiuk.pidkati.service.i18n.I18nService;
import com.panasiuk.pidkati.service.phone.TransactionalSmsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class BookslotNewBookingNotifier {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd.MM");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd.MM HH:mm");

    private final EmailService emailService;
    private final EmailTemplateService emailTemplateService;
    private final I18nService i18nService;
    private final UserRepository userRepository;
    private final BookslotReservationRepository reservationRepository;
    private final TransactionalSmsService transactionalSmsService;
    private final BookslotPushSender pushSender;
    private final OAuthProperties oauthProperties;
    private final BookslotNotificationProperties notificationProperties;

    public void notifyOwner(BookslotWorkspace workspace, BookslotReservation reservation) {
        if (reservation == null || reservation.getAdminNotifiedAt() != null) {
            return;
        }
        if (workspace == null || StringUtils.isBlank(workspace.getId())) {
            return;
        }
        User owner = null;
        if (StringUtils.isNotBlank(workspace.getOwnerUserId())) {
            owner = userRepository.findById(workspace.getOwnerUserId()).orElse(null);
        }
        List<User> recipients = recipientsForWorkspace(workspace, owner);
        if (owner == null && recipients.isEmpty()) {
            log.warn("Skipping new-booking notify: no owner or workspace users for {}", workspace.getId());
            return;
        }
        User primary = owner != null ? owner : recipients.get(0);
        try {
            String calendarUrl = calendarUrl(reservation);
            String guest = guestName(reservation);
            String guestPhone = StringUtils.defaultString(reservation.getGuestPhone());

            for (User recipient : recipients) {
                String locale = StringUtils.defaultIfBlank(recipient.getLocale(), "en");
                String service = localizedTitle(
                        reservation.getTreatmentSnapshot() != null ? reservation.getTreatmentSnapshot().getTitlesByLocale() : null,
                        locale);
                ZonedDateTime whenAt = zonedStart(reservation.getStartsAt(), recipient.getZoneId());
                String when = whenAt.format(WHEN);
                String workspaceName = localizedTitle(workspace.getTitlesByLocale(), locale);
                sendEmail(recipient, locale, calendarUrl, service, when, guest, guestPhone, workspaceName);
            }

            String locale = StringUtils.defaultIfBlank(primary.getLocale(), "en");
            String service = localizedTitle(
                    reservation.getTreatmentSnapshot() != null ? reservation.getTreatmentSnapshot().getTitlesByLocale() : null,
                    locale);
            ZonedDateTime whenAt = zonedStart(reservation.getStartsAt(), primary.getZoneId());
            String date = whenAt.format(DATE);
            String time = whenAt.format(TIME);

            try {
                if (pushSender.hasActiveSubscription(primary.getLogin(), workspace.getId())) {
                    sendPush(primary, workspace.getId(), locale, calendarUrl);
                }
            } catch (Exception e) {
                log.warn("Push subscription check failed: {}", e.getMessage());
            }
            sendSms(primary, locale, service, date, time, calendarUrl);
        } finally {
            reservation.setAdminNotifiedAt(Instant.now());
            reservationRepository.save(reservation);
        }
    }

    private List<User> recipientsForWorkspace(BookslotWorkspace workspace, User owner) {
        Map<String, User> byLogin = new LinkedHashMap<>();
        if (owner != null && StringUtils.isNotBlank(owner.getLogin())) {
            byLogin.put(owner.getLogin(), owner);
        }
        try {
            for (User user : userRepository.findAll()) {
                if (user == null || StringUtils.isBlank(user.getLogin())) {
                    continue;
                }
                if (workspace.getId().equals(extractWorkspaceId(user))) {
                    byLogin.putIfAbsent(user.getLogin(), user);
                }
            }
        } catch (Exception e) {
            log.warn("Listing workspace admins for new-booking notify failed: {}", e.getMessage());
        }
        return List.copyOf(byLogin.values());
    }

    /** Same keys as {@link BookslotStaffService#extractWorkspaceId}. */
    private static String extractWorkspaceId(User user) {
        Map<String, Object> params = user.getParameters();
        if (params == null) {
            return null;
        }
        Object id = params.get("workspaceId");
        if (id == null) {
            id = params.get("bookslotWorkspaceId");
        }
        return id != null ? Objects.toString(id) : null;
    }

    private void sendEmail(
            User owner,
            String locale,
            String calendarUrl,
            String service,
            String when,
            String guest,
            String guestPhone,
            String workspaceName) {
        if (StringUtils.isBlank(owner.getEmail())) {
            return;
        }
        try {
            EmailContent content = emailTemplateService.generateNewBooking(
                    locale, calendarUrl, service, when, guest, guestPhone, workspaceName);
            emailService.sendEmail(EmailRequest.of(
                    owner.getEmail(),
                    content.subject(),
                    content.htmlContent(),
                    content.textContent()));
        } catch (Exception e) {
            log.error(
                    "New-booking email failed for {} (locale={}): {}",
                    ExceptionDiagnostics.maskEmailForLog(owner.getEmail()),
                    locale,
                    ExceptionDiagnostics.rootCauseSummary(e),
                    e);
        }
    }

    private boolean sendPush(User owner, String workspaceId, String locale, String calendarUrl) {
        try {
            String title = i18nService.translateWithFallback("newBooking.pushTitle", locale);
            String body = i18nService.translateWithFallback("newBooking.pushBody", locale);
            return pushSender.sendNewBooking(owner.getLogin(), workspaceId, title, body, calendarUrl);
        } catch (Exception e) {
            log.warn("New-booking push failed for {}: {}", owner.getLogin(), e.getMessage());
            return false;
        }
    }

    private void sendSms(User owner, String locale, String service, String date, String time, String link) {
        if (!notificationProperties.getSms().isEnabled() || StringUtils.isBlank(owner.getPhone())) {
            return;
        }
        try {
            String template = i18nService.translateWithFallback("newBooking.sms", locale);
            String body = template
                    .replace("{service}", service)
                    .replace("{date}", date)
                    .replace("{time}", time)
                    .replace("{link}", link);
            transactionalSmsService.sendMessage(owner.getPhone(), body);
        } catch (Exception e) {
            log.warn("New-booking SMS failed for {}: {}", owner.getLogin(), e.getMessage());
        }
    }

    private String calendarUrl(BookslotReservation reservation) {
        String base = StringUtils.defaultIfBlank(oauthProperties.getFrontendUrl(), "http://localhost:3000");
        String starts = reservation.getStartsAt() != null ? reservation.getStartsAt().toString() : "";
        return base.replaceAll("/+$", "")
                + "/admin/calendar?event=" + reservation.getId()
                + "&at=" + starts
                + "&filter=pending";
    }

    private static ZonedDateTime zonedStart(Instant startsAt, String zoneId) {
        Instant instant = startsAt != null ? startsAt : Instant.now();
        ZoneId zone = ZoneId.of("UTC");
        if (StringUtils.isNotBlank(zoneId)) {
            try {
                zone = ZoneId.of(zoneId);
            } catch (Exception ignored) {
                zone = ZoneId.of("UTC");
            }
        }
        return instant.atZone(zone);
    }

    private static String guestName(BookslotReservation reservation) {
        String given = StringUtils.trimToEmpty(reservation.getGuestGivenName());
        String family = StringUtils.trimToEmpty(reservation.getGuestFamilyName());
        return (given + " " + family).trim();
    }

    private static String localizedTitle(Map<String, String> titles, String preferredLocale) {
        if (titles == null || titles.isEmpty()) {
            return "";
        }
        if (preferredLocale != null && StringUtils.isNotBlank(titles.get(preferredLocale))) {
            return titles.get(preferredLocale).trim();
        }
        for (String fallback : new String[] {"uk", "en"}) {
            if (StringUtils.isNotBlank(titles.get(fallback))) {
                return titles.get(fallback).trim();
            }
        }
        for (String locale : AppLocales.ALL) {
            if (StringUtils.isNotBlank(titles.get(locale))) {
                return titles.get(locale).trim();
            }
        }
        for (String value : titles.values()) {
            if (StringUtils.isNotBlank(value)) {
                return value.trim();
            }
        }
        return "";
    }
}
