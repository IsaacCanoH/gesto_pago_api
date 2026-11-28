package com.proyecto.servicios.controller;

import org.springframework.data.web.PagedModel;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.proyecto.servicios.model.GenericResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoPagoConsultaRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoPagoConsultaResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoPagoHistorialRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoPagoHistorialResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoPagoRequest;
import com.proyecto.servicios.security.GestoPagoPrincipal;
import com.proyecto.servicios.service.GestoPagoEstadoPagoService;
import com.proyecto.servicios.service.GestoPagoPagoWorkflowService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class GestoPagoPagoController {
    private final GestoPagoEstadoPagoService estadoService;
    private final GestoPagoPagoWorkflowService workflowService;

    @PostMapping(value = "/pagos", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GestoPagoPagoConsultaResponse> iniciar(
            @AuthenticationPrincipal GestoPagoPrincipal principal,
            @Valid @RequestBody GestoPagoPagoRequest request) {
        var pago = workflowService.iniciar(request.aComando(), principal.usuarioId(), request.pin());
        return ResponseEntity.ok(request.idCuenta() == null ? pago : pago.sinNumeroCuenta());
    }

    @PostMapping(value = "/pagos/consultar", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GestoPagoPagoConsultaResponse> consultar(
            @AuthenticationPrincipal GestoPagoPrincipal principal,
            @Valid @RequestBody GestoPagoPagoConsultaRequest request) {
        var pago = estadoService.consultar(request.upc(), principal.usuarioId());
        return ResponseEntity.ok(Boolean.TRUE.equals(request.ocultarNumeroCuenta())
                ? pago.sinNumeroCuenta() : pago);
    }

    @PostMapping(value = "/pagos/historial", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GenericResponse<PagedModel<GestoPagoPagoHistorialResponse>>> consultarHistorial(
            @AuthenticationPrincipal GestoPagoPrincipal principal,
            @Valid @RequestBody GestoPagoPagoHistorialRequest request) {
        var pagina = new PagedModel<>(estadoService.consultarHistorial(principal.usuarioId(), request));
        return ResponseEntity.ok(GenericResponse.exito("Historial de pagos consultado correctamente", pagina));
    }
}
