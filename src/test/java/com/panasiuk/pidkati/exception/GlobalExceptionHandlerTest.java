package com.panasiuk.pidkati.exception;

import com.panasiuk.pidkati.config.WebMvcSliceTestConfig;
import com.stripe.exception.StripeException;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;

import java.util.stream.Stream;

import static org.junit.jupiter.api.DynamicTest.dynamicTest;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = GlobalExceptionHandlerTest.TestController.class)
@Import({GlobalExceptionHandler.class, WebMvcSliceTestConfig.class, GlobalExceptionHandlerTest.TestController.class})
@WithMockUser
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    @org.springframework.web.bind.annotation.RestController
    static class TestController {
        @org.springframework.web.bind.annotation.GetMapping("/test/stripe")
        public void throwStripeException() throws StripeException {
            StripeException exception = org.mockito.Mockito.mock(StripeException.class);
            org.mockito.Mockito.when(exception.getMessage()).thenReturn("Stripe error");
            throw exception;
        }

        @org.springframework.web.bind.annotation.GetMapping("/test/runtime")
        public void throwRuntimeException() {
            throw new RuntimeException("Runtime error");
        }

        @org.springframework.web.bind.annotation.GetMapping("/test/runtime-stripe")
        public void throwRuntimeWithStripeCause() {
            StripeException stripeException = org.mockito.Mockito.mock(StripeException.class);
            org.mockito.Mockito.when(stripeException.getMessage()).thenReturn("Stripe error");
            throw new RuntimeException(stripeException);
        }

        @org.springframework.web.bind.annotation.GetMapping("/test/access-denied")
        public void throwAccessDeniedException() {
            throw new AccessDeniedException("Access denied");
        }

        @org.springframework.web.bind.annotation.GetMapping("/test/auth-credentials")
        public void throwAuthenticationCredentialsNotFoundException() {
            throw new AuthenticationCredentialsNotFoundException("Not authenticated");
        }

        @org.springframework.web.bind.annotation.GetMapping("/test/illegal-argument")
        public void throwIllegalArgumentException() {
            throw new IllegalArgumentException("Invalid argument");
        }

        @org.springframework.web.bind.annotation.GetMapping("/test/patron-exists")
        public void throwPatronExists() {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "patron_exists");
        }

        @org.springframework.web.bind.annotation.GetMapping("/test/upload-too-large")
        public void throwMaxUploadSizeExceededException() {
            throw new MaxUploadSizeExceededException(20L * 1024 * 1024);
        }

        @org.springframework.web.bind.annotation.GetMapping("/test/translation-policy")
        public void throwTranslationPolicyRequired() {
            throw new TranslationPolicyRequiredException();
        }

        @org.springframework.web.bind.annotation.GetMapping("/test/translation-failed")
        public void throwTranslationFailed() {
            throw new TranslationFailedException("TRANSLATION_FAILED: HTTP 429");
        }

        @org.springframework.web.bind.annotation.GetMapping("/test/captcha-required")
        public void throwCaptchaRequired() {
            throw new CaptchaRequiredException();
        }

        @org.springframework.web.bind.annotation.GetMapping("/test/captcha-failed")
        public void throwCaptchaFailed() {
            throw new CaptchaFailedException();
        }

        @org.springframework.web.bind.annotation.GetMapping("/test/auth-login-locked")
        public void throwAuthLoginLocked() {
            throw new AuthLoginLockedException(899);
        }

        @org.springframework.web.bind.annotation.GetMapping("/test/mfa-credential-locked")
        public void throwMfaCredentialLocked() {
            throw new MfaCredentialLockedException(12);
        }

        @org.springframework.web.bind.annotation.GetMapping("/test/phone-send-rate-limit")
        public void throwPhoneSendRateLimit() {
            throw new PhoneSendRateLimitException(3600);
        }

        @org.springframework.web.bind.annotation.GetMapping("/test/rate-limited")
        public void throwRateLimited() {
            throw new RateLimitedException(1800);
        }

        @org.springframework.web.bind.annotation.GetMapping("/test/mfa-verify-not-found")
        public void throwMfaVerifyNotFound() {
            throw new MfaVerifyFailedException(MfaVerifyFailedException.Reason.CHALLENGE_NOT_FOUND);
        }

        @org.springframework.web.bind.annotation.GetMapping("/test/mfa-verify-invalid")
        public void throwMfaVerifyInvalid() {
            throw new MfaVerifyFailedException(MfaVerifyFailedException.Reason.INVALID_CODE);
        }
    }

    @TestFactory
    Stream<DynamicTest> testHandleStripeException() {
        return Stream.of(
            dynamicTest("Handle StripeException", () -> {
                mockMvc.perform(get("/test/stripe"))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.errorCode").value("STRIPE_ERROR"))
                    .andExpect(jsonPath("$.message").exists());
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testHandleRuntimeException() {
        return Stream.of(
            dynamicTest("Handle generic RuntimeException", () -> {
                mockMvc.perform(get("/test/runtime"))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.errorCode").value("INTERNAL_ERROR"));
            }),
            dynamicTest("Handle RuntimeException with StripeException cause", () -> {
                mockMvc.perform(get("/test/runtime-stripe"))
                    .andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.errorCode").value("STRIPE_ERROR"));
            }),
            dynamicTest("Handle AccessDeniedException", () -> {
                mockMvc.perform(get("/test/access-denied"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.errorCode").value("AUTHENTICATION_ERROR"));
            }),
            dynamicTest("Handle AuthenticationCredentialsNotFoundException", () -> {
                mockMvc.perform(get("/test/auth-credentials"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.errorCode").value("AUTHENTICATION_ERROR"));
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testHandleMaxUploadSizeExceededException() {
        return Stream.of(
            dynamicTest("Handle MaxUploadSizeExceededException", () -> {
                mockMvc.perform(get("/test/upload-too-large"))
                    .andExpect(status().isPayloadTooLarge())
                    .andExpect(jsonPath("$.errorCode").value("FILE_TOO_LARGE"));
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testHandleResponseStatusException() {
        return Stream.of(
            dynamicTest("Keep 409 patron_exists instead of generic 500", () -> {
                mockMvc.perform(get("/test/patron-exists"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.message").value("patron_exists"))
                    .andExpect(jsonPath("$.errorCode").value("patron_exists"));
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testHandleTranslationExceptions() {
        return Stream.of(
            dynamicTest("Handle TranslationPolicyRequiredException as 409", () -> {
                mockMvc.perform(get("/test/translation-policy"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.errorCode").value("TRANSLATION_POLICY_REQUIRED"));
            }),
            dynamicTest("Handle TranslationFailedException as 502 not 500", () -> {
                mockMvc.perform(get("/test/translation-failed"))
                    .andExpect(status().isBadGateway())
                    .andExpect(jsonPath("$.errorCode").value("TRANSLATION_FAILED"));
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testHandleLoginCaptcha() {
        return Stream.of(
            dynamicTest("Captcha required is 401 CAPTCHA_REQUIRED with captchaRequired", () -> {
                mockMvc.perform(get("/test/captcha-required"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.errorCode").value("CAPTCHA_REQUIRED"))
                    .andExpect(jsonPath("$.captchaRequired").value(true));
            }),
            dynamicTest("Captcha failed is 401 CAPTCHA_FAILED with captchaRequired", () -> {
                mockMvc.perform(get("/test/captcha-failed"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.errorCode").value("CAPTCHA_FAILED"))
                    .andExpect(jsonPath("$.captchaRequired").value(true));
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testHandleAuthLocks() {
        return Stream.of(
            dynamicTest("Login lock is 429 AUTH_LOGIN_LOCKED with Retry-After", () -> {
                mockMvc.perform(get("/test/auth-login-locked"))
                    .andExpect(status().isTooManyRequests())
                    .andExpect(header().string("Retry-After", "899"))
                    .andExpect(jsonPath("$.errorCode").value("AUTH_LOGIN_LOCKED"))
                    .andExpect(jsonPath("$.retryAfterSeconds").value(899))
                    .andExpect(jsonPath("$.message").value("Too many login attempts. Try again later."));
            }),
            dynamicTest("MFA lock is 429 MFA_CREDENTIAL_LOCKED with Retry-After", () -> {
                mockMvc.perform(get("/test/mfa-credential-locked"))
                    .andExpect(status().isTooManyRequests())
                    .andExpect(header().string("Retry-After", "12"))
                    .andExpect(jsonPath("$.errorCode").value("MFA_CREDENTIAL_LOCKED"))
                    .andExpect(jsonPath("$.retryAfterSeconds").value(12));
            }),
            dynamicTest("Phone send rate limit is 429 PHONE_SEND_RATE_LIMIT with Retry-After", () -> {
                mockMvc.perform(get("/test/phone-send-rate-limit"))
                    .andExpect(status().isTooManyRequests())
                    .andExpect(header().string("Retry-After", "3600"))
                    .andExpect(jsonPath("$.errorCode").value("PHONE_SEND_RATE_LIMIT"))
                    .andExpect(jsonPath("$.retryAfterSeconds").value(3600));
            }),
            dynamicTest("Hourly limiter is 429 RATE_LIMITED with Retry-After", () -> {
                mockMvc.perform(get("/test/rate-limited"))
                    .andExpect(status().isTooManyRequests())
                    .andExpect(header().string("Retry-After", "1800"))
                    .andExpect(jsonPath("$.errorCode").value("RATE_LIMITED"))
                    .andExpect(jsonPath("$.retryAfterSeconds").value(1800));
            }),
            dynamicTest("MFA verify missing and invalid share one error", () -> {
                mockMvc.perform(get("/test/mfa-verify-not-found"))
                    .andExpect(jsonPath("$.error").value("MFA_VERIFY_FAILED"));
                mockMvc.perform(get("/test/mfa-verify-invalid"))
                    .andExpect(jsonPath("$.error").value("MFA_VERIFY_FAILED"));
            })
        );
    }

    @TestFactory
    Stream<DynamicTest> testHandleIllegalArgumentException() {
        return Stream.of(
            dynamicTest("Handle IllegalArgumentException", () -> {
                mockMvc.perform(get("/test/illegal-argument"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("INVALID_REQUEST"))
                    .andExpect(jsonPath("$.message").value("Invalid argument"));
            })
        );
    }
}

