package com.proyecto.servicios.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.proyecto.servicios.config.GestoPagoSecurityConfig;
import com.proyecto.servicios.controller.GestoPagoAuthController;
import com.proyecto.servicios.controller.GestoPagoClienteController;
import com.proyecto.servicios.controller.GestoPagoCuentaController;
import com.proyecto.servicios.controller.GestoPagoPagoController;
import com.proyecto.servicios.controller.GestoPagoUsuarioController;
import com.proyecto.servicios.entity.gestopago.GestoPagoEstadoPago;
import com.proyecto.servicios.exception.GestoPagoCredencialesInvalidasException;
import com.proyecto.servicios.exception.GestoPagoUsuarioInactivoException;
import com.proyecto.servicios.model.gestopago.GestoPagoCuentaGestionResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoCuentaPropiaResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoLoginRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoLoginResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoVerificacionPendiente;
import com.proyecto.servicios.model.gestopago.GestoPagoPagoConsultaResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoPagoHistorialRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoPagoHistorialResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoReservaPagoCommand;
import com.proyecto.servicios.model.gestopago.GestoPagoUsuarioConsultaResponse;
import com.proyecto.servicios.service.GestoPagoAuthService;
import com.proyecto.servicios.service.GestoPagoSesionService;
import com.proyecto.servicios.service.GestoPagoClienteConsultaService;
import com.proyecto.servicios.service.GestoPagoClienteService;
import com.proyecto.servicios.service.GestoPagoCuentaService;
import com.proyecto.servicios.service.GestoPagoEstadoPagoService;
import com.proyecto.servicios.service.GestoPagoPagoWorkflowService;
import com.proyecto.servicios.service.GestoPagoPinService;
import com.proyecto.servicios.service.GestoPagoUsuarioService;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {
        GestoPagoAuthController.class,
        com.proyecto.servicios.controller.GestoPagoRegistroCorreoController.class,
        GestoPagoUsuarioController.class,
        GestoPagoClienteController.class,
        GestoPagoCuentaController.class,
        GestoPagoPagoController.class
})
@Import({GestoPagoSecurityConfig.class, GestoPagoSecurityErrorWriter.class,
    com.proyecto.servicios.config.GestoPagoSeguridadWebConfig.class,
    com.proyecto.servicios.security.GestoPagoWebSession.class})
class GestoPagoSecurityWebTest {
    @MockBean private com.proyecto.servicios.security.GestoPagoLimiteSolicitudes limites;
    @org.junit.jupiter.api.BeforeEach
    void permitirSolicitudes() {
        when(limites.consumir(any(), any(), org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyInt()))
            .thenReturn(new com.proyecto.servicios.security.GestoPagoLimiteSolicitudes.Resultado(true, 60, false));
    }


    @Autowired
    private MockMvc mvc;

    @MockBean private com.proyecto.servicios.service.GestoPagoRegistroCorreoService registroCorreo;

    @MockBean
    private GestoPagoAuthService authService;

    @MockBean
    private GestoPagoUsuarioService usuarioService;

    @MockBean
    private GestoPagoClienteService clienteService;

    @MockBean
    private GestoPagoClienteConsultaService consultaService;

    @MockBean
    private GestoPagoCuentaService cuentaService;

    @MockBean
    private GestoPagoEstadoPagoService estadoPagoService;

    @MockBean
    private GestoPagoPagoWorkflowService pagoWorkflowService;

    @MockBean
    private GestoPagoPinService pinService;

    @MockBean
    private GestoPagoSesionService sesionService;

