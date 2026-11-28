package com.proyecto.servicios.controller;

import java.util.Map;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import com.proyecto.servicios.exception.GestoPagoCredencialesInvalidasException;
import com.proyecto.servicios.model.GenericResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoLoginRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoLoginResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoReemplazoSesionRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoReenviarCodigoRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoRefreshRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoVerificacionPendiente;
import com.proyecto.servicios.model.gestopago.GestoPagoVerificarCodigoRequest;
import com.proyecto.servicios.security.GestoPagoWebSession;
import com.proyecto.servicios.service.GestoPagoAuthService;
import com.proyecto.servicios.service.GestoPagoSesionService;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class GestoPagoAuthController {
    private final GestoPagoAuthService authService;
    private final GestoPagoSesionService sesionService;
    private final GestoPagoWebSession webSession;

    @GetMapping(path = "/auth/csrf", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericResponse<Map<String, String>>> csrf(HttpServletRequest request) {
        var token = (CsrfToken) request.getAttribute(
                CsrfToken.class.getName());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(GenericResponse.exito("Protección de solicitud preparada", Map.of("token", token.getToken())));
    }

    @GetMapping(path = "/auth/sesion", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericResponse<Map<String, Boolean>>> consultarSesion() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(GenericResponse.exito("Sesión activa", Map.of("activa", true)));
    }

    @PostMapping(path = "/auth/sesion/reemplazar", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericResponse<GestoPagoLoginResponse>> reemplazarSesion(
            @Valid @RequestBody GestoPagoReemplazoSesionRequest request, HttpServletRequest http) {
        return webSession.respuesta(sesionService.reemplazar(request.confirmacion()), "Sesión iniciada en este dispositivo", http);
    }

    @PostMapping(path = "/auth/sesion/cancelar-reemplazo", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericResponse<Void>> cancelarReemplazo(
            @Valid @RequestBody GestoPagoReemplazoSesionRequest request) {
        sesionService.cancelarReemplazo(request.confirmacion());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(GenericResponse.exito("Cambio de sesión cancelado", null));
    }

    @PostMapping(path = "/auth/refresh", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericResponse<GestoPagoLoginResponse>> renovarSesion(
            @RequestBody(required = false) GestoPagoRefreshRequest request, HttpServletRequest http) {
        String refresh;
        if (webSession.esWeb(http) || webSession.tieneCookie(http)) {
            refresh = webSession.refresh(http);
        } else {
            if (request == null || request.refreshToken() == null
                    || !request.refreshToken().matches("[A-Za-z0-9_-]{43}")) {
                throw new GestoPagoCredencialesInvalidasException();
            }
            refresh = request.refreshToken();
        }
        return webSession.respuesta(sesionService.renovar(refresh), "Sesión renovada correctamente", http);
    }

    @PostMapping(path = "/auth/logout", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericResponse<Void>> cerrarSesion(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        sesionService.cerrar(authorization.substring("Bearer ".length()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, webSession.borrarCookie())
                .body(GenericResponse.exito("Sesión cerrada correctamente", null));
    }

    @PostMapping(value = "/auth/login", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericResponse<GestoPagoVerificacionPendiente>> iniciarSesion(
            @Valid @RequestBody GestoPagoLoginRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(
                GenericResponse.exito("Código de verificación enviado", authService.iniciarSesion(request)));
    }

    @PostMapping(value = "/auth/totp/login", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericResponse<GestoPagoVerificacionPendiente>> iniciarSesionTotp(
            @Valid @RequestBody GestoPagoLoginRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(
                GenericResponse.exito("Verificación con autenticador requerida", authService.iniciarSesionTotp(request)));
    }

    @PostMapping(value = "/auth/2fa/verificar", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericResponse<GestoPagoLoginResponse>> verificar(
            @Valid @RequestBody GestoPagoVerificarCodigoRequest request, HttpServletRequest http) {
        var sesion = request.plataforma() == null
                ? authService.verificarCodigo(request.idVerificacion(), request.codigo())
                : authService.verificarCodigo(request.idVerificacion(), request.codigo(), request.plataforma());
        return webSession.respuesta(sesion, "Inicio de sesión correcto", http);
    }

    @PostMapping(value = "/auth/2fa/reenviar", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericResponse<GestoPagoVerificacionPendiente>> reenviar(
            @Valid @RequestBody GestoPagoReenviarCodigoRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(
                GenericResponse.exito("Código de verificación enviado",
                        authService.reenviarCodigo(request.idVerificacion())));
    }
}
