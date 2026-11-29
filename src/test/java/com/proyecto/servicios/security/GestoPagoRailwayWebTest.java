package com.proyecto.servicios.security;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import com.proyecto.servicios.config.GestoPagoSeguridadWebConfig;
import com.proyecto.servicios.config.GestoPagoSecurityConfig;
import com.proyecto.servicios.controller.GestoPagoAuthController;
import com.proyecto.servicios.model.gestopago.GestoPagoVerificacionPendiente;
import com.proyecto.servicios.service.GestoPagoAuthService;
import com.proyecto.servicios.service.GestoPagoSesionService;

@WebMvcTest(controllers = GestoPagoAuthController.class, properties = {
    "gestopago.seguridad.require-https=true",
    "gestopago.seguridad.railway-edge=true"
})
@Import({GestoPagoSecurityConfig.class, GestoPagoSeguridadWebConfig.class,
    GestoPagoSecurityErrorWriter.class, GestoPagoWebSession.class})
class GestoPagoRailwayWebTest {
    @Autowired private MockMvc mvc;
    @MockBean private GestoPagoAuthService auth;
    @MockBean private GestoPagoSesionService sesiones;
    @MockBean private GestoPagoLimiteSolicitudes limites;

    @BeforeEach
    void permitirIntentos() {
        when(limites.consumir(any(), any(), anyInt(), anyInt()))
            .thenReturn(new GestoPagoLimiteSolicitudes.Resultado(true, 60, false));
    }

    @Test
    void loginLlegaAlServicioDesdeElProxyHttpsDeRailway() throws Exception {
        UUID id = UUID.randomUUID();
        when(auth.iniciarSesionTotp(any())).thenReturn(new GestoPagoVerificacionPendiente(
            id, Instant.now().plusSeconds(300), Instant.now()));
        mvc.perform(post("/auth/totp/login")
                .header("X-Forwarded-Proto", "https").header("X-Real-IP", "203.0.113.25")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"correo\":\"prueba@gmail.com\",\"contrasena\":\"Abcd12!A\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.datos.idVerificacion").value(id.toString()));
        verify(limites).consumir("ip", "203.0.113.25", 180, 60);
        verify(limites).consumir("login:ip", "203.0.113.25", 15, 60);
    }

    @Test
    void mantieneAutenticacionEnLasRutasProtegidas() throws Exception {
        mvc.perform(get("/auth/sesion")
                .header("X-Forwarded-Proto", "https").header("X-Real-IP", "203.0.113.25"))
            .andExpect(status().isUnauthorized());
        verifyNoInteractions(auth, sesiones);
    }

    @Test
    void mantieneCsrfEnSolicitudesWeb() throws Exception {
        mvc.perform(post("/auth/totp/login").header("X-GestoPago-Client", "WEB")
                .header("X-Forwarded-Proto", "https").header("X-Real-IP", "203.0.113.25")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"correo\":\"prueba@gmail.com\",\"contrasena\":\"Abcd12!A\"}"))
            .andExpect(status().isForbidden()).andExpect(jsonPath("$.motivo").value("CSRF_INVALIDO"));
        verifyNoInteractions(auth);
    }

    @Test
    void noLlegaAlLoginSinHttps() throws Exception {
        mvc.perform(post("/auth/totp/login")
                .header("X-Forwarded-Proto", "http").header("X-Real-IP", "203.0.113.25")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"correo\":\"prueba@gmail.com\",\"contrasena\":\"Abcd12!A\"}"))
            .andExpect(status().isForbidden()).andExpect(jsonPath("$.motivo").value("HTTPS_REQUERIDO"));
        verifyNoInteractions(auth, limites);
    }

    @Test
    void devuelve429SoloAlClienteQueAlcanzoElLimite() throws Exception {
        when(limites.consumir("ip", "203.0.113.25", 180, 60))
            .thenReturn(new GestoPagoLimiteSolicitudes.Resultado(false, 20, true));
        mvc.perform(get("/auth/csrf").header("X-Forwarded-Proto", "https")
                .header("X-Real-IP", "203.0.113.25"))
            .andExpect(status().isTooManyRequests());
        mvc.perform(get("/auth/csrf").header("X-Forwarded-Proto", "https")
                .header("X-Real-IP", "203.0.113.26"))
            .andExpect(status().isOk());
    }
}
