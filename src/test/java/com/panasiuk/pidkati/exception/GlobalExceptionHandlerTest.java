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

