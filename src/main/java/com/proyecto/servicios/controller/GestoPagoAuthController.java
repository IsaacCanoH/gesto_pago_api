package com.proyecto.servicios.controller;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import com.proyecto.servicios.model.gestopago.GestoPagoLoginRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoRefreshRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoLoginResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoReenviarCodigoRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoVerificacionPendiente;
import com.proyecto.servicios.model.gestopago.GestoPagoVerificarCodigoRequest;
import com.proyecto.servicios.model.GenericResponse;
import com.proyecto.servicios.service.GestoPagoAuthService;
import com.proyecto.servicios.service.GestoPagoSesionService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class GestoPagoAuthController {
    private final GestoPagoAuthService authService;
    private final GestoPagoSesionService sesionService;

    @PostMapping(path = "/auth/refresh", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericResponse<GestoPagoLoginResponse>> renovarSesion(
            @Valid @RequestBody GestoPagoRefreshRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(
                GenericResponse.exito("Sesión renovada correctamente", sesionService.renovar(request.refreshToken())));
    }

    @PostMapping(path = "/auth/logout", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericResponse<Void>> cerrarSesion(
            @RequestHeader(HttpHeaders.AUTHORIZATION) String authorization) {
        sesionService.cerrar(authorization.substring("Bearer ".length()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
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
            @Valid @RequestBody GestoPagoVerificarCodigoRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(
                GenericResponse.exito("Inicio de sesión correcto",
                        authService.verificarCodigo(request.idVerificacion(), request.codigo())));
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
