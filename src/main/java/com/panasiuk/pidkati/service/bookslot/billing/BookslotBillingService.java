package com.panasiuk.pidkati.service.bookslot.billing;

import com.panasiuk.pidkati.config.bookslot.BookslotBillingProperties;
import com.panasiuk.pidkati.dto.bookslot.BookslotBillingDto;
import com.panasiuk.pidkati.model.bookslot.BookslotClaimStatus;
import com.panasiuk.pidkati.model.bookslot.BookslotSubscription;
import com.panasiuk.pidkati.model.bookslot.BookslotWorkspace;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.bookslot.BookslotSubscriptionRepository;
import com.panasiuk.pidkati.repository.bookslot.BookslotWorkspaceRepository;
import com.panasiuk.pidkati.service.bookslot.BookslotCurrency;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Service
public class BookslotBillingService {

    private static final String COMPED_WORKSPACE_ID = "ws_oksananails";
    private static final String COMPED_HOST_VELVET = "velvetnails";
    private static final String COMPED_HOST_OKSANA = "oksananails";

    private final BookslotSubscriptionRepository subscriptionRepository;
    private final BookslotWorkspaceRepository workspaceRepository;
    private final BookslotBillingProperties properties;
    private final Clock clock;
    private final BookslotBillingCheckoutPort checkoutPort;

    @Autowired
    public BookslotBillingService(
            BookslotSubscriptionRepository subscriptionRepository,
            BookslotWorkspaceRepository workspaceRepository,
            BookslotBillingProperties properties,
            ObjectProvider<BookslotBillingCheckoutPort> checkoutPort) {
        this(subscriptionRepository, workspaceRepository, properties, Clock.systemUTC(),
                checkoutPort == null ? null : checkoutPort.getIfAvailable());
    }

    public BookslotBillingService(
            BookslotSubscriptionRepository subscriptionRepository,
            BookslotWorkspaceRepository workspaceRepository,
            BookslotBillingProperties properties) {
        this(subscriptionRepository, workspaceRepository, properties, Clock.systemUTC(), null);
    }

    public BookslotBillingService(
            BookslotSubscriptionRepository subscriptionRepository,
            BookslotWorkspaceRepository workspaceRepository,
            BookslotBillingProperties properties,
            Clock clock) {
        this(subscriptionRepository, workspaceRepository, properties, clock, null);
    }

    public BookslotBillingService(
            BookslotSubscriptionRepository subscriptionRepository,
            BookslotWorkspaceRepository workspaceRepository,
            BookslotBillingProperties properties,
            Clock clock,
            BookslotBillingCheckoutPort checkoutPort) {
        this.subscriptionRepository = subscriptionRepository;
        this.workspaceRepository = workspaceRepository;
        this.properties = properties;
        this.clock = clock;
        this.checkoutPort = checkoutPort;
    }

    public BookslotBillingDto getOrCreateForWorkspace(String workspaceId) {
        BookslotWorkspace workspace = requireWorkspace(workspaceId);
        BookslotSubscription subscription = subscriptionRepository.findByWorkspaceId(workspaceId).orElse(null);
        if (subscription == null) {
            if (!workspace.isPublished() || !BookslotClaimStatus.mayStartTrial(workspace.getClaimStatus())) {
                return toDto(workspace, null);
            }
            subscription = insertForPublished(workspace);
        }
        return toDto(workspace, subscription);
    }

    public void startTrialIfAbsent(BookslotWorkspace workspace) {
        if (workspace == null || workspace.getId() == null || workspace.getId().isBlank()) {
            return;
        }
        if (!workspace.isPublished()) {
            return;
        }
        if (!BookslotClaimStatus.mayStartTrial(workspace.getClaimStatus())) {
            return;
        }
        if (subscriptionRepository.findByWorkspaceId(workspace.getId()).isPresent()) {
            return;
        }
        insertForPublished(workspace);
    }

    public boolean bookingsEnabled(String workspaceId) {
        return getOrCreateForWorkspace(workspaceId).isBookingsEnabled();
    }

    public boolean isCompedWorkspace(String id, String hostLabel) {
        if (COMPED_WORKSPACE_ID.equals(id)) {
            return true;
        }
        return COMPED_HOST_VELVET.equals(hostLabel) || COMPED_HOST_OKSANA.equals(hostLabel);
    }

    private boolean isComplimentaryAccess(BookslotWorkspace workspace) {
        if (!properties.isPaymentsEnabled()) {
            return true;
        }
        return isCompedWorkspace(workspace.getId(), workspace.getHostLabel());
    }

