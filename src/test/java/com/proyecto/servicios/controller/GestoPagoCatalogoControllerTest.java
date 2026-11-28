package com.proyecto.servicios.controller;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.proyecto.servicios.config.GestoPagoSecurityConfig;
import com.proyecto.servicios.repositorys.catalogos.GestoPagoCatalogoRepository;
import com.proyecto.servicios.security.GestoPagoSecurityErrorWriter;
import com.proyecto.servicios.service.GestoPagoAuthService;
import com.proyecto.servicios.service.GestoPagoSesionService;
import com.proyecto.servicios.service.Impl.GestoPagoCatalogoServiceImpl;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(GestoPagoCatalogoController.class)
@Import({GestoPagoSecurityConfig.class,
        com.proyecto.servicios.config.GestoPagoSeguridadWebConfig.class,
        com.proyecto.servicios.security.GestoPagoWebSession.class, GestoPagoSecurityErrorWriter.class,
        GestoPagoCatalogoRepository.class, GestoPagoCatalogoServiceImpl.class})
class GestoPagoCatalogoControllerTest {
    @MockBean private com.proyecto.servicios.security.GestoPagoLimiteSolicitudes limites;
    @org.junit.jupiter.api.BeforeEach
    void permitirSolicitudes() {
        org.mockito.Mockito.when(limites.consumir(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
            org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyInt()))
            .thenReturn(new com.proyecto.servicios.security.GestoPagoLimiteSolicitudes.Resultado(true, 60, false));
    }

    @Autowired
    private MockMvc mvc;

    @MockBean
    private GestoPagoAuthService authService;

    @MockBean
    private GestoPagoSesionService sesionService;

    @Test
    void losCincoCatalogosSonPublicosYConservanElFormatoDeLaApi() throws Exception {
        for (String ruta : new String[]{"/catalogos/paises", "/catalogos/paises/MX/estados",
                "/catalogos/estados/MX-11/municipios", "/catalogos/nacionalidades", "/catalogos/ocupaciones"}) {
            mvc.perform(get(ruta))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.codigo").value(0))
                    .andExpect(jsonPath("$.datos").isArray())
                    .andExpect(jsonPath("$.datos[0].id").isString())
                    .andExpect(jsonPath("$.datos[0].nombre").isString());
        }
        verifyNoInteractions(authService, sesionService);
    }

    @Test
    void consultaPublicaIgnoraCredencialesDeUnaSesionAnterior() throws Exception {
        mvc.perform(get("/catalogos/paises").header("Authorization", "Bearer expirado")
                        .param("busqueda", "mexico"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.length()").value(1))
                .andExpect(jsonPath("$.datos[0].id").value("MX"));
        verifyNoInteractions(authService, sesionService);
    }

    @Test
    void paisInexistenteDevuelve404ConElFormatoDeErrorHabitual() throws Exception {
        mvc.perform(get("/catalogos/paises/ZZ/estados"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value(1))
                .andExpect(jsonPath("$.mensaje").value("País no encontrado en el catálogo"));
    }

    @Test
    void estadoInexistenteDevuelve404() throws Exception {
        mvc.perform(get("/catalogos/estados/MX-99/municipios"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value(1));
    }

    @Test
    void busquedaSinResultadosDevuelveListaVacia() throws Exception {
        mvc.perform(get("/catalogos/ocupaciones").param("busqueda", "zzzzzzzzzz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos").isEmpty());
    }

    @Test
    void otrosMetodosYRutasConservanLaProteccion() throws Exception {
        mvc.perform(post("/catalogos/paises")).andExpect(status().isUnauthorized());
        mvc.perform(get("/catalogos/administracion")).andExpect(status().isUnauthorized());
        mvc.perform(get("/cuentas/propias")).andExpect(status().isUnauthorized());
    }
}
