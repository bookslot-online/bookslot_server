package com.panasiuk.pidkati.config.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = CsrfCookieAuthTest.ProbeController.class)
@Import({CsrfEnabledWebMvcTestConfig.class, CsrfCookieAuthTest.ProbeController.class})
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

    @RestController
    @RequestMapping("/api/v1/csrf-probe")
    static class ProbeController {
        @PutMapping
        public String put() {
            return "ok";
        }
    }
}
