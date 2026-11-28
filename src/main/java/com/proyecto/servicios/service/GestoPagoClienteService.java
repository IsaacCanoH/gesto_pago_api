package com.proyecto.servicios.service;

import com.proyecto.servicios.model.gestopago.GestoPagoClienteActualizacionRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoClienteParcialRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoClienteRegistroRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoClienteRegistroResponse;

public interface GestoPagoClienteService {
    GestoPagoClienteRegistroResponse registrarCliente(GestoPagoClienteRegistroRequest request);

    void actualizarCliente(
            Integer id, GestoPagoClienteActualizacionRequest request, Integer usuarioId);

    void actualizarClienteParcial(Integer id, GestoPagoClienteParcialRequest request, Integer usuarioId);

    void desactivarCliente(Integer id, Integer usuarioId);
}
