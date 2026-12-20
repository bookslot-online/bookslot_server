package com.panasiuk.pidkati.controller.users;

import com.panasiuk.pidkati.config.WebMvcSliceTestConfig;
import com.panasiuk.pidkati.config.OAuthProperties;
import com.panasiuk.pidkati.dto.users.OAuthProviderStatusDTO;
import com.panasiuk.pidkati.dto.users.OAuthProvidersResponseDTO;
import com.panasiuk.pidkati.model.users.User;
import com.panasiuk.pidkati.repository.users.UserRepository;
import com.panasiuk.pidkati.security.jwt.JwtTokenService;
import com.panasiuk.pidkati.service.users.LoginAttemptThrottleService;
import com.panasiuk.pidkati.service.users.OAuthLoginService;
import com.panasiuk.pidkati.service.users.OAuthProviderAvailabilityService;
import com.panasiuk.pidkati.service.users.oauth.AppleOAuthClient;
import com.panasiuk.pidkati.service.users.oauth.GoogleOAuthClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(OAuthController.class)
@Import(WebMvcSliceTestConfig.class)
class OAuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OAuthController oAuthController;

    @MockitoBean
    private OAuthProperties oauthProperties;

    @MockitoBean
    private OAuthLoginService oAuthLoginService;

    @MockitoBean
    private OAuthProviderAvailabilityService oauthProviderAvailabilityService;

    @MockitoBean
    private GoogleOAuthClient googleOAuthClient;

    @MockitoBean
    private AppleOAuthClient appleOAuthClient;

    @MockitoBean
    private JwtTokenService jwtTokenService;

    @MockitoBean
    private UserRepository userRepository;

    @MockitoBean
    private LoginAttemptThrottleService loginAttemptThrottleService;

    @Test
    void shouldReturnProvidersAvailability() throws Exception {
        OAuthProvidersResponseDTO response = new OAuthProvidersResponseDTO()
            .setProviders(List.of(
                new OAuthProviderStatusDTO().setId("google").setEnabled(true),
                new OAuthProviderStatusDTO().setId("apple").setEnabled(false)
            ));
        when(oauthProviderAvailabilityService.getProviders()).thenReturn(response);

        mockMvc.perform(get("/api/auth/oauth/providers"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.providers[0].id").value("google"))
            .andExpect(jsonPath("$.providers[0].enabled").value(true))
            .andExpect(jsonPath("$.providers[1].id").value("apple"))
            .andExpect(jsonPath("$.providers[1].enabled").value(false));
    }

    @Test
    void exchangeSessionDoesNotReturnAccessTokenInJson() throws Exception {
        User user = new User();
        user.setLogin("john.doe");
        user.setEmail("john@example.com");
        user.setFirstName("John");
        user.setLastName("Doe");
        user.setRoles(List.of("USER"));
        user.setActive(true);
        when(jwtTokenService.isValid("oauth-jwt")).thenReturn(true);
        when(jwtTokenService.getLogin("oauth-jwt")).thenReturn("john.doe");
        when(userRepository.findById("john.doe")).thenReturn(Optional.of(user));

        mockMvc.perform(get("/api/auth/oauth/session")
                .cookie(new Cookie("oauth_token", "oauth-jwt")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.login").value("john.doe"))
            .andExpect(jsonPath("$.accessToken").doesNotExist());
    }

    @Test
    void frontendCallbackUrlNeverPutsJwtInQuery() {
        when(oauthProperties.getFrontendUrl()).thenReturn("http://localhost:3000");
        String url = oAuthController.buildFrontendCallbackUrl("/dash");
        assertFalse(url.contains("token="));
        assertFalse(url.contains("token"));
    }
}
