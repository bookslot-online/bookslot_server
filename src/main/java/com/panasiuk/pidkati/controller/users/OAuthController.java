package com.panasiuk.pidkati.controller.users;

import com.panasiuk.pidkati.config.OAuthProperties;
import com.panasiuk.pidkati.exception.AuthLoginLockedException;
import com.panasiuk.pidkati.exception.MfaCredentialLockedException;
import com.panasiuk.pidkati.exception.MfaVerifyFailedException;
import com.panasiuk.pidkati.dto.mfa.MfaRequiredResponseDTO;
import com.panasiuk.pidkati.dto.users.AuthResponseDTO;
import com.panasiuk.pidkati.dto.users.OAuthProvidersResponseDTO;
import com.panasiuk.pidkati.dto.users.SanitizedUserDTO;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.security.jwt.JwtTokenService;
import com.panasiuk.pidkati.service.users.LoginAttemptThrottleService;
import com.panasiuk.pidkati.service.users.OAuthLoginService;
import com.panasiuk.pidkati.service.users.OAuthProviderAvailabilityService;
import com.panasiuk.pidkati.service.users.UserPasswordCredentials;
import com.panasiuk.pidkati.service.users.UserProfileCompletion;
import com.panasiuk.pidkati.service.users.oauth.OAuthProvider;
import com.panasiuk.pidkati.service.users.oauth.OAuthProviderClient;
import com.panasiuk.pidkati.service.users.oauth.AppleOAuthClient;
import com.panasiuk.pidkati.service.users.oauth.GoogleOAuthClient;
import com.panasiuk.pidkati.service.users.oauth.OAuthUserInfo;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.WebUtils;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Objects;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/auth/oauth")
@CrossOrigin(origins = "http://localhost:3000", allowCredentials = "true")
@Slf4j
@SuppressWarnings("null")
public class OAuthController {

    private static final String COOKIE_STATE = "oauth_state";
    private static final String COOKIE_NONCE = "oauth_nonce";
    private static final String COOKIE_NEXT = "oauth_next";
    private static final String COOKIE_TOKEN = "oauth_token";
    private static final String COOKIE_NEW_USER = "oauth_new_user";
    private static final String QUERY_TOKEN = "token";
    private static final String QUERY_NEW_USER = "newUser";
    private static final String QUERY_MFA = "mfa";
    private static final String QUERY_MFA_CHALLENGE = "mfaChallenge";
    private static final String QUERY_MFA_METHOD = "mfaMethod";
    private static final String QUERY_MFA_EMAIL_HINT = "mfaEmailHint";
    private static final String QUERY_MFA_PHONE_HINT = "mfaPhoneHint";
    private static final int COOKIE_TTL_SECONDS = 600;
    private static final int TOKEN_COOKIE_TTL_SECONDS = 180;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final OAuthProperties oauthProperties;
    private final OAuthLoginService oAuthLoginService;
    private final OAuthProviderAvailabilityService oauthProviderAvailabilityService;
    private final GoogleOAuthClient googleOAuthClient;
    private final AppleOAuthClient appleOAuthClient;
    private final JwtTokenService jwtTokenService;
    private final UserRepository userRepository;
    private final LoginAttemptThrottleService loginAttemptThrottleService;