    public String getPriceIdForWorkspace(BookslotWorkspace workspace) {
        String currency = BookslotCurrency.sanitizeOrDefault(workspace == null ? null : workspace.getDefaultCurrency());
        return priceIdFor(currency);
    }

    public String createCheckout(User user, String successUrl, String cancelUrl) {
        return createCheckout(user, workspaceIdFromUser(user), successUrl, cancelUrl);
    }

    public String createCheckout(User user, String workspaceId, String successUrl, String cancelUrl) {
        if (!properties.isPaymentsEnabled()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "payments_not_enabled");
        }
        BookslotWorkspace workspace = requireWorkspace(workspaceId);
        if (isComplimentaryAccess(workspace)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "comped_workspace");
        }
        BookslotSubscription subscription = subscriptionRepository.findByWorkspaceId(workspace.getId()).orElse(null);
        if (subscription != null && subscription.getStatus() == BookslotBillingStatus.COMPED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "comped_workspace");
        }
        requireAllowedReturnUrl(successUrl);
        requireAllowedReturnUrl(cancelUrl);
        String priceId = getPriceIdForWorkspace(workspace);
        if (priceId == null || priceId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "checkout_not_configured");
        }
        BookslotBillingCheckoutPort.CheckoutSession session = checkoutPort.createSubscriptionCheckout(
                workspace.getId(),
                customerEmail(user),
                priceId,
                successUrl,
                cancelUrl,
                subscription == null ? null : subscription.getStripeCustomerId());
        persistCheckoutIdentifiers(workspace.getId(), subscription, session);
        return session == null ? null : session.sessionUrl();
    }

    public String createPortal(User user, String returnUrl) {
        return createPortal(user, workspaceIdFromUser(user), returnUrl);
    }

    public String createPortal(User user, String workspaceId, String returnUrl) {
        if (!properties.isPaymentsEnabled()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "payments_not_enabled");
        }
        BookslotWorkspace workspace = requireWorkspace(workspaceId);
        requireAllowedReturnUrl(returnUrl);
        BookslotSubscription subscription = subscriptionRepository.findByWorkspaceId(workspace.getId()).orElse(null);
        String customerId = subscription == null ? null : subscription.getStripeCustomerId();
        if (customerId == null || customerId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "customer_missing");
        }
        return checkoutPort.createPortal(customerId, returnUrl);
    }

    public BookslotBillingDto applyFromStripe(
            String workspaceId,
            BookslotBillingStatus status,
            Instant currentPeriodEnd,
            Boolean cancelAtPeriodEnd,
            String stripeCustomerId,
            String stripeSubscriptionId) {
        return applyFromStripe(
                workspaceId,
                status,
                currentPeriodEnd,
                cancelAtPeriodEnd,
                stripeCustomerId,
                stripeSubscriptionId,
                null);
    }

    public BookslotBillingDto applyFromStripe(
            String workspaceId,
            BookslotBillingStatus status,
            Instant currentPeriodEnd,
            Boolean cancelAtPeriodEnd,
            String stripeCustomerId,
            String stripeSubscriptionId,
            String stripeCheckoutSessionId) {
        String resolvedWorkspaceId = resolveWorkspaceId(
                workspaceId, stripeSubscriptionId, stripeCustomerId, stripeCheckoutSessionId);
        if (resolvedWorkspaceId == null) {
            return null;
        }
        BookslotWorkspace workspace = workspaceRepository.findById(resolvedWorkspaceId).orElse(null);
        if (workspace == null) {
            return null;
        }
        BookslotSubscription subscription = subscriptionRepository.findByWorkspaceId(resolvedWorkspaceId)
                .orElseGet(() -> new BookslotSubscription().setWorkspaceId(resolvedWorkspaceId));
        if (subscription.getStatus() == BookslotBillingStatus.COMPED
                || isCompedWorkspace(workspace.getId(), workspace.getHostLabel())) {
            return toDto(workspace, subscription);
        }
        if (status != null) {
            subscription.setStatus(status);
            Instant now = Instant.now(clock);
            if (status == BookslotBillingStatus.PAST_DUE && subscription.getPastDueSince() == null) {
                subscription.setPastDueSince(now);
            }
            if (status == BookslotBillingStatus.ACTIVE) {
                subscription.setPastDueSince(null);
            }
        }
        if (currentPeriodEnd != null) {
            subscription.setCurrentPeriodEnd(currentPeriodEnd);
        }
        if (cancelAtPeriodEnd != null) {
            subscription.setCancelAtPeriodEnd(cancelAtPeriodEnd);
        }
        if (stripeCustomerId != null && !stripeCustomerId.isBlank()
                && !ownedByOtherWorkspace(subscriptionRepository.findByStripeCustomerId(stripeCustomerId),
                resolvedWorkspaceId)) {
            subscription.setStripeCustomerId(stripeCustomerId);
        }
        if (stripeSubscriptionId != null && !stripeSubscriptionId.isBlank()
                && !ownedByOtherWorkspace(subscriptionRepository.findByStripeSubscriptionId(stripeSubscriptionId),
                resolvedWorkspaceId)) {
            subscription.setStripeSubscriptionId(stripeSubscriptionId);
        }
        return toDto(workspace, subscriptionRepository.save(subscription));
    }

    /**
     * Resolves tenant from unique Stripe ids only. {@code workspaceId} from metadata or clients is ignored.
     */
    public String resolveWorkspaceId(String workspaceId, String stripeSubscriptionId, String stripeCustomerId) {
        return resolveWorkspaceId(workspaceId, stripeSubscriptionId, stripeCustomerId, null);
    }

    public String resolveWorkspaceId(
            String workspaceId,
            String stripeSubscriptionId,
            String stripeCustomerId,
            String stripeCheckoutSessionId) {
        if (stripeCustomerId != null && !stripeCustomerId.isBlank()) {
            String found = subscriptionRepository.findByStripeCustomerId(stripeCustomerId)
                    .map(BookslotSubscription::getWorkspaceId)
                    .orElse(null);
            if (found != null && !found.isBlank()) {
                return found;
            }
        }
        if (stripeSubscriptionId != null && !stripeSubscriptionId.isBlank()) {
            String found = subscriptionRepository.findByStripeSubscriptionId(stripeSubscriptionId)
                    .map(BookslotSubscription::getWorkspaceId)
                    .orElse(null);
            if (found != null && !found.isBlank()) {
                return found;
            }
        }
        if (stripeCheckoutSessionId != null && !stripeCheckoutSessionId.isBlank()) {
            return subscriptionRepository.findByStripeCheckoutSessionId(stripeCheckoutSessionId)
                    .map(BookslotSubscription::getWorkspaceId)
                    .orElse(null);
        }
        return null;
    }

    private static boolean ownedByOtherWorkspace(
            Optional<BookslotSubscription> existing, String workspaceId) {
        return existing
                .map(BookslotSubscription::getWorkspaceId)
                .filter(id -> id != null && !id.isBlank() && !id.equals(workspaceId))
                .isPresent();
    }

    private void persistCheckoutIdentifiers(
            String workspaceId,
            BookslotSubscription subscription,
            BookslotBillingCheckoutPort.CheckoutSession session) {
        if (session == null) {
            return;
        }
        BookslotSubscription row = subscription != null
                ? subscription
                : new BookslotSubscription().setWorkspaceId(workspaceId);
        boolean dirty = false;
        if (session.customerId() != null && !session.customerId().isBlank()
                && !ownedByOtherWorkspace(subscriptionRepository.findByStripeCustomerId(session.customerId()),
                workspaceId)) {
            row.setStripeCustomerId(session.customerId());
            dirty = true;
        }
        if (session.sessionId() != null && !session.sessionId().isBlank()) {
            row.setStripeCheckoutSessionId(session.sessionId());
            dirty = true;
        }
        if (session.subscriptionId() != null && !session.subscriptionId().isBlank()
                && !ownedByOtherWorkspace(subscriptionRepository.findByStripeSubscriptionId(session.subscriptionId()),
                workspaceId)) {
            row.setStripeSubscriptionId(session.subscriptionId());
            dirty = true;
        }
        if (dirty) {
            subscriptionRepository.save(row);
        }
    }

    private BookslotWorkspace requireWorkspace(String workspaceId) {
        if (workspaceId == null || workspaceId.isBlank()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found");
        }
        String key = workspaceId.trim();
        return workspaceRepository.findById(key)
                .or(() -> workspaceRepository.findByHostLabel(key))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "workspace_not_found"));
    }

    private String workspaceIdFromUser(User user) {
        if (user == null || user.getParameters() == null) {
            return null;
        }
        Object v = user.getParameters().get("workspaceId");
        if (v == null) {
            v = user.getParameters().get("bookslotWorkspaceId");
        }
        return v == null ? null : String.valueOf(v).trim();
    }

    private static String customerEmail(User user) {
        if (user == null) {
            return null;
        }
        if (user.getEmail() != null && !user.getEmail().isBlank()) {
            return user.getEmail().trim();
        }
        return user.getLogin();
    }

    private static void requireAllowedReturnUrl(String raw) {
        if (!isAllowedReturnUrl(raw)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "return_url_invalid");
        }
    }

    static boolean isAllowedReturnUrl(String raw) {
        if (raw == null || raw.isBlank()) {
            return false;
        }
        URI uri;
        try {
            uri = URI.create(raw.trim());
        } catch (IllegalArgumentException ex) {
            return false;
        }
        String scheme = uri.getScheme();
        String host = uri.getHost();
        if (scheme == null || host == null) {
            return false;
        }
        host = host.toLowerCase(Locale.ROOT);
        if ("http".equalsIgnoreCase(scheme)) {
            return "localhost".equals(host) || "127.0.0.1".equals(host) || host.endsWith(".localhost");
        }
        if ("https".equalsIgnoreCase(scheme)) {
            return "bookslot.online".equals(host)
                    || (host.endsWith(".bookslot.online") && host.length() > ".bookslot.online".length());
        }
        return false;
    }

    private BookslotSubscription insertForPublished(BookslotWorkspace workspace) {
        Instant now = Instant.now(clock);
        BookslotSubscription subscription = new BookslotSubscription().setWorkspaceId(workspace.getId());
        if (isComplimentaryAccess(workspace)) {
            subscription.setStatus(BookslotBillingStatus.COMPED);
        } else {
            subscription.setStatus(BookslotBillingStatus.TRIAL)
                    .setTrialEndsAt(now.plus(Duration.ofDays(BookslotBillingAccess.TRIAL_DAYS)));
        }
        return subscriptionRepository.save(subscription);
    }

    private BookslotBillingDto toDto(BookslotWorkspace workspace, BookslotSubscription subscription) {
        BookslotBillingStatus stored = subscription == null || subscription.getStatus() == null
                ? BookslotBillingStatus.NONE
                : subscription.getStatus();
        Instant trialEndsAt = subscription == null ? null : subscription.getTrialEndsAt();
        Instant pastDueSince = subscription == null ? null : subscription.getPastDueSince();
        boolean cancelAtPeriodEnd = subscription != null && subscription.isCancelAtPeriodEnd();
        Instant currentPeriodEnd = subscription == null ? null : subscription.getCurrentPeriodEnd();
        Instant now = Instant.now(clock);
        String currency = BookslotCurrency.sanitizeOrDefault(workspace.getDefaultCurrency());
        String priceId = priceIdFor(currency);
        boolean checkoutConfigured = priceId != null && !priceId.isBlank();
        BookslotBillingAccess.Policy policy = new BookslotBillingAccess.Policy(
                stored, trialEndsAt, pastDueSince, cancelAtPeriodEnd, currentPeriodEnd);
        boolean paymentsEnabled = properties.isPaymentsEnabled();
        BookslotBillingStatus effective = BookslotBillingAccess.effectiveStatus(policy, now);
        boolean bookingsEnabled = BookslotBillingAccess.bookingsEnabled(policy, now);
        if (!paymentsEnabled && stored != BookslotBillingStatus.NONE && workspace.isPublished()) {
            effective = BookslotBillingStatus.COMPED;
            bookingsEnabled = true;
        }
        return new BookslotBillingDto()
                .setWorkspaceId(workspace.getId())
                .setStatus(effective)
                .setStoredStatus(stored)
                .setBookingsEnabled(bookingsEnabled)
                .setTrialEndsAt(trialEndsAt)
                .setCurrentPeriodEnd(subscription == null ? null : subscription.getCurrentPeriodEnd())
                .setCancelAtPeriodEnd(subscription != null && subscription.isCancelAtPeriodEnd())
                .setCheckoutConfigured(paymentsEnabled && checkoutConfigured)
                .setPriceLabel(paymentsEnabled && checkoutConfigured ? currency + " monthly" : null)
                .setPaymentsEnabled(paymentsEnabled);
    }

    private String priceIdFor(String currency) {
        Map<String, String> priceIds = properties.getPriceIds();
        if (priceIds == null) {
            return null;
        }
        return priceIds.get(currency);
    }
}
