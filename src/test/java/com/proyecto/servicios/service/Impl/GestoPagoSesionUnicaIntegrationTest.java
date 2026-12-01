package com.proyecto.servicios.service.Impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.entity.gestopago.GestoPagoCliente;
import com.proyecto.servicios.entity.gestopago.GestoPagoUsuario;
import com.proyecto.servicios.exception.GestoPagoCredencialesInvalidasException;
import com.proyecto.servicios.exception.GestoPagoSesionActivaException;
import com.proyecto.servicios.exception.GestoPagoSesionSustituidaException;
import com.proyecto.servicios.exception.GestoPagoVerificacionException;
import com.proyecto.servicios.model.gestopago.GestoPagoLoginRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoLoginResponse;
import com.proyecto.servicios.model.gestopago.GestoPagoPlataforma;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoClienteRepository;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoUsuarioRepository;
import com.proyecto.servicios.security.GestoPagoTotpSeguro;
import com.proyecto.servicios.service.GestoPagoAuthService;
import com.proyecto.servicios.service.GestoPagoSesionService;

@EnabledIfEnvironmentVariable(named = "GESTOPAGO_TEST_DB_URL", matches = ".+")
@SpringBootTest(properties = {
        "gestopago.correo.api-key=clave-falsa-de-pruebas",
        "gestopago.correo.sender-email=pruebas@example.test",
        "gestopago.correo.initial-delay-ms=3600000",
    "gestopago.auth.id-distribuidor=1", "gestopago.auth.codigo-dispositivo=prueba",
    "gestopago.auth.password=prueba", "gestopago.jwt.secret=clave-de-pruebas-con-mas-de-32-caracteres",
    "gestopago.totp.key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
    "gestopago.product.sync-cron=0 0 0 1 1 *", "gestopago.auth.refresh-cron=0 0 0 1 1 *",
    "gestopago.pago.confirm-initial-delay-ms=3600000", "gestopago.pago.manual-review-initial-delay-ms=3600000",
    "spring.cache.type=none", "spring.mail.username=pruebas@example.test"
})
@AutoConfigureMockMvc
class GestoPagoSesionUnicaIntegrationTest {
    @DynamicPropertySource
    static void configurarBase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("GESTOPAGO_TEST_DB_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("GESTOPAGO_TEST_DB_USER"));
        registry.add("spring.datasource.password", () -> System.getenv("GESTOPAGO_TEST_DB_PASSWORD"));
    }
    @Autowired private GestoPagoClienteRepository clientes;
    @Autowired private GestoPagoUsuarioRepository usuarios;
    @Autowired private GestoPagoSesionService sesiones;
    @Autowired private GestoPagoAuthService auth;
    @Autowired private GestoPagoTotpSeguro totp;
    @Autowired private PasswordEncoder encoder;
    @Autowired private DataSource dataSource;
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @MockBean private JavaMailSender correo;
    @MockBean private com.proyecto.servicios.client.BrevoCorreoClient brevo;
    @Autowired private com.proyecto.servicios.service.GestoPagoRegistroCorreoService registroCorreo;
    @Autowired private com.proyecto.servicios.service.GestoPagoPinService pin;
    private JdbcTemplate db;
    private Integer usuarioId;
    private String email;

