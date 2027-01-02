package com.panasiuk.pidkati.controller.bookslot.calendar;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class CaldavFilterConfig {

    /**
     * Disable servlet-container registration of {@link CaldavFilter}.
     * Spring Boot would otherwise name it {@code caldavFilterRegistration} and
     * clash with this configuration class if it were named that way; the filter
     * is added only to the Spring Security chain.
     */
    @Bean
    public FilterRegistrationBean<CaldavFilter> disableCaldavServletFilter(CaldavFilter filter) {
        FilterRegistrationBean<CaldavFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }
}
