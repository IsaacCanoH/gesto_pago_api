package com.proyecto.servicios.controller;

import java.util.List;
import jakarta.validation.Valid;
import org.springframework.data.web.PagedModel;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import com.proyecto.servicios.model.GenericResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoCuentaBusquedaRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoCuentaCancelacionRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoCuentaConsultaResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoCuentaDesactivacionRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoCuentaGestionResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoCuentaPropiaResponse;
import com.proyecto.servicios.security.GestoPagoPrincipal;
import com.proyecto.servicios.service.GestoPagoCuentaService;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class GestoPagoCuentaController {

    private final GestoPagoCuentaService cuentaService;

    @GetMapping(value = "/cuentas/propias", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericResponse<List<GestoPagoCuentaPropiaResponse>>> consultarCuentasPropias(
            @AuthenticationPrincipal GestoPagoPrincipal principal) {
        return ResponseEntity.ok(GenericResponse.exito("Cuentas propias consultadas",
                cuentaService.consultarCuentasPropias(principal.usuarioId())));
    }

    @GetMapping(value = "/cuentas/propias/gestion", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericResponse<List<GestoPagoCuentaGestionResponse>>> consultarCuentasParaGestion(
            @AuthenticationPrincipal GestoPagoPrincipal principal) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(
                GenericResponse.exito("Cuentas propias consultadas",
                        cuentaService.consultarCuentasParaGestion(principal.usuarioId())));
    }

    @PostMapping(value = "/cuentas/buscar", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericResponse<PagedModel<GestoPagoCuentaConsultaResponse>>> buscarCuentas(
            @Valid @RequestBody GestoPagoCuentaBusquedaRequest request,
            @AuthenticationPrincipal GestoPagoPrincipal principal) {
        var pagina = new PagedModel<>(cuentaService.buscarCuentas(request, principal.usuarioId()));
        return ResponseEntity.ok(GenericResponse.exito("Consulta de cuentas realizada", pagina));
    }

    @PostMapping(path = "/cuentas/desactivar", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericResponse<Void>> desactivarCuenta(
            @Valid @RequestBody GestoPagoCuentaDesactivacionRequest request,
            @AuthenticationPrincipal GestoPagoPrincipal principal) {
        cuentaService.desactivarCuentaPorId(request.idCuenta(), principal.usuarioId());
        return ResponseEntity.ok(GenericResponse.exito("Cuenta desactivada correctamente", null));
    }

    @PostMapping(value = "/cuentas/cancelar", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericResponse<Void>> cancelarCuenta(
            @Valid @RequestBody GestoPagoCuentaCancelacionRequest request,
            @AuthenticationPrincipal GestoPagoPrincipal principal) {
        cuentaService.cancelarCuenta(request.numeroCuenta(), principal.usuarioId());
        return ResponseEntity.ok(GenericResponse.exito("Cuenta cancelada correctamente", null));
    }
}