    @BeforeEach
    void crearUsuario() {
        org.mockito.Mockito.reset(brevo);
        org.mockito.Mockito.when(brevo.enviar(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.any()))
                .thenReturn(new com.proyecto.servicios.model.gestopago.BrevoCorreoRequest.Respuesta("correo-de-prueba"));
        db = new JdbcTemplate(dataSource);
        db.update("DELETE FROM gestopago_limites_solicitudes");
        String id = UUID.randomUUID().toString().replace("-", "").toUpperCase();
        var cliente = new GestoPagoCliente();
        cliente.setNombre("Prueba"); cliente.setApellidoPaterno("Sesión"); cliente.setApellidoMaterno("Única");
        cliente.setFechaNacimiento(LocalDate.of(1990, 1, 1));
        cliente.setCurp("SESI900101HDF" + id.substring(0, 4) + "1");
        cliente.setRfc("SESI900101" + id.substring(0, 3));
        cliente.setSexo("HOMBRE"); cliente.setNacionalidad("MEXICANA"); cliente.setEstadoCivil("SOLTERO");
        cliente.setTelefonoMovil("5512345678"); cliente.setOcupacion("Pruebas"); cliente.setEmpresa("Escuela");
        cliente.setIngresoMensual(BigDecimal.TEN);
        var usuario = new GestoPagoUsuario(); usuario.setCliente(clientes.save(cliente));
        email = "sesion-" + id.toLowerCase() + "@gmail.com";
        usuario.setCorreo(email); usuario.setPasswordHash(encoder.encode("Clave1!A"));
        usuarioId = usuarios.save(usuario).getId();
    }


    @Test
    void pinDeSesionSeConservaAlRenovarYSeEliminaAlCerrar() {
        var sesion = sesiones.abrir(usuarioId, GestoPagoPlataforma.MOVIL, encoder.encode("012345"));
        pin.validar(usuarioId, "012345");
        assertThrows(com.proyecto.servicios.exception.GestoPagoPinInvalidoException.class,
                () -> pin.validar(usuarioId, "654321"));
        var renovada = sesiones.renovar(sesion.refreshToken());
        pin.validar(usuarioId, "012345");
        sesiones.cerrar(renovada.token());
        assertThrows(com.proyecto.servicios.exception.GestoPagoPinNoConfiguradoException.class,
                () -> pin.validar(usuarioId, "012345"));
        assertEquals(0, db.queryForObject("select count(*) from gestopago_sesiones where usuario_id = ? and pin_compras_hash is not null", Integer.class, usuarioId));
        sesiones.abrir(usuarioId, GestoPagoPlataforma.WEB, encoder.encode("654321"));
        assertThrows(com.proyecto.servicios.exception.GestoPagoPinInvalidoException.class,
                () -> pin.validar(usuarioId, "012345"));
        pin.validar(usuarioId, "654321");
    }

    @Test
    void correoDebeConfirmarseYLaPruebaSoloSeConsumeUnaVez() {
        String destino = correoNuevo();
        var reto = registroCorreo.solicitar("  " + destino.toUpperCase() + "  ");
        var captor = org.mockito.ArgumentCaptor.forClass(com.proyecto.servicios.model.gestopago.BrevoCorreoRequest.class);
        org.mockito.Mockito.verify(brevo).enviar(org.mockito.ArgumentMatchers.anyString(), captor.capture());
        var mensaje = captor.getValue();
        assertEquals(destino, mensaje.to().getFirst().email());
        var matcher = java.util.regex.Pattern.compile("[0-9]{6}").matcher(mensaje.textContent());
        assertTrue(matcher.find());
        String codigo = matcher.group();
        String hash = db.queryForObject("select codigo_hash from gestopago_verificaciones_registro where correo = ?", String.class, destino);
        assertNotEquals(codigo, hash);
        assertTrue(encoder.matches(codigo, hash));
        assertThrows(com.proyecto.servicios.exception.GestoPagoClienteInvalidoException.class,
                () -> registroCorreo.consumir(destino, reto.idVerificacion()));
        assertThrows(GestoPagoVerificacionException.class, () -> registroCorreo.solicitar(destino));
        assertTrue(registroCorreo.confirmar(reto.idVerificacion(), codigo).isAfter(Instant.now()));
        assertNull(db.queryForObject("select codigo_hash from gestopago_verificaciones_registro where correo = ?", String.class, destino));
        assertThrows(GestoPagoVerificacionException.class, () -> registroCorreo.confirmar(reto.idVerificacion(), codigo));
        assertThrows(com.proyecto.servicios.exception.GestoPagoClienteInvalidoException.class,
                () -> registroCorreo.consumir(correoNuevo(), reto.idVerificacion()));
        registroCorreo.consumir(destino, reto.idVerificacion());
        assertThrows(com.proyecto.servicios.exception.GestoPagoClienteInvalidoException.class,
                () -> registroCorreo.consumir(destino, reto.idVerificacion()));
    }