    @Test
    void verificacionDeCorreoEsPublicaYValidaCorreoYCodigo() throws Exception {
        UUID id = UUID.randomUUID();
        when(registroCorreo.solicitar("cliente@gmail.com")).thenReturn(
                new com.proyecto.servicios.model.gestopago.GestoPagoRegistroCorreoResponse(id, Instant.now().plusSeconds(300), Instant.now().plusSeconds(60)));
        mvc.perform(post("/clientes/registro/correo/solicitar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"correo\":\"cliente@gmail.com\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.datos.idVerificacion").value(id.toString()));
        mvc.perform(post("/clientes/registro/correo/solicitar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"correo\":\"cliente@outlook.com\"}"))
                .andExpect(status().isBadRequest());
        when(registroCorreo.confirmar(id, "012345")).thenReturn(Instant.now().plusSeconds(1800));
        mvc.perform(post("/clientes/registro/correo/confirmar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"idVerificacion\":\"" + id + "\",\"codigo\":\"012345\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.datos.verificadoHasta").exists());
        mvc.perform(post("/clientes/registro/correo/confirmar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"idVerificacion\":\"" + id + "\",\"codigo\":\"12345A\"}"))
                .andExpect(status().isBadRequest());
        verify(registroCorreo, times(1)).confirmar(any(), any());
    }

