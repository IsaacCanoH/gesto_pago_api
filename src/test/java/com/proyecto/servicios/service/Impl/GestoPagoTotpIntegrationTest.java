package com.proyecto.servicios.service.Impl;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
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
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.entity.gestopago.GestoPagoCliente;
import com.proyecto.servicios.entity.gestopago.GestoPagoUsuario;
import com.proyecto.servicios.exception.GestoPagoVerificacionException;
import com.proyecto.servicios.model.gestopago.GestoPagoLoginRequest;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoClienteRepository;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoUsuarioRepository;
import com.proyecto.servicios.security.GestoPagoTotpCifrador;
import com.proyecto.servicios.security.GestoPagoTotpSeguro;
import com.proyecto.servicios.service.GestoPagoAuthService;
import com.proyecto.servicios.service.GestoPagoTotpService;

@EnabledIfEnvironmentVariable(named = "GESTOPAGO_TEST_DB_URL", matches = ".+")
@SpringBootTest(properties = {
        "gestopago.correo.api-key=",
        "gestopago.correo.initial-delay-ms=3600000",
    "gestopago.auth.id-distribuidor=1", "gestopago.auth.codigo-dispositivo=prueba",
    "gestopago.auth.password=prueba", "gestopago.jwt.secret=clave-de-pruebas-con-mas-de-32-caracteres",
    "gestopago.totp.key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
    "gestopago.product.sync-cron=0 0 0 1 1 *", "gestopago.auth.refresh-cron=0 0 0 1 1 *",
    "gestopago.pago.confirm-initial-delay-ms=3600000", "gestopago.pago.manual-review-initial-delay-ms=3600000",
    "spring.cache.type=none", "spring.mail.username=remitente@example.test"
})
@AutoConfigureMockMvc
class GestoPagoTotpIntegrationTest {
    private static final String PASSWORD = "ClaveDePrueba1!";
    @DynamicPropertySource
    static void configurarBase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("GESTOPAGO_TEST_DB_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("GESTOPAGO_TEST_DB_USER"));
        registry.add("spring.datasource.password", () -> System.getenv("GESTOPAGO_TEST_DB_PASSWORD"));
    }
    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private DataSource dataSource;
    @Autowired private GestoPagoClienteRepository clientes;
    @Autowired private GestoPagoUsuarioRepository usuarios;
    @Autowired private PasswordEncoder encoder;
    @Autowired private GestoPagoAuthService auth;
    @Autowired private GestoPagoTotpService servicio;
    @Autowired private GestoPagoTotpSeguro totp;
    @Autowired private GestoPagoTotpCifrador cifrador;
    @MockBean private JavaMailSender correo;
    private JdbcTemplate db;
    private Integer usuarioId;
    private String email;

    @BeforeEach
    void crearUsuarioAislado() {
        db = new JdbcTemplate(dataSource);
        db.update("DELETE FROM gestopago_limites_solicitudes");
        var cliente = new GestoPagoCliente();
        cliente.setNombre("Prueba"); cliente.setApellidoPaterno("Autenticador"); cliente.setApellidoMaterno("Integración");
        cliente.setFechaNacimiento(LocalDate.of(1990, 1, 1));
        String sufijo = UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
        cliente.setCurp("TOTP900101HDF" + sufijo.substring(0, 4) + "1");
        cliente.setRfc("TOTP900101" + sufijo.substring(0, 3));
        cliente.setSexo("HOMBRE"); cliente.setNacionalidad("MEXICANA"); cliente.setEstadoCivil("SOLTERO");
        cliente.setTelefonoMovil("5512345678"); cliente.setOcupacion("Pruebas"); cliente.setEmpresa("Escuela");
        cliente.setIngresoMensual(BigDecimal.TEN);
        var usuario = new GestoPagoUsuario();
        usuario.setCliente(clientes.save(cliente));
        email = "totp-" + sufijo.toLowerCase() + "@gmail.com";
        usuario.setCorreo(email); usuario.setPasswordHash(encoder.encode(PASSWORD));
        usuarioId = usuarios.save(usuario).getId();
        clearInvocations(correo);
    }

