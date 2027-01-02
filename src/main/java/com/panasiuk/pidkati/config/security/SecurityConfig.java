package com.panasiuk.pidkati.config.security;

import com.panasiuk.pidkati.controller.bookslot.calendar.CaldavFilter;
import com.panasiuk.pidkati.security.jwt.JwtAuthenticationFilter;
import com.panasiuk.pidkati.security.mfa.MfaRequiredForSalonAdminFilter;
import com.panasiuk.pidkati.security.ratelimit.AuthAbuseFilter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.InvalidCsrfTokenException;
import org.springframework.security.web.csrf.MissingCsrfTokenException;
import org.springframework.web.cors.*;
import lombok.extern.slf4j.Slf4j;

import java.util.Arrays;

@Slf4j
@Configuration
@Profile("!test")
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final AuthAbuseFilter authAbuseFilter;
    private final MfaRequiredForSalonAdminFilter mfaRequiredForSalonAdminFilter;
    private final CaldavFilter caldavFilter;

    @Autowired
    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter,
            AuthAbuseFilter authAbuseFilter,
            MfaRequiredForSalonAdminFilter mfaRequiredForSalonAdminFilter,
            @Lazy CaldavFilter caldavFilter) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.authAbuseFilter = authAbuseFilter;
        this.mfaRequiredForSalonAdminFilter = mfaRequiredForSalonAdminFilter;
        this.caldavFilter = caldavFilter;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf
                        .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                        .ignoringRequestMatchers(PublicEndpointPolicy.CSRF_IGNORED_PATHS))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authz -> authz
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(PublicEndpointPolicy.ANONYMOUS_PATHS).permitAll()
                        .requestMatchers(HttpMethod.GET, PublicEndpointPolicy.GET_PUBLIC_PATHS).permitAll()
                        .requestMatchers(HttpMethod.POST, PublicEndpointPolicy.POST_PUBLIC_PATHS).permitAll()
                        .requestMatchers("/api/v1/**").authenticated()
                        .anyRequest().authenticated()
                )
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, res, ex) -> {
                            res.setStatus(401);
                            res.setContentType("application/json");
                            res.getWriter().write("{\"error\":\"unauthorized\"}");
                        })
                        .accessDeniedHandler((req, res, ex) -> {
                            boolean csrf = ex instanceof InvalidCsrfTokenException
                                    || ex instanceof MissingCsrfTokenException;
                            log.warn(
                                    "Access denied {} {} csrf={} — {}",
                                    req.getMethod(),
                                    req.getRequestURI(),
                                    csrf,
                                    ex.getMessage()
                            );
                            res.setStatus(403);
                            res.setContentType("application/json");
                            res.getWriter().write(csrf
                                    ? "{\"errorCode\":\"CSRF_REJECTED\",\"message\":\"Forbidden\"}"
                                    : "{\"errorCode\":\"ACCESS_DENIED\",\"message\":\"Forbidden\"}");
                        }));

        // Register JWT first so it gets a Spring Security order; AuthAbuse can then run before it.
        http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        http.addFilterAfter(mfaRequiredForSalonAdminFilter, JwtAuthenticationFilter.class);
        http.addFilterBefore(authAbuseFilter, JwtAuthenticationFilter.class);
        http.addFilterAfter(caldavFilter, JwtAuthenticationFilter.class);
        http.addFilterAfter(new CsrfCookieRequestFilter(), CsrfFilter.class);
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allow-dev-tunnels:false}") boolean allowDevTunnels,
            @Value("${app.cors.include-localhost:true}") boolean includeLocalhost) {
        CorsConfiguration cfg = new CorsConfiguration();
        cfg.setAllowedOriginPatterns(BookslotCorsOrigins.patterns(allowDevTunnels, includeLocalhost));
        cfg.setAllowedMethods(Arrays.asList(
                "GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS", "HEAD", "PROPFIND", "REPORT"));
        cfg.setAllowedHeaders(BookslotCorsOrigins.allowedHeaders());
        cfg.setExposedHeaders(Arrays.asList("Authorization", "Content-Type", "Retry-After"));
        cfg.setAllowCredentials(true);
        cfg.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cfg);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}