    @Test
    void loginPublico() throws Exception {
        UUID id = UUID.randomUUID();
        var pendiente = new GestoPagoVerificacionPendiente(id, Instant.now(), Instant.now());
        when(authService.iniciarSesion(any(GestoPagoLoginRequest.class))).thenReturn(pendiente);

        mvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"cliente@example.com\","
                                + "\"contrasena\":\"ClaveSegura1!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.idVerificacion").value(id.toString()))
                .andExpect(jsonPath("$.datos.expiraEn").exists())
                .andExpect(jsonPath("$.datos.reenviarDesde").exists())
                .andExpect(jsonPath("$.datos.token").doesNotExist());
    }

    @Test
    void logoutRequiereJwtYRevocaElTokenAutenticado() throws Exception {
        mvc.perform(post("/auth/logout")).andExpect(status().isUnauthorized());
        when(sesionService.validar("token-valido")).thenReturn(7);
        when(authService.obtenerPrincipalActivo(7))
                .thenReturn(new GestoPagoPrincipal(7, "cliente@example.com"));

        mvc.perform(post("/auth/logout")
                        .header("Authorization", "Bearer token-valido")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuarioId\":99,\"token\":\"otro-token\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value(0));

        verify(sesionService).cerrar("token-valido");
    }

    @Test
    void rechazaElAccesoSiNoSePuedeConsultarLaRevocacion() throws Exception {
        when(sesionService.validar("token-valido"))
                .thenThrow(new DataAccessResourceFailureException("prueba"));
        mvc.perform(get("/cuentas/propias").header("Authorization", "Bearer token-valido"))
                .andExpect(status().isServiceUnavailable());
    }

    @Test
    void refreshPublicoValidaElCuerpoYDevuelveLosDosTokens() throws Exception {
        String refresh = "r".repeat(43);
        when(sesionService.renovar(refresh)).thenReturn(
                new GestoPagoLoginResponse("nuevo-jwt", Instant.now(), "nuevo-refresh", Instant.now()));
        mvc.perform(post("/auth/refresh")
                        .header("Authorization", "Bearer expirado")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refresh + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.token").value("nuevo-jwt"))
                .andExpect(jsonPath("$.datos.refreshToken").value("nuevo-refresh"));

        for (String cuerpo : List.of("{}", "{\"refreshToken\":\"\"}", "{\"refreshToken\":\"corto\"}")) {
            mvc.perform(post("/auth/refresh").contentType(MediaType.APPLICATION_JSON).content(cuerpo))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void usuarioSinToken() throws Exception {
        mvc.perform(post("/usuarios/consultar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":7}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value(1));
    }

    @Test
    void tokenValido() throws Exception {
        when(sesionService.validar("token-valido")).thenReturn(7);
        when(authService.obtenerPrincipalActivo(7))
                .thenReturn(new GestoPagoPrincipal(7, "cliente@example.com"));
        when(usuarioService.consultarUsuario(7, 7))
                .thenReturn(new GestoPagoUsuarioConsultaResponse(
                        7, 3, "cliente@example.com", true, null, null));

        mvc.perform(post("/usuarios/consultar")
                        .header("Authorization", "Bearer token-valido")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":7}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.id").value(7));
    }

    @Test
    void tokenInvalido() throws Exception {
        when(sesionService.validar("token-malo"))
                .thenThrow(new GestoPagoCredencialesInvalidasException());

        mvc.perform(post("/usuarios/consultar")
                        .header("Authorization", "Bearer token-malo")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":7}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").value("Token inválido o expirado"));
    }

    @Test
    void tokenDeUsuarioInactivo() throws Exception {
        when(sesionService.validar("token-anterior")).thenReturn(7);
        when(authService.obtenerPrincipalActivo(7))
                .thenThrow(new GestoPagoUsuarioInactivoException());

        mvc.perform(post("/usuarios/consultar")
                        .header("Authorization", "Bearer token-anterior")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":7}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensaje").value("El usuario está inactivo"));
    }

    @Test
    void registroSinToken() throws Exception {
        mvc.perform(post("/clientes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void clienteSinToken() throws Exception {
        mvc.perform(post("/clientes/buscar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":7}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void consultaPagoRequiereTokenYUsaUsuarioAutenticado() throws Exception {
        String cuerpo = "{\"upc\":\"P12345678901234\"}";

        mvc.perform(post("/pagos/consultar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isUnauthorized());

        when(sesionService.validar("token-valido")).thenReturn(7);
        when(authService.obtenerPrincipalActivo(7))
                .thenReturn(new GestoPagoPrincipal(7, "cliente@example.com"));
        when(estadoPagoService.consultar("P12345678901234", 7))
                .thenReturn(new GestoPagoPagoConsultaResponse(
                        "P12345678901234", "00000000000000000007", 205L,
                        BigDecimal.TEN, GestoPagoEstadoPago.PENDIENTE,
                        false, Instant.now(), null, null, null, null));

        mvc.perform(post("/pagos/consultar")
                        .header("Authorization", "Bearer token-valido")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estatus").value("PENDIENTE"))
                .andExpect(jsonPath("$.numeroCuenta").value("00000000000000000007"));

        mvc.perform(post("/pagos/consultar")
                        .header("Authorization", "Bearer token-valido")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"upc\":\"P12345678901234\",\"ocultarNumeroCuenta\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estatus").value("PENDIENTE"))
                .andExpect(jsonPath("$.numeroCuenta").doesNotExist())
                .andExpect(jsonPath("$.ultimosDigitos").value("0007"));

        verify(estadoPagoService, times(2)).consultar("P12345678901234", 7);
    }

    @Test
    void historialRequiereTokenYDevuelveLaPaginaDelUsuarioAutenticado() throws Exception {
        String cuerpo = "{\"pagina\":1,\"tamanio\":1}";

        mvc.perform(post("/pagos/historial")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isUnauthorized());

        when(sesionService.validar("token-valido")).thenReturn(7);
        when(authService.obtenerPrincipalActivo(7))
                .thenReturn(new GestoPagoPrincipal(7, "cliente@example.com"));
        var pago = new GestoPagoPagoHistorialResponse(
                "P12345678901234", "Recarga", BigDecimal.TEN,
                Instant.parse("2026-11-10T12:00:00Z"), Instant.parse("2026-11-10T12:00:00Z"),
                GestoPagoEstadoPago.PENDIENTE, 1);
        when(estadoPagoService.consultarHistorial(eq(7), any(GestoPagoPagoHistorialRequest.class)))
                .thenReturn(new PageImpl<>(List.of(pago), PageRequest.of(1, 1), 2));

        mvc.perform(post("/pagos/historial")
                        .header("Authorization", "Bearer token-valido")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.content[0].upc").value("P12345678901234"))
                .andExpect(jsonPath("$.datos.content[0].producto").value("Recarga"))
                .andExpect(jsonPath("$.datos.content[0].monto").value(10))
                .andExpect(jsonPath("$.datos.content[0].fecha").value("2026-11-10T12:00:00Z"))
                .andExpect(jsonPath("$.datos.content[0].fechaCreacion").value("2026-11-10T12:00:00Z"))
                .andExpect(jsonPath("$.datos.content[0].estatus").value("PENDIENTE"))
                .andExpect(jsonPath("$.datos.content[0].tipoFront").value(1))
                .andExpect(jsonPath("$.datos.content[0].numeroCuenta").doesNotExist())
                .andExpect(jsonPath("$.datos.page.number").value(1))
                .andExpect(jsonPath("$.datos.page.totalElements").value(2));

        var solicitud = ArgumentCaptor.forClass(GestoPagoPagoHistorialRequest.class);
        verify(estadoPagoService).consultarHistorial(eq(7), solicitud.capture());
        assertEquals(1, solicitud.getValue().getPagina());
        assertEquals(1, solicitud.getValue().getTamanio());
    }

    @Test
    void historialRechazaPaginacionFueraDeRango() throws Exception {
        when(sesionService.validar("token-valido")).thenReturn(7);
        when(authService.obtenerPrincipalActivo(7))
                .thenReturn(new GestoPagoPrincipal(7, "cliente@example.com"));

        mvc.perform(post("/pagos/historial")
                        .header("Authorization", "Bearer token-valido")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pagina\":-1,\"tamanio\":101}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.pagina").exists())
                .andExpect(jsonPath("$.errores.tamanio").exists());
    }

    @Test
    void cuentasPropiasUsaElUsuarioDelTokenYMuestraSoloElIdentificadorYLaTerminacion() throws Exception {
        mvc.perform(get("/cuentas/propias")).andExpect(status().isUnauthorized());

        when(sesionService.validar("token-valido")).thenReturn(7);
        when(authService.obtenerPrincipalActivo(7))
                .thenReturn(new GestoPagoPrincipal(7, "cliente@example.com"));
        when(cuentaService.consultarCuentasPropias(7))
                .thenReturn(List.of(new GestoPagoCuentaPropiaResponse(42, "0724")));

        mvc.perform(get("/cuentas/propias").header("Authorization", "Bearer token-valido"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos[0].idCuenta").value(42))
                .andExpect(jsonPath("$.datos[0].ultimosDigitos").value("0724"))
                .andExpect(jsonPath("$.datos[0].numeroCuenta").doesNotExist());
        verify(cuentaService).consultarCuentasPropias(7);
    }

    @Test
    void gestionDeCuentasDevuelveSaldoYEstatusSinExponerElNumeroCompleto() throws Exception {
        mvc.perform(get("/cuentas/propias/gestion")).andExpect(status().isUnauthorized());

        when(sesionService.validar("token-valido")).thenReturn(7);
        when(authService.obtenerPrincipalActivo(7))
                .thenReturn(new GestoPagoPrincipal(7, "cliente@example.com"));
        when(cuentaService.consultarCuentasParaGestion(7)).thenReturn(List.of(
                new GestoPagoCuentaGestionResponse(42, "0724", BigDecimal.TEN, "ACTIVA"),
                new GestoPagoCuentaGestionResponse(43, "0725", BigDecimal.ZERO, "INACTIVA")));

        mvc.perform(get("/cuentas/propias/gestion").header("Authorization", "Bearer token-valido"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos[0].idCuenta").value(42))
                .andExpect(jsonPath("$.datos[0].ultimosDigitos").value("0724"))
                .andExpect(jsonPath("$.datos[0].numeroCuenta").doesNotExist())
                .andExpect(jsonPath("$.datos[0].saldo").value(10))
                .andExpect(jsonPath("$.datos[0].estatus").value("ACTIVA"))
                .andExpect(jsonPath("$.datos[1].estatus").value("INACTIVA"));
        verify(cuentaService).consultarCuentasParaGestion(7);
    }

    @Test
    void iniciarPagoPorIdentificadorOcultaElNumeroDeCuentaYRechazaIdentificadoresAmbiguos() throws Exception {
        when(sesionService.validar("token-valido")).thenReturn(7);
        when(authService.obtenerPrincipalActivo(7))
                .thenReturn(new GestoPagoPrincipal(7, "cliente@example.com"));
        when(pagoWorkflowService.iniciar(any(GestoPagoReservaPagoCommand.class), eq(7), eq("123456")))
                .thenReturn(new GestoPagoPagoConsultaResponse(
                        "P12345678901234", "00000000000000000724", 205L, BigDecimal.TEN,
                        GestoPagoEstadoPago.PENDIENTE, false, Instant.now(), null, null, null, null,
                        "Acceso denegado por el proveedor", "Gestopago respondió con un error HTTP 403.", 403, null, "-1"));

        String datos = "\"idServicio\":456,\"idProducto\":205,\"tipoFront\":2,"
                + "\"montoPago\":10,\"referencia\":\"1234\",\"pin\":\"123456\"";
        mvc.perform(post("/pagos").header("Authorization", "Bearer token-valido")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idCuenta\":42," + datos + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.upc").value("P12345678901234"))
                .andExpect(jsonPath("$.numeroCuenta").doesNotExist())
                .andExpect(jsonPath("$.mensajeProveedor").value("Acceso denegado por el proveedor"))
                .andExpect(jsonPath("$.detalleComunicacion").value("Gestopago respondió con un error HTTP 403."))
                .andExpect(jsonPath("$.codigoHttpProveedor").value(403))
                .andExpect(jsonPath("$.idTransaccionProveedor").value("-1"));

        mvc.perform(post("/pagos").header("Authorization", "Bearer token-valido")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idCuenta\":42,\"numeroCuenta\":\"00000000000000000724\"," + datos + "}"))
                .andExpect(status().isBadRequest());

        var comando = ArgumentCaptor.forClass(GestoPagoReservaPagoCommand.class);
        verify(pagoWorkflowService).iniciar(comando.capture(), eq(7), eq("123456"));
        assertEquals(42, comando.getValue().idCuenta());
        assertNull(comando.getValue().numeroCuenta());
    }

    @Test
    void iniciarPagoRequiereTokenYMapeaReferenciaTelefonica() throws Exception {
        String cuerpo = """
                {"numeroCuenta":"00000000000000000007","idServicio":456,
                 "idProducto":205,"tipoFront":1,
                 "monto":30.00,"referencia":"5512345678","pin":"123456"}
                """;

        mvc.perform(post("/pagos")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isUnauthorized());

        when(sesionService.validar("token-valido")).thenReturn(7);
        when(authService.obtenerPrincipalActivo(7))
                .thenReturn(new GestoPagoPrincipal(7, "cliente@example.com"));
        when(pagoWorkflowService.iniciar(
                any(GestoPagoReservaPagoCommand.class), eq(7), eq("123456")))
                .thenReturn(new GestoPagoPagoConsultaResponse(
                        "P12345678901234", "00000000000000000007", 205L,
                        new BigDecimal("30.00"), GestoPagoEstadoPago.PENDIENTE,
                        false, Instant.now(), null, null, null, null));

        mvc.perform(post("/pagos")
                        .header("Authorization", "Bearer token-valido")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.upc").value("P12345678901234"));

        ArgumentCaptor<GestoPagoReservaPagoCommand> comando =
                ArgumentCaptor.forClass(GestoPagoReservaPagoCommand.class);
        verify(pagoWorkflowService).iniciar(comando.capture(), eq(7), eq("123456"));
        assertEquals("5512345678", comando.getValue().telefono());
        assertNull(comando.getValue().referencia());

        mvc.perform(post("/pagos")
                        .header("Authorization", "Bearer token-valido")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpo.replace(",\"pin\":\"123456\"", "")))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/pagos")
                        .header("Authorization", "Bearer token-valido")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"numeroCuenta\":\"00000000000000000007\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rutaInexistenteConTokenDevuelve404() throws Exception {
        when(sesionService.validar("token-valido")).thenReturn(7);
        when(authService.obtenerPrincipalActivo(7))
                .thenReturn(new GestoPagoPrincipal(7, "cliente@example.com"));

        mvc.perform(get("/ruta-inexistente")
                        .header("Authorization", "Bearer token-valido"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value(1))
                .andExpect(jsonPath("$.mensaje").value("La ruta solicitada no existe"));
    }

    @Test
    void rutaInexistenteSinTokenConservaLaRespuestaDeSeguridad() throws Exception {
        mvc.perform(get("/ruta-inexistente"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje")
                        .value("Se requiere un token de acceso válido"));
    }

    @Test
    void cambiaSuContrasena() throws Exception {
        when(sesionService.validar("token-valido")).thenReturn(7);
        when(authService.obtenerPrincipalActivo(7))
                .thenReturn(new GestoPagoPrincipal(7, "cliente@example.com"));

        mvc.perform(put("/usuarios/password")
                        .header("Authorization", "Bearer token-valido")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contrasenaActual\":\"ClaveVieja1!\","
                                + "\"contrasenaNueva\":\"Nueva12!\"}"))
                .andExpect(status().isOk());

        verify(usuarioService).cambiarContrasena(eq(7), eq(7), any());
    }

    @Test
    void cancelaCuentaConToken() throws Exception {
        when(sesionService.validar("token-valido")).thenReturn(7);
        when(authService.obtenerPrincipalActivo(7))
                .thenReturn(new GestoPagoPrincipal(7, "cliente@example.com"));

        mvc.perform(post("/cuentas/cancelar")
                        .header("Authorization", "Bearer token-valido")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"numeroCuenta\":\"00000000000000000007\"}"))
                .andExpect(status().isOk());

        verify(cuentaService).cancelarCuenta("00000000000000000007", 7);
    }

    @Test
    void desactivaCuentaPorIdUsandoElUsuarioDelToken() throws Exception {
        mvc.perform(post("/cuentas/desactivar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idCuenta\":42}"))
                .andExpect(status().isUnauthorized());

        when(sesionService.validar("token-valido")).thenReturn(7);
        when(authService.obtenerPrincipalActivo(7))
                .thenReturn(new GestoPagoPrincipal(7, "cliente@example.com"));

        mvc.perform(post("/cuentas/desactivar")
                        .header("Authorization", "Bearer token-valido")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"idCuenta\":42,\"usuarioId\":99}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.codigo").value(0))
                .andExpect(jsonPath("$.mensaje").value("Cuenta desactivada correctamente"));

        verify(cuentaService).desactivarCuentaPorId(42, 7);
    }

    @Test
    void rechazaIdentificadoresDeCuentaInvalidos() throws Exception {
        when(sesionService.validar("token-valido")).thenReturn(7);
        when(authService.obtenerPrincipalActivo(7))
                .thenReturn(new GestoPagoPrincipal(7, "cliente@example.com"));

        for (String cuerpo : List.of("{}", "{\"idCuenta\":null}", "{\"idCuenta\":0}", "{\"idCuenta\":-1}")) {
            mvc.perform(post("/cuentas/desactivar")
                            .header("Authorization", "Bearer token-valido")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(cuerpo))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errores.idCuenta").exists());
        }
    }

    @Test
    void noCancelaCuentaSinToken() throws Exception {
        mvc.perform(post("/cuentas/cancelar")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"numeroCuenta\":\"00000000000000000007\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void cookieWebEsHttpOnlyYNoExponeRefreshEnJson() throws Exception {
        UUID id = UUID.randomUUID();
        String refresh = "r".repeat(43);
        when(authService.verificarCodigo(id, "123456", com.proyecto.servicios.model.gestopago.GestoPagoPlataforma.WEB))
            .thenReturn(new GestoPagoLoginResponse("acceso", Instant.now().plusSeconds(600), refresh, Instant.now().plusSeconds(3600)));
        var csrf = mvc.perform(get("/auth/csrf")).andExpect(status().isOk()).andReturn().getResponse();
        String csrfToken = new com.fasterxml.jackson.databind.ObjectMapper().readTree(csrf.getContentAsString())
            .path("datos").path("token").asText();
        var respuesta = mvc.perform(post("/auth/2fa/verificar")
            .header("X-GestoPago-Client", "WEB").header("X-CSRF-TOKEN", csrfToken)
            .cookie(csrf.getCookie("__Host-GestoPagoCsrf"))
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"idVerificacion\":\"" + id + "\",\"codigo\":\"123456\",\"plataforma\":\"WEB\"}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.datos.refreshToken").doesNotExist())
            .andExpect(jsonPath("$.datos.renovacionPorCookie").value(true)).andReturn().getResponse();
        var cookie = respuesta.getCookie("__Host-GestoPagoRefresh");
        org.junit.jupiter.api.Assertions.assertTrue(cookie.isHttpOnly());
        org.junit.jupiter.api.Assertions.assertTrue(cookie.getSecure());
        org.junit.jupiter.api.Assertions.assertEquals("/", cookie.getPath());
    }

    @Test
    void rechazaSolicitudesWebSinCsrf() throws Exception {
        mvc.perform(post("/auth/totp/login").header("X-GestoPago-Client", "WEB")
            .contentType(MediaType.APPLICATION_JSON).content("{\"correo\":\"cliente@gmail.com\",\"contrasena\":\"Abcd12!A\"}"))
            .andExpect(status().isForbidden()).andExpect(jsonPath("$.motivo").value("CSRF_INVALIDO"));
        org.mockito.Mockito.verifyNoInteractions(authService);
    }

    @Test
    void limitaIpAntesDeValidarJwtYDevuelveRetryAfter() throws Exception {
        when(limites.consumir("ip", "127.0.0.1", 180, 60))
            .thenReturn(new com.proyecto.servicios.security.GestoPagoLimiteSolicitudes.Resultado(false, 17, true));
        mvc.perform(get("/cuentas/propias").header("Authorization", "Bearer token-valido"))
            .andExpect(status().isTooManyRequests())
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.header().string("Retry-After", "17"))
            .andExpect(jsonPath("$.motivo").value("LIMITE_SOLICITUDES"));
        org.mockito.Mockito.verifyNoInteractions(sesionService);
    }

    @Test
    void noPermiteOperacionesInternasAunqueExistaSesion() throws Exception {
        when(sesionService.validar("token-valido")).thenReturn(7);
        when(authService.obtenerPrincipalActivo(7)).thenReturn(new GestoPagoPrincipal(7, "cliente@gmail.com"));
        for (String path : List.of("/personas", "/personas/eliminar", "/gestopago/productos/sincronizar")) {
            mvc.perform(post(path).header("Authorization", "Bearer token-valido"))
                .andExpect(status().isForbidden());
        }
    }

    @Test
    void renovarWebUsaCookieYExigeCsrfAunqueEnvienTokenEnElCuerpo() throws Exception {
        String refresh = "r".repeat(43);
        var cookie = new jakarta.servlet.http.Cookie("__Host-GestoPagoRefresh", refresh);
        mvc.perform(post("/auth/refresh").cookie(cookie).contentType(MediaType.APPLICATION_JSON)
            .content("{\"refreshToken\":\"" + refresh + "\"}"))
            .andExpect(status().isForbidden());
        var csrf = mvc.perform(get("/auth/csrf")).andReturn().getResponse();
        String csrfToken = new com.fasterxml.jackson.databind.ObjectMapper().readTree(csrf.getContentAsString())
            .path("datos").path("token").asText();
        when(sesionService.renovar(refresh)).thenReturn(new GestoPagoLoginResponse("renovado",
            Instant.now().plusSeconds(600), "n".repeat(43), Instant.now().plusSeconds(3600)));
        mvc.perform(post("/auth/refresh")
            .header("X-CSRF-TOKEN", csrfToken).cookie(cookie, csrf.getCookie("__Host-GestoPagoCsrf"))
            .contentType(MediaType.APPLICATION_JSON).content("{}"))
            .andExpect(status().isOk()).andExpect(jsonPath("$.datos.token").value("renovado"))
            .andExpect(jsonPath("$.datos.refreshToken").doesNotExist());
    }
}