    @Test
    void correoLimitaIntentosYReenvioInvalidaElCodigoAnterior() {
        String destino = correoNuevo();
        var reto = registroCorreo.solicitar(destino);
        db.update("update gestopago_verificaciones_registro set codigo_hash = ? where correo = ?", encoder.encode("012345"), destino);
        for (int i = 0; i < 5; i++) {
            assertThrows(GestoPagoVerificacionException.class, () -> registroCorreo.confirmar(reto.idVerificacion(), "000000"));
        }
        assertEquals(5, db.queryForObject("select intentos from gestopago_verificaciones_registro where correo = ?", Integer.class, destino));
        assertThrows(GestoPagoVerificacionException.class, () -> registroCorreo.confirmar(reto.idVerificacion(), "012345"));
        db.update("update gestopago_verificaciones_registro set enviado_en = CURRENT_TIMESTAMP - INTERVAL '61 seconds' where correo = ?", destino);
        var nuevo = registroCorreo.solicitar(destino);
        assertNotEquals(reto.idVerificacion(), nuevo.idVerificacion());
        assertThrows(GestoPagoVerificacionException.class, () -> registroCorreo.confirmar(reto.idVerificacion(), "012345"));
        assertEquals(0, db.queryForObject("select intentos from gestopago_verificaciones_registro where correo = ?", Integer.class, destino));
        db.update("update gestopago_verificaciones_registro set expira_en = CURRENT_TIMESTAMP - INTERVAL '1 second' where correo = ?", destino);
        assertThrows(GestoPagoVerificacionException.class, () -> registroCorreo.confirmar(nuevo.idVerificacion(), "012345"));
    }

    @Test
    void noAceptaCorreosRegistradosNiPruebasDeCorreoVencidas() {
        assertThrows(com.proyecto.servicios.exception.GestoPagoCorreoDuplicadoException.class, () -> registroCorreo.solicitar(email));
        String destino = correoNuevo();
        var reto = registroCorreo.solicitar(destino);
        db.update("update gestopago_verificaciones_registro set verificado_hasta = CURRENT_TIMESTAMP - INTERVAL '1 second' where correo = ?", destino);
        assertThrows(com.proyecto.servicios.exception.GestoPagoClienteInvalidoException.class,
                () -> registroCorreo.consumir(destino, reto.idVerificacion()));
    }

    private String correoNuevo() {
        return "registro-" + UUID.randomUUID() + "@gmail.com";
    }

