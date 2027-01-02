package com.panasiuk.pidkati.service.bookslot;

import com.panasiuk.pidkati.config.OAuthProperties;
import com.panasiuk.pidkati.model.bookslot.BookingAnswer;
import com.panasiuk.pidkati.model.bookslot.BookslotReservation;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.bookslot.ReservationTreatmentSnapshot;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.bookslot.BookslotReservationRepository;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.service.email.EmailService;
import com.panasiuk.pidkati.service.email.dto.EmailRequest;
import com.panasiuk.pidkati.service.email.template.EmailTemplateService;
import com.panasiuk.pidkati.service.email.template.EmailTemplateService.EmailContent;
import com.panasiuk.pidkati.service.i18n.I18nService;
import com.panasiuk.pidkati.service.phone.TransactionalSmsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookslotNewBookingNotifierTest {

    @Mock
    private EmailService emailService;
    @Mock
    private EmailTemplateService emailTemplateService;
    @Mock
    private I18nService i18nService;
    @Mock
    private UserRepository userRepository;
    @Mock
    private BookslotReservationRepository reservationRepository;
    @Mock
    private TransactionalSmsService transactionalSmsService;
    @Mock
    private BookslotPushSender pushSender;

    private final OAuthProperties oauthProperties = new OAuthProperties().setFrontendUrl("http://localhost:3000");

    private BookslotNewBookingNotifier notifier;

    @BeforeEach
    void setUp() {
        lenient().when(reservationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        notifier = new BookslotNewBookingNotifier(
                emailService,
                emailTemplateService,
                i18nService,
                userRepository,
                reservationRepository,
                pushSender,
                oauthProperties);
    }

    @Test
    void notifyOwner_sendsEmailToAdmin() throws Exception {
        stubOwner();
        stubEmailTemplate();
        when(pushSender.hasActiveSubscription("owner", "ws_1")).thenReturn(false);

        notifier.notifyOwner(workspace(), reservation());

        ArgumentCaptor<EmailRequest> cap = ArgumentCaptor.forClass(EmailRequest.class);
        verify(emailService).sendEmail(cap.capture());
        assertEquals("owner@example.com", cap.getValue().to());
        verify(emailTemplateService).generateNewBooking(
                eq("en"),
                eq("http://localhost:3000/admin/calendar?event=rsv_1&at=2026-12-01T10:00:00Z&filter=pending"),
                eq("Gel"),
                eq("01.12 10:00"),
                eq("Anna Nová"),
                eq("+420111222333"),
                eq(""),
                eq("Studio"),
                eq(List.of()));
    }

    @Test
    void notifyOwner_appendsOptionLabelToService() throws Exception {
        stubOwner();
        stubEmailTemplate();
        when(pushSender.hasActiveSubscription("owner", "ws_1")).thenReturn(false);

        notifier.notifyOwner(workspace(), reservation().setTreatmentSnapshot(
                new ReservationTreatmentSnapshot()
                        .setTitlesByLocale(Map.of("en", "Toning"))
                        .setOptionId("len3")
                        .setOptionLabelByLocale(Map.of("en", "3 lengths", "cs", "3 délka"))));

        verify(emailTemplateService).generateNewBooking(
                eq("en"),
                any(),
                eq("Toning · 3 lengths"),
                any(),
                eq("Anna Nová"),
                eq("+420111222333"),
                eq(""),
                eq("Studio"),
                eq(List.of()));
    }

    @Test
    void notifyOwner_passesTwoBookingAnswersToEmailTemplate() throws Exception {
        stubOwner();
        stubEmailTemplate();
        when(pushSender.hasActiveSubscription("owner", "ws_1")).thenReturn(false);
        BookingAnswer loc = new BookingAnswer()
                .setQuestionId("q_loc")
                .setPromptByLocale(Map.of("en", "Where?", "uk", "Де?"))
                .setAnswer("Studio A");
        BookingAnswer note = new BookingAnswer()
                .setQuestionId("q_note")
                .setPromptByLocale(Map.of("en", "Notes"))
                .setAnswer("Window light");

        notifier.notifyOwner(workspace(), reservation().setBookingAnswers(List.of(loc, note)));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<BookingAnswer>> answersCap = ArgumentCaptor.forClass(List.class);
        verify(emailTemplateService).generateNewBooking(
                eq("en"),
                any(),
                eq("Gel"),
                any(),
                eq("Anna Nová"),
                eq("+420111222333"),
                eq(""),
                eq("Studio"),
                answersCap.capture());
        assertEquals(2, answersCap.getValue().size());
        assertEquals(loc, answersCap.getValue().get(0));
        assertEquals(note, answersCap.getValue().get(1));
        ArgumentCaptor<EmailRequest> cap = ArgumentCaptor.forClass(EmailRequest.class);
        verify(emailService).sendEmail(cap.capture());
        assertTrue(cap.getValue().htmlContent().contains("ok"));
    }

    @Test
    void notifyOwner_neverSendsSmsOnReservation() throws Exception {
        stubOwnerWithPhone();
        stubEmailTemplate();
        stubSmsCopy();
        when(pushSender.hasActiveSubscription("owner", "ws_1")).thenReturn(false);

        notifier.notifyOwner(workspace(), reservation());

        verify(transactionalSmsService, never()).sendMessage(anyString(), anyString());
        verify(pushSender, never()).sendNewBooking(any(), any(), any(), any(), any());
    }

    @Test
    void notifyOwner_skipsWhenAlreadyNotified() throws Exception {
        BookslotReservation already = reservation().setAdminNotifiedAt(Instant.parse("2026-12-01T10:01:00Z"));

        notifier.notifyOwner(workspace(), already);

        verify(emailService, never()).sendEmail(any());
        verify(transactionalSmsService, never()).sendMessage(anyString(), anyString());
        verify(userRepository, never()).findById(any());
    }

    @Test
    void notifyOwner_setsAdminNotifiedAtAfterAttempt() throws Exception {
        stubOwner();
        stubEmailTemplate();
        when(pushSender.hasActiveSubscription("owner", "ws_1")).thenReturn(false);

        BookslotReservation reservation = reservation();
        notifier.notifyOwner(workspace(), reservation);

        assertTrue(reservation.getAdminNotifiedAt() != null);
        verify(reservationRepository).save(reservation);
    }

    @Test
    void notifyOwner_doesNotSetAdminNotifiedAtWhenOwnerMissing() throws Exception {
        when(userRepository.findById("owner")).thenReturn(Optional.empty());
        BookslotReservation reservation = reservation();

        notifier.notifyOwner(workspace(), reservation);

        assertNull(reservation.getAdminNotifiedAt());
        verify(reservationRepository, never()).save(any());
        verify(emailService, never()).sendEmail(any());
        verify(transactionalSmsService, never()).sendMessage(anyString(), anyString());
    }

    @Test
    void notifyOwner_localizesPushInAdminLocaleNotVisitorLocale() throws Exception {
        stubOwner();
        stubEmailTemplate();
        when(i18nService.translateWithFallback("newBooking.pushTitle", "en")).thenReturn("Congratulations, you have a new booking!");
        when(i18nService.translateWithFallback("newBooking.pushBody", "en")).thenReturn("Open the calendar to confirm the booking");
        when(pushSender.hasActiveSubscription("owner", "ws_1")).thenReturn(true);
        when(pushSender.sendNewBooking(any(), eq("ws_1"), any(), any(), any())).thenReturn(true);
        BookslotReservation reservation = reservation().setVisitorLocale("uk");

        notifier.notifyOwner(workspace(), reservation);

        verify(i18nService).translateWithFallback("newBooking.pushTitle", "en");
        verify(i18nService).translateWithFallback("newBooking.pushBody", "en");
        verify(i18nService, never()).translateWithFallback(anyString(), eq("uk"));
        verify(pushSender).sendNewBooking(
                eq("owner"),
                eq("ws_1"),
                eq("Congratulations, you have a new booking!"),
                eq("Open the calendar to confirm the booking"),
                any());
        verify(emailTemplateService).generateNewBooking(
                eq("en"),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any(),
                any());
    }

    @Test
    void notifyOwner_sendsPushWhenOwnerUserIdBlankIfWorkspaceUserExists() throws Exception {
        stubEmailTemplate();
        lenient().when(i18nService.translateWithFallback(eq("newBooking.pushTitle"), any())).thenReturn("title");
        lenient().when(i18nService.translateWithFallback(eq("newBooking.pushBody"), any())).thenReturn("body");
        User bound = owner(null).setLogin("denys.panasiuk2005").setEmail("denys@example.com")
                .setParameters(Map.of("workspaceId", "ws_1"));
        when(userRepository.findAll()).thenReturn(List.of(bound));
        when(pushSender.hasActiveSubscription(any(), eq("ws_1"))).thenReturn(true);
        when(pushSender.sendNewBooking(any(), eq("ws_1"), any(), any(), any())).thenReturn(true);
        BookslotWorkspace workspace = workspace().setOwnerUserId(null);

        notifier.notifyOwner(workspace, reservation());

        verify(pushSender).sendNewBooking(eq("denys.panasiuk2005"), eq("ws_1"), eq("title"), eq("body"), any());
        verify(emailService).sendEmail(any());
    }

    @Test
    void notifyOwner_emailsAllUsersWithMatchingWorkspaceId() throws Exception {
        stubOwner();
        stubEmailTemplate();
        when(pushSender.hasActiveSubscription("owner", "ws_1")).thenReturn(false);
        User staff = new User()
                .setLogin("staff")
                .setEmail("staff@example.com")
                .setLocale("en")
                .setZoneId("UTC")
                .setParameters(Map.of("workspaceId", "ws_1"));
        User otherWorkspace = new User()
                .setLogin("other")
                .setEmail("other@example.com")
                .setParameters(Map.of("workspaceId", "ws_other"));
        when(userRepository.findAll()).thenReturn(List.of(owner(null), staff, otherWorkspace));

        notifier.notifyOwner(workspace(), reservation());

        ArgumentCaptor<EmailRequest> cap = ArgumentCaptor.forClass(EmailRequest.class);
        verify(emailService, times(2)).sendEmail(cap.capture());
        assertEquals(
                List.of("owner@example.com", "staff@example.com"),
                cap.getAllValues().stream().map(EmailRequest::to).toList());
    }

    @Test
    void notifyOwner_emailsOwnerOnlyWhenNoOtherWorkspaceUsers() throws Exception {
        stubOwner();
        stubEmailTemplate();
        when(pushSender.hasActiveSubscription("owner", "ws_1")).thenReturn(false);
        when(userRepository.findAll()).thenReturn(List.of(
                new User()
                        .setLogin("other")
                        .setEmail("other@example.com")
                        .setParameters(Map.of("bookslotWorkspaceId", "ws_other"))));

        notifier.notifyOwner(workspace(), reservation());

        ArgumentCaptor<EmailRequest> cap = ArgumentCaptor.forClass(EmailRequest.class);
        verify(emailService, times(1)).sendEmail(cap.capture());
        assertEquals("owner@example.com", cap.getValue().to());
    }

    private void stubOwner() {
        when(userRepository.findById("owner")).thenReturn(Optional.of(owner(null)));
    }

    private void stubOwnerWithPhone() {
        when(userRepository.findById("owner")).thenReturn(Optional.of(owner("+420555010404")));
    }

    private void stubEmailTemplate() throws Exception {
        when(emailTemplateService.generateNewBooking(any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(new EmailContent("subj", "<html>ok</html>", "ok"));
    }

    private void stubSmsCopy() {
        lenient().when(i18nService.translateWithFallback(eq("newBooking.sms"), any()))
                .thenReturn("{service} {date} {time}. {link}");
        lenient().when(i18nService.translateWithFallback(eq("newBooking.pushTitle"), any())).thenReturn("title");
        lenient().when(i18nService.translateWithFallback(eq("newBooking.pushBody"), any())).thenReturn("body");
    }

    private static User owner(String phone) {
        return new User()
                .setLogin("owner")
                .setEmail("owner@example.com")
                .setLocale("en")
                .setZoneId("UTC")
                .setPhone(phone);
    }

    private static BookslotWorkspace workspace() {
        return new BookslotWorkspace()
                .setId("ws_1")
                .setOwnerUserId("owner")
                .setTitlesByLocale(Map.of("en", "Studio"));
    }

    private static BookslotReservation reservation() {
        return new BookslotReservation()
                .setId("rsv_1")
                .setWorkspaceId("ws_1")
                .setGuestGivenName("Anna")
                .setGuestFamilyName("Nová")
                .setGuestPhone("+420111222333")
                .setStartsAt(Instant.parse("2026-12-01T10:00:00Z"))
                .setTreatmentSnapshot(new ReservationTreatmentSnapshot()
                        .setTitlesByLocale(Map.of("en", "Gel")));
    }
}