    @Test
    void vinculaConQrOClaveSinCorreoYExigeElCodigoAntesDelJwt() throws Exception {
        JsonNode pendiente = iniciarHttp();
        assertEquals("TOTP", pendiente.path("metodo").asText());
        assertTrue(pendiente.path("requiereVinculacion").asBoolean());
        assertTrue(pendiente.path("claveConfiguracion").asText().matches("[A-Z2-7]{32}"));
        assertTrue(pendiente.path("uriConfiguracion").asText().startsWith("otpauth://totp/Gesto%20Pago%3A"));
        assertFalse(pendiente.has("token"));
        assertNotEquals(pendiente.path("claveConfiguracion").asText(), secretoGuardado());
        mvc.perform(get("/cuentas/propias").header("Authorization", "Bearer " + pendiente.path("idVerificacion").asText()))
                .andExpect(status().isUnauthorized());
        String id = pendiente.path("idVerificacion").asText();
        verificarHttp(id, codigoActual()).andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.token").isString())
                .andExpect(jsonPath("$.datos.refreshToken").isString())
                .andExpect(header().string("Cache-Control", "no-store"));
        verificarHttp(id, codigoActual()).andExpect(status().isUnauthorized());
        assertEquals(Boolean.TRUE, db.queryForObject("select activado from gestopago_autenticadores_totp where usuario_id = ?", Boolean.class, usuarioId));
        JsonNode siguiente = iniciarHttp();
        assertFalse(siguiente.path("requiereVinculacion").asBoolean());
        assertFalse(siguiente.has("claveConfiguracion"));
        assertFalse(siguiente.has("uriConfiguracion"));
        verificarHttp(siguiente.path("idVerificacion").asText(), codigoActual()).andExpect(status().isUnauthorized());
        verify(correo, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void conservaLaClavePendienteInvalidaElRetoAnteriorYNoReiniciaLosIntentos() throws Exception {
        JsonNode primero = iniciarHttp();
        JsonNode segundo = iniciarHttp();
        assertEquals(primero.path("claveConfiguracion"), segundo.path("claveConfiguracion"));
        String viejo = primero.path("idVerificacion").asText();
        verificarHttp(viejo, codigoActual()).andExpect(status().isUnauthorized());
        for (int i = 0; i < 5; i++) {
            JsonNode actual = iniciarHttp();
            var respuesta = verificarHttp(actual.path("idVerificacion").asText(), codigoIncorrecto());
            if (i < 4) respuesta.andExpect(status().isUnauthorized());
            else respuesta.andExpect(status().isTooManyRequests());
        }
        mvc.perform(post("/auth/totp/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new GestoPagoLoginRequest(email, PASSWORD))))
                .andExpect(status().isTooManyRequests());
        assertEquals(5, db.queryForObject("select intentos_fallidos from gestopago_autenticadores_totp where usuario_id = ?", Integer.class, usuarioId));
    }

    @Test
    void elAccesoAnteriorNoPermiteOmitirUnAutenticadorActivado() throws Exception {
        var antiguo = auth.iniciarSesion(new GestoPagoLoginRequest(email, PASSWORD));
        JsonNode nuevo = iniciarHttp();
        verificarHttp(nuevo.path("idVerificacion").asText(), codigoActual()).andExpect(status().isOk());
        assertFalse(db.queryForObject("select exists(select 1 from gestopago_codigos_acceso where usuario_id = ?)", Boolean.class, usuarioId));
        var posterior = auth.iniciarSesion(new GestoPagoLoginRequest(email, PASSWORD));
        assertEquals("TOTP", posterior.metodo());
        assertFalse(posterior.requiereVinculacion());
        assertNull(posterior.claveConfiguracion());
        verificarHttp(antiguo.idVerificacion().toString(), "000000").andExpect(status().isUnauthorized());
    }

    @Test
    void unaVerificacionConcurrenteSoloAbreUnaSesion() throws Exception {
        var pendiente = auth.iniciarSesionTotp(new GestoPagoLoginRequest(email, PASSWORD));
        String codigo = codigoActual();
        var tareas = new ArrayList<Callable<Boolean>>();
        for (int i = 0; i < 2; i++) tareas.add(() -> {
            try {
                servicio.verificar(pendiente.idVerificacion(), codigo);
                return true;
            } catch (GestoPagoVerificacionException exception) {
                return false;
            }
        });
        var executor = Executors.newFixedThreadPool(2);
        try {
            var resultados = executor.invokeAll(tareas);
            int correctos = 0;
            for (var resultado : resultados) if (resultado.get()) correctos++;
            assertEquals(1, correctos);
            assertEquals(1, db.queryForObject("select count(*) from gestopago_sesiones where usuario_id = ?", Integer.class, usuarioId));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void rechazaElRetoVencidoSinEmitirTokens() throws Exception {
        JsonNode pendiente = iniciarHttp();
        db.update("update gestopago_autenticadores_totp set verificacion_expira_en = now() - interval '1 second' where usuario_id = ?", usuarioId);
        verificarHttp(pendiente.path("idVerificacion").asText(), codigoActual()).andExpect(status().isUnauthorized());
        assertEquals(0, db.queryForObject("select count(*) from gestopago_sesiones where usuario_id = ?", Integer.class, usuarioId));
    }

    private JsonNode iniciarHttp() throws Exception {
        var response = mvc.perform(post("/auth/totp/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new GestoPagoLoginRequest(email, PASSWORD))))
                .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "no-store"))
                .andReturn().getResponse();
        return json.readTree(response.getContentAsByteArray()).path("datos");
    }

    private org.springframework.test.web.servlet.ResultActions verificarHttp(String id, String codigo) throws Exception {
        return mvc.perform(post("/auth/2fa/verificar").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(java.util.Map.of("idVerificacion", id, "codigo", codigo))));
    }

    private String secretoGuardado() {
        return db.queryForObject("select secreto_cifrado from gestopago_autenticadores_totp where usuario_id = ?", String.class, usuarioId);
    }

    private String codigoActual() {
        return totp.codigo(cifrador.descifrar(usuarioId, secretoGuardado()), Instant.now().getEpochSecond() / 30);
    }

    private String codigoIncorrecto() {
        byte[] secreto = cifrador.descifrar(usuarioId, secretoGuardado());
        int candidato = 0;
        String codigo;
        do {
            codigo = String.format(java.util.Locale.ROOT, "%06d", candidato++);
        } while (totp.verificar(secreto, codigo, Instant.now(), -1).isPresent());
        return codigo;
    }
}
