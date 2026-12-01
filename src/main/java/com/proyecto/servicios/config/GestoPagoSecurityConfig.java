package com.proyecto.servicios.config;

import java.util.Set;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import com.proyecto.servicios.security.GestoPagoJwtFilter;
import com.proyecto.servicios.security.GestoPagoLimiteSolicitudes;
import com.proyecto.servicios.security.GestoPagoOrigenSolicitud;
import com.proyecto.servicios.security.GestoPagoProteccionSolicitudesFilter;
import com.proyecto.servicios.security.GestoPagoSecurityErrorWriter;
import com.proyecto.servicios.security.GestoPagoWebSession;
import com.proyecto.servicios.service.GestoPagoAuthService;
import com.proyecto.servicios.service.GestoPagoSesionService;

@Configuration
public class GestoPagoSecurityConfig {
    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            GestoPagoSesionService sesionService,
            GestoPagoAuthService authService,
            GestoPagoSecurityErrorWriter errorWriter,
            GestoPagoLimiteSolicitudes limites,
            GestoPagoOrigenSolicitud origen,
            GestoPagoWebSession webSession,
            CookieCsrfTokenRepository csrfRepository) throws Exception {
        var ipFilter = new GestoPagoProteccionSolicitudesFilter(limites, origen, errorWriter, false);
        ipFilter.setBeanName("gestoPagoLimiteIp");
        var accountFilter = new GestoPagoProteccionSolicitudesFilter(limites, origen, errorWriter, true);
        accountFilter.setBeanName("gestoPagoLimiteCuenta");
        return http
                .csrf(csrf -> csrf.csrfTokenRepository(csrfRepository)
                        .csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
                        .requireCsrfProtectionMatcher(request -> !Set.of("GET", "HEAD", "OPTIONS").contains(request.getMethod())
                                && (webSession.esWeb(request) || webSession.tieneCookie(request))))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(HttpMethod.POST, "/clientes", "/clientes/registro/disponibilidad",
                                "/clientes/registro/correo/solicitar", "/clientes/registro/correo/confirmar", "/auth/login", "/auth/totp/login",
                                "/auth/2fa/verificar", "/auth/2fa/reenviar", "/auth/refresh",
                                "/auth/sesion/reemplazar", "/auth/sesion/cancelar-reemplazo").permitAll()
                        .requestMatchers(HttpMethod.GET, "/auth/csrf", "/catalogos/paises", "/catalogos/codigos-postales/*", "/catalogos/nacionalidades",
                                "/catalogos/ocupaciones").permitAll()
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/v3/api-docs", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html",
                                "/actuator/health", "/error").permitAll()
                        .requestMatchers("/personas", "/personas/**", "/gestopago/productos/sincronizar").denyAll()
                        .anyRequest().authenticated())
                .exceptionHandling(exceptions -> exceptions
                        .authenticationEntryPoint((request, response, exception) ->
                                errorWriter.escribir(response, HttpStatus.UNAUTHORIZED,
                                        "Se requiere un token de acceso válido"))
                        .accessDeniedHandler((request, response, exception) ->
                                errorWriter.escribir(response, HttpStatus.FORBIDDEN,
                                        exception instanceof CsrfException
                                                ? "La protección de la solicitud debe renovarse" : "Acceso denegado",
                                        exception instanceof CsrfException
                                                ? "CSRF_INVALIDO" : "ACCESO_DENEGADO")))
                .headers(headers -> headers.referrerPolicy(policy -> policy.policy(
                        ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)))
                .addFilterBefore(
                        new GestoPagoJwtFilter(sesionService, authService, errorWriter),
                        UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(ipFilter, CsrfFilter.class)
                .addFilterAfter(accountFilter, GestoPagoJwtFilter.class)
                .build();
    }
}