    @Test
    void conflictoDespuesDe2faSeConfirmaUnaVezYRevocaJwtYRefreshAnteriores() throws Exception {
        var anterior = sesiones.abrir(usuarioId, GestoPagoPlataforma.WEB);
        var reto = auth.iniciarSesionTotp(new GestoPagoLoginRequest(email, "Clave1!A"));
        String codigo = codigo(reto.claveConfiguracion());
        String body = json.writeValueAsString(Map.of("idVerificacion", reto.idVerificacion(),
                "codigo", codigo, "plataforma", "MOVIL"));
        var response = mvc.perform(post("/auth/2fa/verificar").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict()).andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.datos.plataformaActiva").value("WEB"))
                .andExpect(jsonPath("$.datos.token").doesNotExist()).andReturn();
        String permiso = json.readTree(response.getResponse().getContentAsString()).path("datos").path("confirmacion").asText();
        assertEquals(43, permiso.length());
        String pinPendiente = db.queryForObject("select pin_compras_hash from gestopago_reemplazos_sesion where usuario_id = ?", String.class, usuarioId);
        assertTrue(encoder.matches(codigo, pinPendiente));
        assertNotEquals(codigo, pinPendiente);
        assertEquals(usuarioId, sesiones.validar(anterior.token()));
        assertEquals(1, activas());
        mvc.perform(post("/auth/2fa/verificar").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/sesion/reemplazar").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("confirmacion", permiso))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.datos.token").isString());
        assertEquals(1, activas());
        pin.validar(usuarioId, codigo);
        assertNull(db.queryForObject("select pin_compras_hash from gestopago_reemplazos_sesion where usuario_id = ?", String.class, usuarioId));
        assertThrows(GestoPagoSesionSustituidaException.class, () -> sesiones.validar(anterior.token()));
        assertThrows(GestoPagoSesionSustituidaException.class, () -> sesiones.renovar(anterior.refreshToken()));
        assertThrows(GestoPagoVerificacionException.class, () -> sesiones.reemplazar(permiso));
        mvc.perform(get("/auth/sesion").header("Authorization", "Bearer " + anterior.token()))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.motivo").value("SESION_SUSTITUIDA"));
        String huella = db.queryForObject("select huella from gestopago_reemplazos_sesion where usuario_id = ?", String.class, usuarioId);
        assertNotEquals(permiso, huella);
        assertEquals(64, huella.length());
    }

    @Test
    void cancelarOExpirarElPermisoConservaLaSesionAnterior() {
        var anterior = sesiones.abrir(usuarioId, GestoPagoPlataforma.MOVIL);
        var cancelado = conflicto(GestoPagoPlataforma.WEB).getConflicto();
        sesiones.cancelarReemplazo(cancelado.confirmacion());
        assertThrows(GestoPagoVerificacionException.class, () -> sesiones.reemplazar(cancelado.confirmacion()));
        assertEquals(usuarioId, sesiones.validar(anterior.token()));
        var vencido = conflicto(GestoPagoPlataforma.WEB).getConflicto();
        db.update("update gestopago_reemplazos_sesion set expira_en = CURRENT_TIMESTAMP - INTERVAL '1 minute' where usuario_id = ?", usuarioId);
        assertThrows(GestoPagoVerificacionException.class, () -> sesiones.reemplazar(vencido.confirmacion()));
        assertEquals(1, activas());
        assertEquals(usuarioId, sesiones.validar(anterior.token()));
    }

    @Test
    void permisoViejoNoPuedeCerrarUnaSesionMasReciente() {
        var anterior = sesiones.abrir(usuarioId, GestoPagoPlataforma.MOVIL);
        var viejo = conflicto(GestoPagoPlataforma.WEB).getConflicto();
        var nuevo = conflicto(GestoPagoPlataforma.MOVIL).getConflicto();
        assertThrows(GestoPagoVerificacionException.class, () -> sesiones.reemplazar(viejo.confirmacion()));
        var actual = sesiones.reemplazar(nuevo.confirmacion());
        assertThrows(GestoPagoVerificacionException.class, () -> sesiones.reemplazar(viejo.confirmacion()));
        assertEquals(usuarioId, sesiones.validar(actual.token()));
        assertThrows(GestoPagoSesionSustituidaException.class, () -> sesiones.validar(anterior.token()));
    }

    @Test
    void aperturasSimultaneasDejanSoloUnaSesion() throws Exception {
        var inicio = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(4)) {
            var tareas = new ArrayList<Callable<Boolean>>();
            for (int i = 0; i < 4; i++) tareas.add(() -> {
                inicio.await(5, TimeUnit.SECONDS);
                try { sesiones.abrir(usuarioId, GestoPagoPlataforma.WEB); return true; }
                catch (GestoPagoSesionActivaException error) { return false; }
            });
            var futures = tareas.stream().map(pool::submit).toList();
            inicio.countDown();
            int exitos = 0;
            for (var future : futures) if (future.get(15, TimeUnit.SECONDS)) exitos++;
            assertEquals(1, exitos);
            assertEquals(1, activas());
        }
    }

    @Test
    void confirmacionesSimultaneasConsumenElPermisoUnaSolaVez() throws Exception {
        sesiones.abrir(usuarioId, GestoPagoPlataforma.WEB);
        String permiso = conflicto(GestoPagoPlataforma.MOVIL).getConflicto().confirmacion();
        var inicio = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            Callable<Boolean> tarea = () -> {
                inicio.await(5, TimeUnit.SECONDS);
                try { sesiones.reemplazar(permiso); return true; }
                catch (GestoPagoVerificacionException error) { return false; }
            };
            var a = pool.submit(tarea); var b = pool.submit(tarea); inicio.countDown();
            int exitos = (a.get(15, TimeUnit.SECONDS) ? 1 : 0) + (b.get(15, TimeUnit.SECONDS) ? 1 : 0);
            assertEquals(1, exitos);
            assertEquals(1, activas());
        }
    }

    @Test
    void logoutYExpiracionPermitenNuevoAccesoSinConflicto() throws Exception {
        var primera = sesiones.abrir(usuarioId, GestoPagoPlataforma.WEB);
        mvc.perform(get("/auth/sesion").header("Authorization", "Bearer " + primera.token()))
                .andExpect(status().isOk()).andExpect(jsonPath("$.datos.activa").value(true));
        sesiones.cerrar(primera.token());
        assertThrows(GestoPagoCredencialesInvalidasException.class, () -> sesiones.validar(primera.token()));
        var segunda = sesiones.abrir(usuarioId, GestoPagoPlataforma.MOVIL);
        db.update("update gestopago_sesiones set expira_en = CURRENT_TIMESTAMP - INTERVAL '1 minute' where usuario_id = ? and revocada = false", usuarioId);
        var tercera = sesiones.abrir(usuarioId, GestoPagoPlataforma.WEB);
        assertEquals(1, activas());
        assertEquals(usuarioId, sesiones.validar(tercera.token()));
        assertThrows(GestoPagoCredencialesInvalidasException.class, () -> sesiones.validar(segunda.token()));
    }

    @Test
    void permisosInvalidosYConsultaAnonimaNoOtorganAcceso() throws Exception {
        mvc.perform(get("/auth/sesion")).andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/sesion/reemplazar").contentType(MediaType.APPLICATION_JSON)
                .content("{\"confirmacion\":\"invalida\"}")).andExpect(status().isBadRequest());
        mvc.perform(post("/auth/sesion/reemplazar").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("confirmacion", "A".repeat(43)))))
                .andExpect(status().isUnauthorized());
        assertEquals(0, activas());
    }

    private GestoPagoSesionActivaException conflicto(GestoPagoPlataforma plataforma) {
        return assertThrows(GestoPagoSesionActivaException.class, () -> sesiones.abrir(usuarioId, plataforma));
    }
    private int activas() {
        return db.queryForObject("select count(*) from gestopago_sesiones where usuario_id = ? and revocada = false", Integer.class, usuarioId);
    }
    private String codigo(String clave) {
        byte[] secreto = new org.apache.commons.codec.binary.Base32().decode(clave);
        return totp.codigo(secreto, Instant.now().getEpochSecond() / 30);
    }

    @Test
    void limiteCompartidoEntreInstanciasEsAtomicoYExpira() throws Exception {
        var primera = new com.proyecto.servicios.security.GestoPagoLimiteSolicitudes(dataSource);
        var segunda = new com.proyecto.servicios.security.GestoPagoLimiteSolicitudes(dataSource);
        String operacion = "prueba:" + UUID.randomUUID();
        var ejecutor = Executors.newFixedThreadPool(8);
        try {
            var tareas = new ArrayList<Callable<Boolean>>();
            for (int i = 0; i < 40; i++) {
                var instancia = i % 2 == 0 ? primera : segunda;
                tareas.add(() -> instancia.consumir(operacion, "origen", 10, 60).permitido());
            }
            long permitidas = 0;
            for (var resultado : ejecutor.invokeAll(tareas)) if (resultado.get()) permitidas++;
            assertEquals(10, permitidas);
            assertFalse(new com.proyecto.servicios.security.GestoPagoLimiteSolicitudes(dataSource)
                .consumir(operacion, "origen", 10, 60).permitido());
            assertTrue(segunda.consumir(operacion, "otro-origen", 10, 60).permitido());
            db.update("UPDATE gestopago_limites_solicitudes SET expira_en = CURRENT_TIMESTAMP - INTERVAL '1 second' WHERE clave = ?",
                com.proyecto.servicios.security.GestoPagoLimiteSolicitudes.huella(operacion + ":origen"));
            assertTrue(primera.consumir(operacion, "origen", 10, 60).permitido());
        } finally {
            ejecutor.shutdownNow();
        }
    }

    @Test
    void intentosDeContrasenaSeLimitanPorCuenta() {
        var request = new GestoPagoLoginRequest(email, "incorrecta");
        for (int i = 0; i < 10; i++) {
            assertThrows(com.proyecto.servicios.exception.GestoPagoCredencialesInvalidasException.class,
                () -> auth.iniciarSesionTotp(request));
        }
        var limite = assertThrows(com.proyecto.servicios.exception.GestoPagoLimiteSolicitudesException.class,
            () -> auth.iniciarSesionTotp(request));
        assertTrue(limite.getReintentarEn() > 0);
    }

    @Autowired private com.proyecto.servicios.service.GestoPagoClienteService clientesService;
    @Autowired private com.proyecto.servicios.service.GestoPagoClienteConsultaService consultas;
    @Autowired private com.proyecto.servicios.service.GestoPagoCuentaService cuentasService;

    @Test
    void consultaSoloDatosPropiosYNoModificaUnClienteAjeno() {
        Integer primero = usuarioId;
        Integer clientePrimero = usuarios.findById(primero).orElseThrow().getCliente().getId();
        crearUsuario();
        Integer segundo = usuarioId;
        Integer clienteSegundo = usuarios.findById(segundo).orElseThrow().getCliente().getId();
        var busqueda = new com.proyecto.servicios.model.gestopago.GestoPagoClienteBusquedaRequest();
        var resultado = consultas.buscarClientes(busqueda, primero);
        assertEquals(1, resultado.resultados().getTotalElements());
        assertEquals(clientePrimero, resultado.resultados().getContent().get(0).id());
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
            () -> clientesService.desactivarCliente(clienteSegundo, primero));
        assertThrows(org.springframework.security.access.AccessDeniedException.class,
            () -> clientesService.actualizarClienteParcial(clienteSegundo,
                new com.proyecto.servicios.model.gestopago.GestoPagoClienteParcialRequest(), primero));
        assertTrue(usuarios.findById(segundo).orElseThrow().permiteAcceso());
        for (Integer usuario : java.util.List.of(primero, segundo)) {
            Integer cliente = usuarios.findById(usuario).orElseThrow().getCliente().getId();
            db.update("INSERT INTO gestopago_cuentas (cliente_id, numero_cuenta, saldo, saldo_retenido, estatus) VALUES (?, ?, 500, 0, 'ACTIVA')",
                cliente, String.format("%020d", usuario));
        }
        var cuentas = cuentasService.buscarCuentas(new com.proyecto.servicios.model.gestopago.GestoPagoCuentaBusquedaRequest(), primero);
        assertEquals(1, cuentas.getTotalElements());
        assertEquals(String.format("%020d", primero), cuentas.getContent().get(0).getNumeroCuenta());
    }
}
