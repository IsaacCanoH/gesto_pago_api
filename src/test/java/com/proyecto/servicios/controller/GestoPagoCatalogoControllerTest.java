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
        GestoPagoCatalogoRepository.class, GestoPagoCatalogoServiceImpl.class,
        GestoPagoCatalogoControllerTest.CatalogosConfig.class})
class GestoPagoCatalogoControllerTest {
    @org.springframework.boot.test.context.TestConfiguration
    static class CatalogosConfig {
        @org.springframework.context.annotation.Bean(name = "sfDatasource")
        javax.sql.DataSource datasource() {
            return com.proyecto.servicios.support.GestoPagoCatalogoFixture.crear();
        }
    }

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
    private com.proyecto.servicios.service.GestoPagoCodigoPostalService codigosPostales;

    @MockBean
    private GestoPagoAuthService authService;

    @MockBean
    private GestoPagoSesionService sesionService;

    @Test
    void losCatalogosRestantesSonPublicosYConservanElFormatoDeLaApi() throws Exception {
        for (String ruta : new String[]{"/catalogos/paises", "/catalogos/nacionalidades", "/catalogos/ocupaciones"}) {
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
        mvc.perform(get("/catalogos/nacionalidades").header("Authorization", "Bearer expirado")
                        .param("busqueda", "mexicana"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.length()").value(1))
                .andExpect(jsonPath("$.datos[0].id").value("MX"));
        verifyNoInteractions(authService, sesionService);
    }

    @Test
    void consultaCodigoPostalSinAutenticacionConElFormatoDeLaApi() throws Exception {
        var direccion = new com.proyecto.servicios.model.catalogos.CatalogoCodigoPostal(
                "06700", "México", "Ciudad de México", "Cuauhtémoc", java.util.List.of(
                new com.proyecto.servicios.model.catalogos.CatalogoCodigoPostal.Colonia("Roma Norte", "Ciudad de México")));
        org.mockito.Mockito.when(codigosPostales.consultar("06700")).thenReturn(direccion);
        mvc.perform(get("/catalogos/codigos-postales/06700").header("Authorization", "Bearer expirado"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value(0))
                .andExpect(jsonPath("$.datos.codigoPostal").value("06700"))
                .andExpect(jsonPath("$.datos.colonias[0].nombre").value("Roma Norte"));
        verifyNoInteractions(authService, sesionService);
    }

    @Test
    void erroresPostalesMantienenElContratoSinExponerElProveedor() throws Exception {
        org.mockito.Mockito.when(codigosPostales.consultar("00000"))
                .thenThrow(new com.proyecto.servicios.exception.GestoPagoCatalogoNoEncontradoException("No encontramos ese código postal en México"));
        mvc.perform(get("/catalogos/codigos-postales/00000"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.codigo").value(1));
        org.mockito.Mockito.when(codigosPostales.consultar("06700"))
                .thenThrow(new com.proyecto.servicios.exception.GestoPagoCodigoPostalNoDisponibleException());
        mvc.perform(get("/catalogos/codigos-postales/06700"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.mensaje").value("No pudimos consultar el código postal. Intenta de nuevo."));
        org.mockito.Mockito.when(codigosPostales.consultar("abcde"))
                .thenThrow(new com.proyecto.servicios.exception.GestoPagoClienteInvalidoException("El código postal debe tener exactamente 5 dígitos"));
        mvc.perform(get("/catalogos/codigos-postales/abcde"))
                .andExpect(status().isBadRequest());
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
