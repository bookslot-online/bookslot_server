package com.panasiuk.pidkati.exception;

import com.panasiuk.pidkati.common.utils.ExceptionDiagnostics;
import com.panasiuk.pidkati.dto.users.AuthErrorResponseDTO;
import com.stripe.exception.StripeException;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.server.ResponseStatusException;
import jakarta.validation.ConstraintViolationException;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(MfaVerifyFailedException.class)
    public ResponseEntity<AuthErrorResponseDTO> handleMfaVerifyFailed(MfaVerifyFailedException e) {
        log.warn("MFA verify rejected: {} — {}", e.getErrorCode(), e.getMessage());
        AuthErrorResponseDTO body = new AuthErrorResponseDTO()
            .setError(e.getErrorCode())
            .setMessage(e.getMessage());
        return ResponseEntity.status(e.getHttpStatus()).body(body);
    }

    @ExceptionHandler(MfaCredentialLockedException.class)
    public ResponseEntity<ErrorResponse> handleMfaCredentialLocked(MfaCredentialLockedException e) {
        log.warn("MFA credential temporarily locked: retryAfterSeconds={}", e.getRetryAfterSeconds());
        ErrorResponse body = new ErrorResponse(
            e.getMessage(),
            "MFA_CREDENTIAL_LOCKED",
            e.getRetryAfterSeconds()
        );
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(body);
    }

    @ExceptionHandler(AuthLoginLockedException.class)
    public ResponseEntity<ErrorResponse> handleAuthLoginLocked(AuthLoginLockedException e) {
        log.warn("Login temporarily locked: retryAfterSeconds={}", e.getRetryAfterSeconds());
        ErrorResponse body = new ErrorResponse(
            e.getMessage(),
            "AUTH_LOGIN_LOCKED",
            e.getRetryAfterSeconds()
        );
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(body);
    }

    /**
     * Expected client/state errors (not internal bugs) — avoid logging at ERROR with full stack trace.
     */
    @ExceptionHandler(ResendCooldownException.class)
    public ResponseEntity<ErrorResponse> handleResendCooldown(ResendCooldownException e) {
        log.warn("Verification resend cooldown: retryAfterSeconds={}", e.getRetryAfterSeconds());
        ErrorResponse body = new ErrorResponse(
            e.getMessage(),
            "RESEND_COOLDOWN",
            e.getRetryAfterSeconds()
        );
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(body);
    }

    @ExceptionHandler(EmailSendRateLimitException.class)
    public ResponseEntity<ErrorResponse> handleEmailSendRateLimit(EmailSendRateLimitException e) {
        log.warn("Email send rate limit: retryAfterSeconds={}", e.getRetryAfterSeconds());
        ErrorResponse body = new ErrorResponse(
            e.getMessage(),
            "EMAIL_SEND_RATE_LIMIT",
            e.getRetryAfterSeconds()
        );
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).body(body);
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorResponse> handleIllegalStateException(IllegalStateException e) {
        if (e.getCause() != null) {
            log.warn(
                "Invalid state: {} — {}",
                e.getMessage(),
                ExceptionDiagnostics.rootCauseSummary(e)
            );
        } else {
            log.warn("Invalid state: {}", e.getMessage());
        }
        ErrorResponse body = new ErrorResponse(e.getMessage(), "ILLEGAL_STATE");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    @ExceptionHandler(StripeException.class)
    public ResponseEntity<ErrorResponse> handleStripeException(StripeException e) {
        log.error("Stripe API error occurred", e);
        ErrorResponse errorResponse = new ErrorResponse(
            "Payment service error. Please try again in a minute.",
            "STRIPE_ERROR"
        );
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> handleResponseStatusException(ResponseStatusException e) {
        String reason = e.getReason() != null && !e.getReason().isBlank()
                ? e.getReason()
                : e.getStatusCode().toString();
        log.warn("Request rejected: {} {}", e.getStatusCode(), reason);
        return ResponseEntity.status(e.getStatusCode()).body(new ErrorResponse(reason, reason));
    }

    @ExceptionHandler(TranslationPolicyRequiredException.class)
    public ResponseEntity<ErrorResponse> handleTranslationPolicyRequired(TranslationPolicyRequiredException e) {
        log.warn("Translation policy required: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ErrorResponse(e.getMessage(), TranslationPolicyRequiredException.ERROR_CODE));
    }

    @ExceptionHandler(TranslationFailedException.class)
    public ResponseEntity<ErrorResponse> handleTranslationFailed(TranslationFailedException e) {
        log.warn("Owner-copy translation failed: {}", e.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                .body(new ErrorResponse(e.getMessage(), TranslationFailedException.ERROR_CODE));
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ErrorResponse> handleRuntimeException(RuntimeException e) {
        // Check if it's a Stripe-related error
        if (e.getCause() instanceof StripeException) {
            return handleStripeException((StripeException) e.getCause());
        }
        
        // Check if it's an authentication/authorization error
        if (e instanceof AccessDeniedException || e instanceof AuthenticationCredentialsNotFoundException) {
            ErrorResponse errorResponse = new ErrorResponse(
                "Authentication required",
                "AUTHENTICATION_ERROR"
            );
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(errorResponse);
        }

        // For other runtime exceptions, log and return generic error
        log.error("Unexpected error occurred", e);
        ErrorResponse errorResponse = new ErrorResponse(
            "An error occurred. Please try again in a minute.",
            "INTERNAL_ERROR"
        );
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(errorResponse);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgumentException(IllegalArgumentException e) {
        log.warn("Invalid request: {}", e.getMessage());
        ErrorResponse errorResponse = new ErrorResponse(
            e.getMessage(),
            "INVALID_REQUEST"
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorResponse);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentNotValid(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
            .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
            .reduce((a, b) -> a + "; " + b)
            .orElse(e.getMessage());
        log.warn("Validation failed: {}", message);
        ErrorResponse errorResponse = new ErrorResponse(message, "INVALID_REQUEST");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorResponse);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(ConstraintViolationException e) {
        String message = e.getConstraintViolations().stream()
            .map(v -> v.getPropertyPath() + ": " + v.getMessage())
            .reduce((a, b) -> a + "; " + b)
            .orElse(e.getMessage());
        log.warn("Constraint violation: {}", message);
        ErrorResponse errorResponse = new ErrorResponse(message, "INVALID_REQUEST");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorResponse);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleMaxUploadSizeExceeded(MaxUploadSizeExceededException e) {
        log.warn("Upload too large: {}", e.getMessage());
        ErrorResponse errorResponse = new ErrorResponse(
            "File is too large (photos 20 MB, video 80 MB).",
            "FILE_TOO_LARGE"
        );
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(errorResponse);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleHttpMessageNotReadable(HttpMessageNotReadableException e) {
        log.warn("Malformed request body: {}", e.getMostSpecificCause().getMessage());
        ErrorResponse errorResponse = new ErrorResponse(
            "Malformed request body",
            "INVALID_REQUEST"
        );
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(errorResponse);
    }

    @Data
    public static class ErrorResponse {
        private String message;
        private String errorCode;
        /** Seconds until the client may retry (e.g. MFA credential lockout). */
        private Long retryAfterSeconds;

        public ErrorResponse(String message, String errorCode) {
            this.message = message;
            this.errorCode = errorCode;
        }

        public ErrorResponse(String message, String errorCode, long retryAfterSeconds) {
            this.message = message;
            this.errorCode = errorCode;
            this.retryAfterSeconds = retryAfterSeconds;
        }
    }
}

