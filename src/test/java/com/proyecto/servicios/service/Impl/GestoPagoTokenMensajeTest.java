package com.proyecto.servicios.service.Impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;

import com.proyecto.servicios.client.GestoPagoAuthClient;
import com.proyecto.servicios.exception.GestoPagoAuthenticationException;
import com.proyecto.servicios.mapper.GestoPagoTokenMapper;
import com.proyecto.servicios.model.gestopago.GestoPagoAuthResponse;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoTokenRepository;

class GestoPagoTokenMensajeTest {
    @Test
    void tokenAusenteConservaElMensajeRealDelProveedor() {
        var client = mock(GestoPagoAuthClient.class);
        var repository = mock(GestoPagoTokenRepository.class);
        var mapper = mock(GestoPagoTokenMapper.class);
        var response = new GestoPagoAuthResponse();
        response.setMessage("Distribuidor no autorizado");
        when(client.authenticate(any(), any(), any())).thenReturn(response);
        var service = new GestoPagoTokenServiceImpl(client, repository, mapper);

        var error = assertThrows(GestoPagoAuthenticationException.class, service::renovarTokenAhora);

        assertEquals("Distribuidor no autorizado", error.getMensajeProveedor());
        verifyNoInteractions(repository, mapper);
    }
}
