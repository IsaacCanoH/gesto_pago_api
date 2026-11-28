package com.proyecto.servicios.config;

import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.fasterxml.jackson.core.StreamReadConstraints;

@Configuration
public class GestoPagoJsonSecurityConfig {
    @Bean
    public Jackson2ObjectMapperBuilderCustomizer gestoPagoJsonLimits() {
        return builder -> builder.postConfigurer(mapper -> mapper.getFactory().setStreamReadConstraints(
                StreamReadConstraints.builder().maxNestingDepth(32).maxStringLength(4096).maxNumberLength(32).build()));
    }
}
