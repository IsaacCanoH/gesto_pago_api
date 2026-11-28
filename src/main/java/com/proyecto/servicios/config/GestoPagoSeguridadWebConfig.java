package com.proyecto.servicios.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import com.proyecto.servicios.security.GestoPagoOrigenSolicitud;

@Configuration
@EnableConfigurationProperties({GestoPagoWebSessionProperties.class, GestoPagoLimitesProperties.class})
public class GestoPagoSeguridadWebConfig {
    @Bean
    public CookieCsrfTokenRepository gestoPagoCsrfRepository(GestoPagoWebSessionProperties properties) {
        var repository = new CookieCsrfTokenRepository();
        repository.setCookieName(properties.csrfName());
        repository.setHeaderName("X-CSRF-TOKEN");
        repository.setCookieCustomizer(cookie -> cookie.httpOnly(true).secure(properties.secure())
                .sameSite(properties.sameSite()).path("/"));
        return repository;
    }

    @Bean
    public GestoPagoOrigenSolicitud gestoPagoOrigenSolicitud(GestoPagoLimitesProperties properties) {
        return new GestoPagoOrigenSolicitud(properties);
    }
}
