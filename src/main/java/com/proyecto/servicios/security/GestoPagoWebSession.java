package com.proyecto.servicios.security;

import java.time.Duration;
import java.time.Instant;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;
import com.proyecto.servicios.config.GestoPagoWebSessionProperties;
import com.proyecto.servicios.exception.GestoPagoCredencialesInvalidasException;
import com.proyecto.servicios.model.GenericResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoLoginResponse;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class GestoPagoWebSession {
    private final GestoPagoWebSessionProperties properties;

    public boolean esWeb(HttpServletRequest request) {
        return "WEB".equals(request.getHeader("X-GestoPago-Client"));
    }

    public boolean tieneCookie(HttpServletRequest request) {
        return WebUtils.getCookie(request, properties.refreshName()) != null;
    }

    public String refresh(HttpServletRequest request) {
        var cookie = WebUtils.getCookie(request, properties.refreshName());
        if (cookie == null || !cookie.getValue().matches("[A-Za-z0-9_-]{43}")) {
            throw new GestoPagoCredencialesInvalidasException();
        }
        return cookie.getValue();
    }

    public ResponseEntity<GenericResponse<GestoPagoLoginResponse>> respuesta(
            GestoPagoLoginResponse sesion, String mensaje, HttpServletRequest request) {
        var respuesta = ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL, "no-store");
        if (!esWeb(request) && !tieneCookie(request)) return respuesta.body(GenericResponse.exito(mensaje, sesion));
        respuesta.header(HttpHeaders.SET_COOKIE, cookie(sesion.refreshToken(),
                Duration.between(Instant.now(), sesion.refreshExpiraEn()).isNegative()
                        ? Duration.ZERO : Duration.between(Instant.now(), sesion.refreshExpiraEn())));
        return respuesta.body(GenericResponse.exito(mensaje, new GestoPagoLoginResponse(
                sesion.token(), sesion.expiraEn(), null, sesion.refreshExpiraEn())));
    }

    public String borrarCookie() {
        return cookie("", Duration.ZERO);
    }

    private String cookie(String valor, Duration edad) {
        return ResponseCookie.from(properties.refreshName(), valor).httpOnly(true).secure(properties.secure())
                .sameSite(properties.sameSite()).path("/").maxAge(edad).build().toString();
    }
}
