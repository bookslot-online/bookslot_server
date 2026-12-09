package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.PrivacyDeletionRequestDto;
import com.panasiuk.pidkati.dto.bookslot.PublicIntakeAckDto;
import com.panasiuk.pidkati.model.bookslot.BookslotPrivacyDeletionRequest;
import com.panasiuk.pidkati.repository.bookslot.BookslotPrivacyDeletionRequestRepository;
import com.panasiuk.pidkati.service.email.EmailService;
import com.panasiuk.pidkati.service.email.dto.EmailRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.HtmlUtils;

import java.time.Clock;
import java.time.Instant;

@Slf4j
@Service
public class BookslotPrivacyDeletionService {

    static final String SUPPORT_TO = "support@bookslot.online";

    private final BookslotPrivacyDeletionRequestRepository repository;
    private final EmailService emailService;
    private final Clock clock;
    private final HourlyIpPostRateLimiter rateLimiter;

    public BookslotPrivacyDeletionService(
            BookslotPrivacyDeletionRequestRepository repository,
            EmailService emailService,
            Clock clock) {
        this.repository = repository;
        this.emailService = emailService;
        this.clock = clock;
        this.rateLimiter = new HourlyIpPostRateLimiter(clock);
    }

    public PublicIntakeAckDto submit(PrivacyDeletionRequestDto body, String clientIp) {
        if (body == null || isBlank(body.getPhone())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "phone_required");
        }
        rateLimiter.check(clientIp);
        Instant createdAt = Instant.now(clock);
        BookslotPrivacyDeletionRequest saved = repository.save(new BookslotPrivacyDeletionRequest()
                .setHostLabel(trimToNull(body.getHostLabel()))
                .setPhone(body.getPhone().trim())
                .setName(trimToNull(body.getName()))
                .setMessage(trimToNull(body.getMessage()))
                .setClientIp(trimToNull(clientIp))
                .setCreatedAt(createdAt));
        notifySupport(saved);
        return new PublicIntakeAckDto().setId(saved.getId()).setCreatedAt(saved.getCreatedAt());
    }

    private void notifySupport(BookslotPrivacyDeletionRequest saved) {
        String text = """
                Guest deletion request
                id: %s
                createdAt: %s
                hostLabel: %s
                phone: %s
                name: %s
                message: %s
                """.formatted(
                saved.getId(),
                saved.getCreatedAt(),
                nullToDash(saved.getHostLabel()),
                saved.getPhone(),
                nullToDash(saved.getName()),
                nullToDash(saved.getMessage()));
        try {
            emailService.sendEmail(EmailRequest.of(
                    SUPPORT_TO,
                    "Bookslot guest deletion request",
                    "<pre>" + HtmlUtils.htmlEscape(text) + "</pre>",
                    text));
        } catch (Exception e) {
            log.warn("Privacy deletion email failed; record {} still stored", saved.getId(), e);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String trimToNull(String value) {
        if (isBlank(value)) {
            return null;
        }
        return value.trim();
    }

    private static String nullToDash(String value) {
        return value == null ? "-" : value;
    }
}
