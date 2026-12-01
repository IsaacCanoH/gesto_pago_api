package com.proyecto.servicios.service.Impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.proyecto.servicios.entity.gestopago.GestoPagoCliente;
import com.proyecto.servicios.entity.gestopago.GestoPagoUsuario;
import com.proyecto.servicios.exception.GestoPagoCredencialesInvalidasException;
import com.proyecto.servicios.exception.GestoPagoVerificacionException;
import com.proyecto.servicios.model.gestopago.GestoPagoLoginResponse;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoClienteRepository;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoUsuarioRepository;
import com.proyecto.servicios.security.GestoPagoJwtService;
import com.proyecto.servicios.service.GestoPagoAuthService;
import com.proyecto.servicios.service.GestoPagoSesionService;

@EnabledIfEnvironmentVariable(named = "GESTOPAGO_TEST_DB_URL", matches = ".+")
@SpringBootTest(properties = {
        "gestopago.correo.api-key=",
        "gestopago.correo.initial-delay-ms=3600000",
        "gestopago.auth.id-distribuidor=1",
        "gestopago.auth.codigo-dispositivo=prueba",
        "gestopago.auth.password=prueba",
        "gestopago.jwt.secret=clave-de-pruebas-con-mas-de-32-caracteres",
        "gestopago.product.sync-cron=0 0 0 1 1 *",
        "gestopago.auth.refresh-cron=0 0 0 1 1 *",
        "gestopago.pago.confirm-initial-delay-ms=3600000",
        "gestopago.pago.manual-review-initial-delay-ms=3600000",
        "spring.cache.type=none",
        "spring.mail.username=remitente@example.test"
})
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class GestoPagoVerificacionLoginIntegrationTest {
    private static final String CORREO = "login-2fa@example.test";
    private static final String CONTRASENA = "ClaveDePrueba1!";
    private static final Pattern CODIGO_EN_CORREO = Pattern.compile("es ([0-9]{6})\\.");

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
    @Autowired private GestoPagoJwtService jwt;
    @Autowired private GestoPagoAuthService auth;
    @Autowired private GestoPagoSesionService sesiones;
    @MockBean private JavaMailSender mailSender;

    private JdbcTemplate db;
    private Integer usuarioId;

    @BeforeAll
    void crearUsuario() {
        db = new JdbcTemplate(dataSource);
        db.update("DELETE FROM gestopago_limites_solicitudes");
        var cliente = new GestoPagoCliente();
        cliente.setNombre("Prueba");
        cliente.setApellidoPaterno("Verificación");
        cliente.setApellidoMaterno("Integración");
        cliente.setFechaNacimiento(LocalDate.of(1990, 1, 1));
        cliente.setCurp("OTPI900101HDFABC01");
        cliente.setRfc("OTPI900101ABC");
        cliente.setSexo("HOMBRE");
        cliente.setNacionalidad("MEXICANA");
        cliente.setEstadoCivil("SOLTERO");
        cliente.setTelefonoMovil("5512345678");
        cliente.setOcupacion("Pruebas");
        cliente.setEmpresa("Escuela");
        cliente.setIngresoMensual(BigDecimal.TEN);

        var usuario = new GestoPagoUsuario();
        usuario.setCliente(clientes.save(cliente));
        usuario.setCorreo(CORREO);
        usuario.setPasswordHash(encoder.encode(CONTRASENA));
        usuarioId = usuarios.save(usuario).getId();
    }

    @BeforeEach
    void limpiarVerificacion() {
        db.update("DELETE FROM gestopago_limites_solicitudes");
        db.update("delete from gestopago_codigos_acceso where usuario_id = ?", usuarioId);
        db.update("delete from gestopago_reemplazos_sesion where usuario_id = ?", usuarioId);
        db.update("update gestopago_sesiones set revocada = true where usuario_id = ?", usuarioId);
    }

    @Test
    void soloEmiteJwtCuandoElCodigoEsValido() throws Exception {
        UUID id = iniciarSesion();
        String codigo = leerCodigoEnviado(1);
        String huella = db.queryForObject(
                "select huella from gestopago_codigos_acceso where usuario_id = ?", String.class, usuarioId);
        assertTrue(huella.matches("[a-f0-9]{64}"));
        assertNotEquals(codigo, huella);

        mvc.perform(post("/pagos/historial").header("Authorization", "Bearer " + id)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());

        var verificado = verificar(id, codigo).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andReturn();
        String token = json.readTree(verificado.getResponse().getContentAsByteArray()).at("/datos/token").asText();
        assertEquals(usuarioId, jwt.verificar(token));
        verificar(id, codigo).andExpect(status().isUnauthorized());
    }

    @Test
    void logoutRevocaLosAccesosDeLaMismaSesionYPersisteLaRevocacion() throws Exception {
        String token = sesiones.abrir(usuarioId).token();
        String otroToken = jwt.generar(usuarioId, jwt.verificarSesion(token).sesionId()).token();
        assertNotEquals(token, otroToken);

        mvc.perform(get("/cuentas/propias").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        String idExpirado = "expirado-" + UUID.randomUUID();
        db.update("insert into gestopago_tokens_revocados (id_token, expira_en) "
                + "values (?, now() - interval '1 second')", idExpirado);

        mvc.perform(post("/auth/logout").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.codigo").value(0));

        sesiones.cerrar(token);
        assertEquals(1, db.queryForObject(
                "select count(*) from gestopago_tokens_revocados where id_token = ?",
                Integer.class, jwt.verificarSesion(token).id()));
        assertEquals(0, db.queryForObject(
                "select count(*) from gestopago_tokens_revocados where id_token = ?",
                Integer.class, idExpirado));

        mvc.perform(get("/cuentas/propias").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/logout").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/cuentas/propias").header("Authorization", "Bearer " + otroToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rechazaTokensAnterioresSinSesionRegistrada() throws Exception {
        String token = JWT.create()
                .withIssuer("gestopago-api")
                .withSubject(usuarioId.toString())
                .withExpiresAt(Date.from(Instant.now().plusSeconds(60)))
                .sign(Algorithm.HMAC256("clave-de-pruebas-con-mas-de-32-caracteres"));

        mvc.perform(get("/cuentas/propias").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/logout").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/cuentas/propias").header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
        assertTrue(jwt.verificarSesion(token).id().startsWith("legacy-"));
    }

    @Test
    void refreshRotaElTokenYRevocaLaSesionSiSeReutilizaElAnterior() throws Exception {
        var inicial = sesiones.abrir(usuarioId);
        String huella = db.queryForObject(
                "select huella from gestopago_refresh_tokens where sesion_id = ?", String.class,
                jwt.verificarSesion(inicial.token()).sesionId());
        assertTrue(huella.matches("[a-f0-9]{64}"));
        assertNotEquals(inicial.refreshToken(), huella);

        var respuesta = refrescar(inicial.refreshToken()).andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store")).andReturn();
        var renovada = json.readTree(respuesta.getResponse().getContentAsByteArray()).get("datos");
        String siguienteRefresh = renovada.get("refreshToken").asText();
        String siguienteAcceso = renovada.get("token").asText();
        assertNotEquals(inicial.refreshToken(), siguienteRefresh);
        assertNotEquals(inicial.token(), siguienteAcceso);
        assertEquals(inicial.refreshExpiraEn(), Instant.parse(renovada.get("refreshExpiraEn").asText()));
        mvc.perform(get("/cuentas/propias").header("Authorization", "Bearer " + siguienteAcceso))
                .andExpect(status().isOk());

        refrescar(inicial.refreshToken()).andExpect(status().isUnauthorized());
        refrescar(siguienteRefresh).andExpect(status().isUnauthorized());
        mvc.perform(get("/cuentas/propias").header("Authorization", "Bearer " + siguienteAcceso))
                .andExpect(status().isUnauthorized());
        var nueva = sesiones.abrir(usuarioId);
        mvc.perform(get("/cuentas/propias").header("Authorization", "Bearer " + nueva.token()))
                .andExpect(status().isOk());
    }

    @Test
    void logoutRevocaTodosLosTokensDeLaSesionRenovada() throws Exception {
        var inicial = sesiones.abrir(usuarioId);
        var renovada = sesiones.renovar(inicial.refreshToken());
        mvc.perform(post("/auth/logout").header("Authorization", "Bearer " + inicial.token()))
                .andExpect(status().isOk());
        refrescar(renovada.refreshToken()).andExpect(status().isUnauthorized());
        mvc.perform(get("/cuentas/propias").header("Authorization", "Bearer " + renovada.token()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rechazaRefreshDeUnaSesionExpiradaODeUnUsuarioInactivo() throws Exception {
        var expirada = sesiones.abrir(usuarioId);
        db.update("update gestopago_sesiones set expira_en = now() - interval '1 second' where id = ?",
                jwt.verificarSesion(expirada.token()).sesionId());
        refrescar(expirada.refreshToken()).andExpect(status().isUnauthorized());

        var inactiva = sesiones.abrir(usuarioId);
        db.update("update gestopago_usuarios set activo = false where id = ?", usuarioId);
        try {
            refrescar(inactiva.refreshToken()).andExpect(status().isUnauthorized());
        } finally {
            db.update("update gestopago_usuarios set activo = true where id = ?", usuarioId);
        }
        refrescar(inactiva.refreshToken()).andExpect(status().isUnauthorized());
    }

    @Test
    void dosRefreshConcurrentesDetectanLaReutilizacion() throws Exception {
        var inicial = sesiones.abrir(usuarioId);
        var salida = new CountDownLatch(1);
        try (var ejecutor = Executors.newFixedThreadPool(2)) {
            var primero = ejecutor.submit(() -> renovarConcurrente(inicial.refreshToken(), salida));
            var segundo = ejecutor.submit(() -> renovarConcurrente(inicial.refreshToken(), salida));
            salida.countDown();
            var resultados = Arrays.asList(
                    primero.get(10, TimeUnit.SECONDS), segundo.get(10, TimeUnit.SECONDS));
            var emitidos = resultados.stream().filter(Objects::nonNull).toList();
            assertEquals(1, emitidos.size());
            refrescar(emitidos.get(0).refreshToken()).andExpect(status().isUnauthorized());
        }
    }

    private GestoPagoLoginResponse renovarConcurrente(String refresh, CountDownLatch salida)
            throws InterruptedException {
        salida.await();
        try {
            return sesiones.renovar(refresh);
        } catch (GestoPagoCredencialesInvalidasException exception) {
            return null;
        }
    }

    private ResultActions refrescar(String token) throws Exception {
        return mvc.perform(post("/auth/refresh")
                .header("Authorization", "Bearer acceso-expirado")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new RefreshDePrueba(token))));
    }

    private record RefreshDePrueba(String refreshToken) {
    }

    @Test
    void limitaReenviosEIntentosAunqueCambieElCodigo() throws Exception {
        UUID anterior = iniciarSesion();
        String codigoAnterior = leerCodigoEnviado(1);
        String erroneo = codigoAnterior.equals("000000") ? "000001" : "000000";
        verificar(anterior, erroneo).andExpect(status().isUnauthorized());
        verificar(anterior, erroneo).andExpect(status().isUnauthorized());

        reenviar(anterior).andExpect(status().isTooManyRequests());
        habilitarReenvio();
        UUID nuevo = leerId(reenviar(anterior).andExpect(status().isOk()));
        String codigoNuevo = leerCodigoEnviado(2);
        assertNotEquals(anterior, nuevo);
        assertNotEquals(codigoAnterior, codigoNuevo);
        verificar(anterior, codigoAnterior).andExpect(status().isUnauthorized());

        for (int intento = 0; intento < 3; intento++) {
            verificar(nuevo, codigoAnterior).andExpect(status().isUnauthorized());
        }
        verificar(nuevo, codigoNuevo).andExpect(status().isTooManyRequests());
        habilitarReenvio();
        reenviar(nuevo).andExpect(status().isTooManyRequests());
        db.update("update gestopago_codigos_acceso set expira_en = now() - interval '1 second' where usuario_id = ?",
                usuarioId);
        verificar(nuevo, codigoNuevo).andExpect(status().isUnauthorized());
        iniciarSesion();
    }

    @Test
    void conservaElCodigoAnteriorSiFallaElEnvio() throws Exception {
        UUID id = iniciarSesion();
        String codigo = leerCodigoEnviado(1);
        habilitarReenvio();
        doThrow(new MailSendException("fallo SMTP simulado")).when(mailSender).send(any(SimpleMailMessage.class));

        reenviar(id).andExpect(status().isServiceUnavailable());
        verificar(id, codigo).andExpect(status().isOk());
    }

    @Test
    void consumoConcurrenteSoloEmiteUnJwt() throws Exception {
        UUID id = iniciarSesion();
        String codigo = leerCodigoEnviado(1);
        var salida = new CountDownLatch(1);
        try (var ejecutor = Executors.newFixedThreadPool(2)) {
            var intentos = List.of(
                    ejecutor.submit(() -> verificarConcurrente(id, codigo, salida)),
                    ejecutor.submit(() -> verificarConcurrente(id, codigo, salida)));
            salida.countDown();
            int validaciones = 0;
            for (var intento : intentos) {
                if (intento.get(10, TimeUnit.SECONDS)) {
                    validaciones++;
                }
            }
            assertEquals(1, validaciones);
        }
    }

    private boolean verificarConcurrente(UUID id, String codigo, CountDownLatch salida) throws InterruptedException {
        salida.await();
        try {
            auth.verificarCodigo(id, codigo);
            return true;
        } catch (GestoPagoVerificacionException exception) {
            assertEquals(GestoPagoVerificacionException.Motivo.CODIGO_INVALIDO, exception.getMotivo());
            return false;
        }
    }

    private UUID iniciarSesion() throws Exception {
        return leerId(mvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new LoginDePrueba(CORREO, CONTRASENA))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.datos.token").doesNotExist())
                .andExpect(jsonPath("$.datos.reenviarDesde").exists()));
    }

    private ResultActions reenviar(UUID id) throws Exception {
        return mvc.perform(post("/auth/2fa/reenviar")
                .contentType(MediaType.APPLICATION_JSON).content("{\"idVerificacion\":\"" + id + "\"}"));
    }

    private ResultActions verificar(UUID id, String codigo) throws Exception {
        return mvc.perform(post("/auth/2fa/verificar")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(new VerificacionDePrueba(id, codigo))));
    }

    private UUID leerId(ResultActions resultado) throws Exception {
        byte[] contenido = resultado.andReturn().getResponse().getContentAsByteArray();
        return UUID.fromString(json.readTree(contenido).at("/datos/idVerificacion").asText());
    }

    private String leerCodigoEnviado(int cantidad) {
        var captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, times(cantidad)).send(captor.capture());
        var mensaje = captor.getValue();
        assertEquals(List.of(CORREO), List.of(mensaje.getTo()));
        var codigo = CODIGO_EN_CORREO.matcher(mensaje.getText());
        assertTrue(codigo.find());
        return codigo.group(1);
    }

    private void habilitarReenvio() {
        db.update("update gestopago_codigos_acceso set reenviar_desde = now() - interval '1 second' where usuario_id = ?",
                usuarioId);
    }

    private record LoginDePrueba(String correo, String contrasena) {
    }

    private record VerificacionDePrueba(UUID idVerificacion, String codigo) {
    }
}
