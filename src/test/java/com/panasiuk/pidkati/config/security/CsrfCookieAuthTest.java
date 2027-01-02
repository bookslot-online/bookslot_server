package com.panasiuk.pidkati.config.security;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        CsrfCookieAuthTest.ProbeController.class,
        CsrfCookieAuthTest.AuthProbeController.class,
        CsrfCookieAuthTest.WebhookProbeController.class
})
@Import({CsrfEnabledWebMvcTestConfig.class,
        CsrfCookieAuthTest.ProbeController.class,
        CsrfCookieAuthTest.AuthProbeController.class,
        CsrfCookieAuthTest.WebhookProbeController.class})
class CsrfCookieAuthTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @WithMockUser
    void putWithoutCsrfTokenIsForbidden() throws Exception {
        mockMvc.perform(put("/api/v1/csrf-probe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser
    void putAcceptsPlainXsrfCookieValueAsHeader() throws Exception {
        MvcResult get = mockMvc.perform(get("/api/v1/csrf-probe"))
                .andExpect(status().isOk())
                .andReturn();
        Cookie csrfCookie = get.getResponse().getCookie("XSRF-TOKEN");
        if (csrfCookie == null) {
            throw new AssertionError("XSRF-TOKEN cookie was not written on GET");
        }
        mockMvc.perform(put("/api/v1/csrf-probe")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
                        .cookie(csrfCookie)
                        .header("X-XSRF-TOKEN", csrfCookie.getValue()))
                .andExpect(status().isOk());
    }

    @Test
    void anonymousSessionIssuingPostsIgnoreCsrf() throws Exception {
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/email-verification/send").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/phone-verification/send").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/password-reset/request").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/oauth/google/callback").contentType(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/oauth/google/start"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/captcha").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/stripe/webhook").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk());
    }

    @RestController
    @RequestMapping("/api/v1/csrf-probe")
    static class ProbeController {
        @GetMapping
        public String get() {
            return "ok";
        }

        @PutMapping
        public String put() {
            return "ok";
        }
    }

    @RestController
    static class AuthProbeController {
        @PostMapping("/api/auth/login")
        public String login() {
            return "ok";
        }

        @PostMapping("/api/auth/register")
        public String register() {
            return "ok";
        }

        @PostMapping("/api/auth/email-verification/send")
        public String emailVerificationSend() {
            return "ok";
        }

        @PostMapping("/api/auth/phone-verification/send")
        public String phoneVerificationSend() {
            return "ok";
        }

        @PostMapping("/api/auth/password-reset/request")
        public String passwordResetRequest() {
            return "ok";
        }

        @PostMapping("/api/auth/oauth/google/callback")
        public String oauthCallback() {
            return "ok";
        }

        @PostMapping("/api/auth/oauth/google/start")
        public String oauthStart() {
            return "ok";
        }

        @PostMapping("/api/auth/captcha")
        public String captcha() {
            return "ok";
        }
    }

    @RestController
    @RequestMapping("/api/v1/stripe/webhook")
    static class WebhookProbeController {
        @PostMapping
        public String webhook() {
            return "ok";
        }
    }
}
