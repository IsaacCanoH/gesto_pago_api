package com.proyecto.servicios.service;

import java.util.Optional;

import org.springframework.data.domain.Page;

import com.proyecto.servicios.entity.gestopago.GestoPagoPago;
import com.proyecto.servicios.model.gestopago.GestoPagoFormularioTx;
import com.proyecto.servicios.model.gestopago.GestoPagoIncidenciaPago;
import com.proyecto.servicios.model.gestopago.GestoPagoPagoConsultaResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoPagoHistorialRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoPagoHistorialResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoRespuestaConfirmacion;
import com.proyecto.servicios.model.gestopago.GestoPagoRespuestaEnvio;

public interface GestoPagoEstadoPagoService {
    GestoPagoPago iniciarEnvio(Long pagoId, GestoPagoFormularioTx formulario);

    void cancelarSinEnvio(Long pagoId);

    void registrarEnvio(Long pagoId, GestoPagoRespuestaEnvio respuesta);

    void registrarIncidencia(Long pagoId, GestoPagoIncidenciaPago incidencia);

    Optional<GestoPagoPago> iniciarConfirmacion(Long pagoId);

    void registrarConfirmacion(Long pagoId, GestoPagoRespuestaConfirmacion respuesta);

    GestoPagoPagoConsultaResponse consultar(String upc, Integer usuarioId);

    Page<GestoPagoPagoHistorialResponse> consultarHistorial(Integer usuarioId, GestoPagoPagoHistorialRequest request);
}
