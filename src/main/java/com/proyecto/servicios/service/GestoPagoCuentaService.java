package com.proyecto.servicios.service;

import java.util.List;
import org.springframework.data.domain.Page;
import com.proyecto.servicios.model.gestopago.GestoPagoCuentaBusquedaRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoCuentaConsultaResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoCuentaGestionResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoCuentaPropiaResponse;

public interface GestoPagoCuentaService {
    List<GestoPagoCuentaPropiaResponse> consultarCuentasPropias(Integer usuarioId);

    List<GestoPagoCuentaGestionResponse> consultarCuentasParaGestion(Integer usuarioId);

    Page<GestoPagoCuentaConsultaResponse> buscarCuentas(GestoPagoCuentaBusquedaRequest request, Integer usuarioId);

    void desactivarCuentaPorId(Integer idCuenta, Integer usuarioId);

    void cancelarCuenta(String numeroCuenta, Integer usuarioId);
} 
