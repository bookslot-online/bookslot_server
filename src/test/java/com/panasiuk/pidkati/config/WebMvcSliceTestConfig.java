package com.panasiuk.pidkati.config;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.data.mongodb.core.mapping.MongoMappingContext;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Shared {@link TestConfiguration} for {@code @WebMvcTest} slices.
 *
 * <p>WebMvc slices exclude the application's own {@code SecurityConfig} (it is a
 * {@code @Configuration} filtered out by {@code WebMvcTypeExcludeFilter}) and MongoDB
 * autoconfiguration. That leaves two gaps that break context bootstrap / request execution:
 * <ol>
 *   <li>{@code @EnableMongoAuditing} (on {@link com.panasiuk.pidkati.Application}) registers
 *       {@code mongoAuditingHandler}, which needs a {@link MongoMappingContext} bean that the
 *       slice no longer provides.</li>
 *   <li>Spring Security's default filter chain (CSRF + authenticate all) replaces the
 *       application's {@code SecurityConfig}, so slice tests observe different status codes
 *       than production.</li>
 * </ol>
 * This class restores both: a lightweight {@link MongoMappingContext} and a filter chain that
 * mirrors the production authorization rules (CSRF disabled, {@code /api/auth/**} permit-all,
 * {@code /api/v1/**} authenticated, custom 401 entry point) <em>without</em> the JWT filter, so
 * tests can authenticate via {@code SecurityMockMvcRequestPostProcessors} / {@code @WithMockUser}.
 */
@TestConfiguration
public class WebMvcSliceTestConfig {

    @Bean
    public MongoMappingContext mongoMappingContext() {
        return new MongoMappingContext();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(authz -> authz
                    .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                    .requestMatchers("/api/auth/**").permitAll()
                    .requestMatchers("/api/log", "/actuator/health").permitAll()
                    .requestMatchers("/api/v1/stripe/webhook").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/shop/products", "/api/v1/shop/products/**").permitAll()
                    .requestMatchers(HttpMethod.GET, "/api/v1/shop/reviews", "/api/v1/shop/reviews/**").permitAll()
                    .requestMatchers("/api/v1/**").authenticated()
                    .anyRequest().authenticated())
            .httpBasic(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .exceptionHandling(e -> e.authenticationEntryPoint((req, res, ex) -> {
                res.setStatus(401);
                res.setContentType("application/json");
                res.getWriter().write("{\"error\":\"unauthorized\"}");
            }));
        return http.build();
    }
}