    @GetMapping("/{provider}/start")
    public ResponseEntity<Void> startOAuth(
        @PathVariable String provider,
        @RequestParam(value = "next", required = false) String next,
        HttpServletRequest request
    ) {
        try {
            loginAttemptThrottleService.assertAllowed(request);
        } catch (AuthLoginLockedException e) {
            return redirectToLoginWithError(request, "login_locked", e.getRetryAfterSeconds());
        }
        OAuthProvider oauthProvider = OAuthProvider.fromId(provider);
        String sanitizedNext = sanitizeNext(next);
        String state = generateToken();
        String nonce = generateToken();

        String redirectUrl = buildAuthorizationUrl(oauthProvider, state, nonce);
        log.info("Starting OAuth flow for provider {}. Next: {}", oauthProvider.getId(), sanitizedNext);
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.SET_COOKIE, buildCookie(request, COOKIE_STATE, state, COOKIE_TTL_SECONDS, true).toString());
        headers.add(HttpHeaders.SET_COOKIE, buildCookie(request, COOKIE_NONCE, nonce, COOKIE_TTL_SECONDS, true).toString());
        headers.add(HttpHeaders.SET_COOKIE, buildCookie(request, COOKIE_NEXT, sanitizedNext, COOKIE_TTL_SECONDS, true).toString());
        headers.add(HttpHeaders.LOCATION, redirectUrl);
        return new ResponseEntity<>(headers, HttpStatus.FOUND);
    }

    @GetMapping("/providers")
    public ResponseEntity<OAuthProvidersResponseDTO> getProviders() {
        return ResponseEntity.ok(oauthProviderAvailabilityService.getProviders());
    }

    @RequestMapping(value = "/{provider}/callback", method = {RequestMethod.GET, RequestMethod.POST})
    public ResponseEntity<Void> handleCallback(
        @PathVariable String provider,
        @RequestParam Map<String, String> params,
        HttpServletRequest request
    ) {
        OAuthProvider oauthProvider;
        try {
            oauthProvider = OAuthProvider.fromId(provider);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }

        String error = params.get("error");
        if (error != null && !error.isBlank()) {
            loginAttemptThrottleService.recordFailure(request);
            return redirectToLogin(request);
        }

        String code = params.get("code");
        String state = params.get("state");
        String expectedState = readCookie(request, COOKIE_STATE);
        String nonce = readCookie(request, COOKIE_NONCE);
        String next = readCookie(request, COOKIE_NEXT);

        if (expectedState == null || !expectedState.equals(state)) {
            log.warn("OAuth state mismatch for provider {}. Expected {}, got {}", oauthProvider.getId(), expectedState, state);
            loginAttemptThrottleService.recordFailure(request);
            return redirectToLogin(request);
        }

        try {
            OAuthUserInfo userInfo = getProviderClient(oauthProvider)
                .exchangeCodeForUserInfo(code, getRedirectUri(oauthProvider), nonce);
            Object result = oAuthLoginService.login(userInfo, request);

            if (result instanceof MfaRequiredResponseDTO mfaRequired) {
                HttpHeaders headers = new HttpHeaders();
                headers.add(HttpHeaders.SET_COOKIE, clearCookie(request, COOKIE_STATE).toString());
                headers.add(HttpHeaders.SET_COOKIE, clearCookie(request, COOKIE_NONCE).toString());
                headers.add(HttpHeaders.SET_COOKIE, clearCookie(request, COOKIE_NEXT).toString());
                String redirectUrl = buildFrontendMfaUrl(next, mfaRequired);
                headers.add(HttpHeaders.LOCATION, redirectUrl);
                log.info("OAuth login requires MFA for provider {}. Redirecting to MFA.", oauthProvider.getId());
                return new ResponseEntity<>(headers, HttpStatus.FOUND);
            }

            AuthResponseDTO authResponse = (AuthResponseDTO) result;
            String token = authResponse.getAccessToken();
            boolean isNewUser = authResponse.isNewUser();
            String login = Objects.requireNonNull(jwtTokenService.getLogin(token), "login");
            User user = userRepository.findById(login)
                .orElseThrow(() -> new IllegalStateException("OAuth user not found"));
            boolean sessionReady = UserPasswordCredentials.isEnabled(user)
                && UserProfileCompletion.isComplete(user);

            HttpHeaders headers = new HttpHeaders();
            if (sessionReady) {
                headers.add(HttpHeaders.SET_COOKIE, buildCookie(request, COOKIE_TOKEN, token, TOKEN_COOKIE_TTL_SECONDS, true).toString());
            } else {
                headers.add(HttpHeaders.SET_COOKIE, clearCookie(request, COOKIE_TOKEN).toString());
            }
            if (isNewUser) {
                headers.add(HttpHeaders.SET_COOKIE, buildCookie(request, COOKIE_NEW_USER, "true", TOKEN_COOKIE_TTL_SECONDS, true).toString());
            }
            headers.add(HttpHeaders.SET_COOKIE, clearCookie(request, COOKIE_STATE).toString());
            headers.add(HttpHeaders.SET_COOKIE, clearCookie(request, COOKIE_NONCE).toString());
            headers.add(HttpHeaders.SET_COOKIE, clearCookie(request, COOKIE_NEXT).toString());

            String redirectUrl = buildFrontendCallbackUrl(request, next, token, isNewUser, !sessionReady);
            headers.add(HttpHeaders.LOCATION, redirectUrl);
            log.info("OAuth login succeeded for provider {}. Redirecting to frontend callback.", oauthProvider.getId());
            return new ResponseEntity<>(headers, HttpStatus.FOUND);
        } catch (AuthLoginLockedException e) {
            log.warn("OAuth login temporarily locked: retryAfterSeconds={}", e.getRetryAfterSeconds());
            return redirectToLoginWithError(request, "login_locked", e.getRetryAfterSeconds());
        } catch (MfaCredentialLockedException e) {
            log.warn("OAuth MFA login cooldown: retryAfterSeconds={}", e.getRetryAfterSeconds());
            return redirectToLoginWithError(request, "mfa_cooldown", e.getRetryAfterSeconds());
        } catch (MfaVerifyFailedException e) {
            if (e.getReason() == MfaVerifyFailedException.Reason.SUPPORT_UNLOCK_REQUIRED) {
                log.warn("OAuth MFA blocked until support unlock");
                return redirectToLoginWithError(request, "mfa_support_required", null);
            }
            log.error("OAuth MFA unexpected: {}", e.getReason(), e);
            loginAttemptThrottleService.recordFailure(request);
            return redirectToLogin(request);
        } catch (IllegalStateException e) {
            loginAttemptThrottleService.recordFailure(request);
            return redirectToLogin(request);
        } catch (Exception e) {
            log.error("OAuth callback failed for provider {}", oauthProvider, e);
            loginAttemptThrottleService.recordFailure(request);
            return redirectToLogin(request);
        }
    }

    @GetMapping("/session")
    public ResponseEntity<AuthResponseDTO> exchangeSession(HttpServletRequest request) {
        String token = readCookie(request, COOKIE_TOKEN);
        if (token == null || token.isBlank()) {
            HttpHeaders headers = new HttpHeaders();
            headers.add(HttpHeaders.SET_COOKIE, clearCookie(request, COOKIE_NEW_USER).toString());
            return new ResponseEntity<>(headers, HttpStatus.UNAUTHORIZED);
        }
        if (!jwtTokenService.isValid(token)) {
            HttpHeaders headers = new HttpHeaders();
            headers.add(HttpHeaders.SET_COOKIE, clearCookie(request, COOKIE_TOKEN).toString());
            headers.add(HttpHeaders.SET_COOKIE, clearCookie(request, COOKIE_NEW_USER).toString());
            return new ResponseEntity<>(headers, HttpStatus.UNAUTHORIZED);
        }

        String login = Objects.requireNonNull(jwtTokenService.getLogin(token), "login");
        Optional<User> userOpt = userRepository.findById(login);
        if (userOpt.isEmpty()) {
            HttpHeaders headers = new HttpHeaders();
            headers.add(HttpHeaders.SET_COOKIE, clearCookie(request, COOKIE_TOKEN).toString());
            headers.add(HttpHeaders.SET_COOKIE, clearCookie(request, COOKIE_NEW_USER).toString());
            return new ResponseEntity<>(headers, HttpStatus.UNAUTHORIZED);
        }

        boolean isNewUser = "true".equalsIgnoreCase(readCookie(request, COOKIE_NEW_USER));
        AuthResponseDTO response = new AuthResponseDTO()
            .setAccessToken(token)
            .setUser(SanitizedUserDTO.from(userOpt.get()))
            .setError(null)
            .setNewUser(isNewUser);
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.SET_COOKIE, clearCookie(request, COOKIE_TOKEN).toString());
        headers.add(HttpHeaders.SET_COOKIE, clearCookie(request, COOKIE_NEW_USER).toString());
        return new ResponseEntity<>(response, headers, HttpStatus.OK);
    }

    private OAuthProviderClient getProviderClient(OAuthProvider provider) {
        return provider == OAuthProvider.GOOGLE ? googleOAuthClient : appleOAuthClient;
    }

    private String getRedirectUri(OAuthProvider provider) {
        return provider == OAuthProvider.GOOGLE
            ? oauthProperties.getGoogle().getRedirectUri()
            : oauthProperties.getApple().getRedirectUri();
    }

    private ResponseEntity<Void> redirectToLogin(HttpServletRequest request) {
        return redirectToLoginWithError(request, "oauth", null);
    }

    private ResponseEntity<Void> redirectToLoginWithError(
        HttpServletRequest request,
        String errorCode,
        Long retryAfterSeconds
    ) {
        HttpHeaders headers = new HttpHeaders();
        StringBuilder loc = new StringBuilder(oauthProperties.getFrontendUrl())
            .append("/auth/login?error=")
            .append(urlEncode(errorCode));
        if (retryAfterSeconds != null) {
            loc.append("&retryAfterSeconds=").append(retryAfterSeconds);
        }
        headers.add(HttpHeaders.LOCATION, loc.toString());
        headers.add(HttpHeaders.SET_COOKIE, clearCookie(request, COOKIE_STATE).toString());
        headers.add(HttpHeaders.SET_COOKIE, clearCookie(request, COOKIE_NONCE).toString());
        headers.add(HttpHeaders.SET_COOKIE, clearCookie(request, COOKIE_NEXT).toString());
        return new ResponseEntity<>(headers, HttpStatus.FOUND);
    }

    private String buildAuthorizationUrl(OAuthProvider provider, String state, String nonce) {
        if (provider == OAuthProvider.GOOGLE) {
            return UriComponentsBuilder.fromUriString("https://accounts.google.com/o/oauth2/v2/auth")
                .queryParam("client_id", oauthProperties.getGoogle().getClientId())
                .queryParam("redirect_uri", oauthProperties.getGoogle().getRedirectUri())
                .queryParam("response_type", "code")
                .queryParam("scope", "openid email profile")
                .queryParam("state", state)
                .queryParam("nonce", nonce)
                .queryParam("prompt", "select_account")
                .build()
                .toUriString();
        }

        return UriComponentsBuilder.fromUriString("https://appleid.apple.com/auth/authorize")
            .queryParam("client_id", oauthProperties.getApple().getClientId())
            .queryParam("redirect_uri", oauthProperties.getApple().getRedirectUri())
            .queryParam("response_type", "code")
            .queryParam("response_mode", "form_post")
            .queryParam("scope", "name email")
            .queryParam("state", state)
            .queryParam("nonce", nonce)
            .build()
            .toUriString();
    }

    private String buildFrontendCallbackUrl(
            HttpServletRequest request,
            String next,
            String token,
            boolean isNewUser,
            boolean forceTokenInQuery) {
        String sanitizedNext = sanitizeNext(next);
        boolean allowTokenInQuery = shouldExposeTokenInQuery(request) || forceTokenInQuery;
        String baseUrl = oauthProperties.getFrontendUrl() + "/auth/oauth/callback?next=" + urlEncode(sanitizedNext);
        if (!allowTokenInQuery) {
            return baseUrl;
        }
        String url = baseUrl + "&" + QUERY_TOKEN + "=" + urlEncode(token);
        if (isNewUser) {
            url += "&" + QUERY_NEW_USER + "=true";
        }
        return url;
    }

    private String buildFrontendMfaUrl(String next, MfaRequiredResponseDTO mfa) {
        String sanitizedNext = sanitizeNext(next);
        String baseUrl = oauthProperties.getFrontendUrl() + "/auth/login";
        StringBuilder url = new StringBuilder(baseUrl)
            .append("?")
            .append(QUERY_MFA).append("=1")
            .append("&").append(QUERY_MFA_CHALLENGE).append("=").append(urlEncode(mfa.getChallengeId()))
            .append("&").append(QUERY_MFA_METHOD).append("=").append(urlEncode(mfa.getMethod().name()))
            .append("&next=").append(urlEncode(sanitizedNext));
        if (mfa.getEmailHint() != null && !mfa.getEmailHint().isBlank()) {
            url.append("&").append(QUERY_MFA_EMAIL_HINT).append("=").append(urlEncode(mfa.getEmailHint()));
        }
        if (mfa.getPhoneHint() != null && !mfa.getPhoneHint().isBlank()) {
            url.append("&").append(QUERY_MFA_PHONE_HINT).append("=").append(urlEncode(mfa.getPhoneHint()));
        }
        if (mfa.isNewUser()) {
            url.append("&").append(QUERY_NEW_USER).append("=true");
        }
        return url.toString();
    }

    private String sanitizeNext(String next) {
        if (next == null || next.isBlank()) {
            return "/";
        }
        if (!next.startsWith("/") || next.startsWith("//")) {
            return "/";
        }
        return next;
    }

    private boolean shouldExposeTokenInQuery(HttpServletRequest request) {
        if (request == null || request.isSecure()) {
            return false;
        }
        String frontendUrl = oauthProperties.getFrontendUrl();
        return frontendUrl != null && frontendUrl.startsWith("http://localhost");
    }

    private String generateToken() {
        byte[] bytes = new byte[24];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private ResponseCookie buildCookie(HttpServletRequest request, String name, String value, int maxAge, boolean httpOnly) {
        boolean secure = request.isSecure();
        String safeName = Objects.requireNonNull(name, "cookie name");
        String safeValue = Objects.requireNonNull(value, "cookie value");
        return ResponseCookie.from(safeName, urlEncode(safeValue))
            .httpOnly(httpOnly)
            .secure(secure)
            .sameSite("Lax")
            .path("/")
            .maxAge(maxAge)
            .build();
    }

    private ResponseCookie clearCookie(HttpServletRequest request, String name) {
        boolean secure = request.isSecure();
        String safeName = Objects.requireNonNull(name, "cookie name");
        return ResponseCookie.from(safeName, "")
            .httpOnly(true)
            .secure(secure)
            .sameSite("Lax")
            .path("/")
            .maxAge(0)
            .build();
    }

    private String readCookie(HttpServletRequest request, String name) {
        Objects.requireNonNull(request, "request");
        String safeName = Objects.requireNonNull(name, "cookie name");
        var cookie = WebUtils.getCookie(request, safeName);
        if (cookie == null) {
            return null;
        }
        return java.net.URLDecoder.decode(cookie.getValue(), StandardCharsets.UTF_8);
    }

    private String urlEncode(String value) {
        return URLEncoder.encode(Objects.requireNonNull(value, "value"), StandardCharsets.UTF_8);
    }
}
