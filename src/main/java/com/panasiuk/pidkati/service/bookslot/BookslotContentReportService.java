package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.dto.bookslot.ContentReportRequestDto;
import com.panasiuk.pidkati.dto.bookslot.PublicIntakeAckDto;
import com.panasiuk.pidkati.model.bookslot.BookslotContentReport;
import com.panasiuk.pidkati.repository.bookslot.BookslotContentReportRepository;
import com.panasiuk.pidkati.service.email.EmailService;
import com.panasiuk.pidkati.service.email.dto.EmailRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.HtmlUtils;

import java.time.Clock;
import java.time.Instant;
import java.util.Set;

@Slf4j
@Service
public class BookslotContentReportService {

    static final String SUPPORT_TO = "support@bookslot.online";
    private static final Set<String> KINDS = Set.of("copyright", "personal_data", "illegal", "other");

    private final BookslotContentReportRepository repository;
    private final EmailService emailService;
    private final Clock clock;
    private final HourlyIpPostRateLimiter rateLimiter;

    public BookslotContentReportService(
            BookslotContentReportRepository repository,
            EmailService emailService,
            Clock clock) {
        this.repository = repository;
        this.emailService = emailService;
        this.clock = clock;
        this.rateLimiter = new HourlyIpPostRateLimiter(clock);
    }

    public PublicIntakeAckDto submit(ContentReportRequestDto body, String clientIp) {
        if (body == null
                || isBlank(body.getEmail())
                || isBlank(body.getDetails())
                || isBlank(body.getKind())
                || !KINDS.contains(body.getKind().trim())
                || (isBlank(body.getHostLabel()) && isBlank(body.getUrl()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "report_required_fields");
        }
        rateLimiter.check(clientIp);
        Instant createdAt = Instant.now(clock);
        BookslotContentReport saved = repository.save(new BookslotContentReport()
                .setHostLabel(trimToNull(body.getHostLabel()))
                .setUrl(trimToNull(body.getUrl()))
                .setKind(body.getKind().trim())
                .setEmail(body.getEmail().trim())
                .setDetails(body.getDetails().trim())
                .setClientIp(trimToNull(clientIp))
                .setCreatedAt(createdAt));
        notifySupport(saved);
        return new PublicIntakeAckDto().setId(saved.getId()).setCreatedAt(saved.getCreatedAt());
    }

    private void notifySupport(BookslotContentReport saved) {
        String text = """
                Content report
                id: %s
                createdAt: %s
                kind: %s
                hostLabel: %s
                url: %s
                email: %s
                details: %s
                """.formatted(
                saved.getId(),
                saved.getCreatedAt(),
                saved.getKind(),
                nullToDash(saved.getHostLabel()),
                nullToDash(saved.getUrl()),
                saved.getEmail(),
                saved.getDetails());
        try {
            emailService.sendEmail(EmailRequest.of(
                    SUPPORT_TO,
                    "Bookslot content report",
                    "<pre>" + HtmlUtils.htmlEscape(text) + "</pre>",
                    text));
        } catch (Exception e) {
            log.warn("Content report email failed; record {} still stored", saved.getId(), e);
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
