package com.proyecto.servicios.controller;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import com.proyecto.servicios.config.GestoPagoSecurityConfig;
import com.proyecto.servicios.config.GestoPagoSeguridadWebConfig;
import com.proyecto.servicios.model.gestopago.GestoPagoDisponibilidadResponse;
import com.proyecto.servicios.security.*;
import com.proyecto.servicios.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(GestoPagoDisponibilidadController.class)
@Import({GestoPagoSecurityConfig.class, GestoPagoSeguridadWebConfig.class,
        GestoPagoWebSession.class, GestoPagoSecurityErrorWriter.class})
class GestoPagoDisponibilidadControllerTest {
    @Autowired private MockMvc mvc;
    @MockBean private GestoPagoDisponibilidadService service;
    @MockBean private GestoPagoAuthService auth;
    @MockBean private GestoPagoSesionService sesiones;
    @MockBean private GestoPagoLimiteSolicitudes limites;

    @BeforeEach
    void permitir() {
        when(limites.consumir(any(), any(), anyInt(), anyInt()))
                .thenReturn(new GestoPagoLimiteSolicitudes.Resultado(true, 60, false));
    }

    @Test
    void esPublicaIgnoraTokensAnterioresYDevuelveSoloLaDisponibilidad() throws Exception {
        when(service.consultar(any())).thenReturn(new GestoPagoDisponibilidadResponse(false));
        mvc.perform(post("/clientes/registro/disponibilidad").header("Authorization", "Bearer anterior")
                .contentType(MediaType.APPLICATION_JSON).content("{\"campo\":\"correo\",\"valor\":\"cliente@gmail.com\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.codigo").value(0))
                .andExpect(jsonPath("$.datos.disponible").value(false))
                .andExpect(jsonPath("$.datos.correo").doesNotExist())
                .andExpect(jsonPath("$.datos.id").doesNotExist());
        verifyNoInteractions(auth, sesiones);
        verify(limites).consumir(eq("disponibilidad:ip"), anyString(), eq(30), eq(60));
    }

    @Test
    void validaCuerpoYConservaLaProteccionCsrfEnWeb() throws Exception {
        mvc.perform(post("/clientes/registro/disponibilidad").contentType(MediaType.APPLICATION_JSON)
                .content("{\"campo\":\"password\",\"valor\":\"x\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/clientes/registro/disponibilidad").header("X-GestoPago-Client", "WEB")
                .contentType(MediaType.APPLICATION_JSON).content("{\"campo\":\"correo\",\"valor\":\"cliente@gmail.com\"}"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void limitaLasConsultasPorIpAntesDeConsultarDatos() throws Exception {
        when(limites.consumir(eq("disponibilidad:ip"), anyString(), anyInt(), anyInt()))
                .thenReturn(new GestoPagoLimiteSolicitudes.Resultado(false, 60, true));
        mvc.perform(post("/clientes/registro/disponibilidad").contentType(MediaType.APPLICATION_JSON)
                .content("{\"campo\":\"correo\",\"valor\":\"cliente@gmail.com\"}"))
                .andExpect(status().isTooManyRequests()).andExpect(header().exists("Retry-After"));
        verifyNoInteractions(service);
    }
}
