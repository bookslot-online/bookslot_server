package com.panasiuk.pidkati.config.security;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

/**
 * WebMvc slice support with cookie CSRF matching production:
 * {@link CookieCsrfTokenRepository#withHttpOnlyFalse()},
 * {@link CsrfTokenRequestAttributeHandler} (plain cookie equals {@code X-XSRF-TOKEN}),
 * ignore anonymous session-issuing auth POSTs and Stripe webhook.
 */
@TestConfiguration
public class CsrfEnabledWebMvcTestConfig {

    @Bean
    public MongoMappingContext mongoMappingContext() {
        return new MongoMappingContext();
    }

    @Bean
    public SecurityFilterChain csrfCookieFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                        .ignoringRequestMatchers(PublicEndpointPolicy.CSRF_IGNORED_PATHS))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authz -> authz
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(PublicEndpointPolicy.ANONYMOUS_PATHS).permitAll()
                        .requestMatchers(PublicEndpointPolicy.CSRF_IGNORED_PATHS).permitAll()
                        .anyRequest().authenticated())
                .httpBasic(httpBasic -> httpBasic.disable())
                .formLogin(form -> form.disable());
        http.addFilterAfter(new CsrfCookieRequestFilter(), CsrfFilter.class);
        return http.build();
    }
}
