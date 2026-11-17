package com.panasiuk.pidkati.common.rest;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.web.client.RestTemplateAutoConfiguration;
import org.springframework.boot.autoconfigure.web.client.RestTemplateBuilderConfigurer;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.function.Function;

@Component
@RequiredArgsConstructor
public class SimpleRestTemplateFactory {

    private final RestTemplateBuilderConfigurer restTemplateBuilderConfigurer;
    private final RestTemplateAutoConfiguration configuration;

    public RestTemplate createRestTemplate(Function<RestTemplateBuilder, RestTemplateBuilder> builderEnhancer) {
        RestTemplateBuilder builder = configuration.restTemplateBuilder(restTemplateBuilderConfigurer);
        builder = builderEnhancer.apply(builder);

        return builder.build();
    }

}