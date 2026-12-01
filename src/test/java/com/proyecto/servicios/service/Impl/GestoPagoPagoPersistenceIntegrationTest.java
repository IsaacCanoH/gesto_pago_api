package com.proyecto.servicios.service.Impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import com.proyecto.servicios.entity.gestopago.GestoPagoCliente;
import com.proyecto.servicios.entity.gestopago.GestoPagoCuenta;
import com.proyecto.servicios.entity.gestopago.GestoPagoEstadoPago;
import com.proyecto.servicios.entity.gestopago.GestoPagoPago;
import com.proyecto.servicios.entity.gestopago.GestoPagoProducto;
import com.proyecto.servicios.entity.gestopago.GestoPagoUsuario;
import com.proyecto.servicios.exception.GestoPagoSaldoInsuficienteException;
import com.proyecto.servicios.exception.GestoPagoCuentaNoEncontradaException;
import com.proyecto.servicios.model.gestopago.GestoPagoCuentaPropiaResponse;
import com.proyecto.servicios.exception.GestoPagoPinInvalidoException;
import com.proyecto.servicios.exception.GestoPagoPinNoConfiguradoException;
import com.proyecto.servicios.model.gestopago.GestoPagoFormularioTx;
import com.proyecto.servicios.model.gestopago.GestoPagoPagoHistorialRequest;
import com.proyecto.servicios.model.gestopago.GestoPagoReservaPagoCommand;
import com.proyecto.servicios.model.gestopago.GestoPagoRespuestaEnvio;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoClienteRepository;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoCuentaRepository;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoProductoRepository;
import com.proyecto.servicios.repositorys.gestopago.GestoPagoUsuarioRepository;
import com.proyecto.servicios.service.GestoPagoCuentaService;
import com.proyecto.servicios.service.GestoPagoEstadoPagoService;
import com.proyecto.servicios.service.GestoPagoReservaPagoService;
import com.proyecto.servicios.service.GestoPagoPinService;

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
        "spring.cache.type=none"
})
class GestoPagoPagoPersistenceIntegrationTest {
    @DynamicPropertySource
    static void baseDeDatos(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getenv("GESTOPAGO_TEST_DB_URL"));
        registry.add("spring.datasource.username", () -> System.getenv("GESTOPAGO_TEST_DB_USER"));
        registry.add("spring.datasource.password", () -> System.getenv("GESTOPAGO_TEST_DB_PASSWORD"));
    }

    @Autowired private GestoPagoClienteRepository clientes;
    @Autowired private GestoPagoUsuarioRepository usuarios;
    @Autowired private GestoPagoCuentaRepository cuentas;
    @Autowired private GestoPagoProductoRepository productos;
    @Autowired private GestoPagoReservaPagoService reservas;
    @Autowired private GestoPagoEstadoPagoService estados;
    @Autowired private GestoPagoCuentaService consultaCuentas;
    @Autowired private GestoPagoPinService pines;
    @Autowired private PasswordEncoder encoder;
    @Autowired private com.proyecto.servicios.service.GestoPagoSesionService sesiones;

    @Test
    void pagosConcurrentesNoGastanElMismoSaldoYLiquidacionNoDuplicaElDescuento() throws Exception {
        GestoPagoCliente cliente = guardarCliente("PAGI900101HDFABC01", "PAGI900101ABC");
        GestoPagoUsuario usuario = guardarUsuario(cliente, "pagos-integracion@example.com");

        GestoPagoProducto producto = new GestoPagoProducto();
        producto.setIdProducto(14302L);
        producto.setIdServicio(2284L);
        producto.setServicio("SERVICIO");
        producto.setProducto("PRODUCTO 100");
        producto.setTipoFront(1);
        producto.setTipoReferencia("a");
        producto.setPrecio(new BigDecimal("100.00"));
        productos.save(producto);

        GestoPagoCuenta cuenta = new GestoPagoCuenta();
        cuenta.setCliente(cliente);
        cuenta.setNumeroCuenta("00000000000000000001");
        cuenta.setSaldo(new BigDecimal("150.00"));
        cuenta = cuentas.save(cuenta);

        int usuarioId = usuario.getId();
        int cuentaId = cuenta.getId();
        GestoPagoCuenta inactiva = new GestoPagoCuenta();
        inactiva.setCliente(cliente);
        inactiva.setNumeroCuenta("00000000000000000002");
        inactiva.setSaldo(BigDecimal.ZERO);
        inactiva.setEstatus("INACTIVA");
        cuentas.save(inactiva);
        assertEquals(List.of(new GestoPagoCuentaPropiaResponse(cuentaId, "0001")),
                consultaCuentas.consultarCuentasPropias(usuarioId));

        var cuentasGestion = consultaCuentas.consultarCuentasParaGestion(usuarioId);
        assertEquals(List.of("ACTIVA", "INACTIVA"),
                cuentasGestion.stream().map(item -> item.estatus()).toList());
        assertEquals(List.of("0001", "0002"),
                cuentasGestion.stream().map(item -> item.ultimosDigitos()).toList());
        assertEquals(0, new BigDecimal("150.00").compareTo(cuentasGestion.get(0).saldo()));

        var comandoPorId = new GestoPagoReservaPagoCommand(null, 2284L, 14302L, 1,
                new BigDecimal("100.00"), "5512345678", null, cuentaId);
        assertThrows(GestoPagoPinNoConfiguradoException.class,
                () -> pines.validar(usuarioId, "123456"));
        sesiones.abrir(usuarioId, com.proyecto.servicios.model.gestopago.GestoPagoPlataforma.MOVIL, encoder.encode("123456"));
        usuarios.saveAndFlush(usuario);
        assertThrows(GestoPagoPinInvalidoException.class,
                () -> pines.validar(usuarioId, "000000"));
        assertEquals(1, usuarios.findById(usuarioId).orElseThrow().getPinIntentosFallidos());
        pines.validar(usuarioId, "123456");
        assertEquals(0, usuarios.findById(usuarioId).orElseThrow().getPinIntentosFallidos());

        CountDownLatch salida = new CountDownLatch(1);
        ExecutorService ejecutor = Executors.newFixedThreadPool(2);
        try {
            Future<GestoPagoPago> primero = ejecutor.submit(() -> {
                salida.await();
                return reservas.reservar(comando(), usuarioId);
            });
            Future<GestoPagoPago> segundo = ejecutor.submit(() -> {
                salida.await();
                return reservas.reservar(comandoPorId, usuarioId);
            });
            salida.countDown();

            GestoPagoPago aceptado;
            try {
                aceptado = primero.get(40, TimeUnit.SECONDS);
                ExecutionException error = assertThrows(ExecutionException.class,
                        () -> segundo.get(40, TimeUnit.SECONDS));
                assertEquals(GestoPagoSaldoInsuficienteException.class, error.getCause().getClass());
            } catch (ExecutionException e) {
                assertEquals(GestoPagoSaldoInsuficienteException.class, e.getCause().getClass());
                aceptado = segundo.get(40, TimeUnit.SECONDS);
            }

            GestoPagoCuenta despuesDeReserva = cuentas.findById(cuentaId).orElseThrow();
            assertEquals(0, despuesDeReserva.getSaldo().compareTo(new BigDecimal("150.00")));
            assertEquals(0, despuesDeReserva.getSaldoRetenido().compareTo(new BigDecimal("100.00")));

            var solicitudHistorial = new GestoPagoPagoHistorialRequest();
            solicitudHistorial.setTamanio(1);
            var pendiente = estados.consultarHistorial(usuarioId, solicitudHistorial).getContent().get(0);
            assertEquals(aceptado.getUpc(), pendiente.upc());
            assertEquals(GestoPagoEstadoPago.PENDIENTE, pendiente.estatus());

            estados.cancelarSinEnvio(aceptado.getId());
            GestoPagoCuenta liberada = cuentas.findById(cuentaId).orElseThrow();
            assertEquals(0, liberada.getSaldo().compareTo(new BigDecimal("150.00")));
            assertEquals(0, liberada.getSaldoRetenido().compareTo(BigDecimal.ZERO));

            GestoPagoPago nuevoPago = reservas.reservar(comando(), usuarioId);
            estados.iniciarEnvio(nuevoPago.getId(), new GestoPagoFormularioTx("random", "signed"));
            GestoPagoRespuestaEnvio confirmada = new GestoPagoRespuestaEnvio(
                    "01", "Aplicada", "tx-123", "auth-123");
            estados.registrarEnvio(nuevoPago.getId(), confirmada);
            estados.registrarEnvio(nuevoPago.getId(), confirmada);

            GestoPagoCuenta liquidada = cuentas.findById(cuentaId).orElseThrow();
            assertEquals(0, liquidada.getSaldo().compareTo(new BigDecimal("50.00")));
            assertEquals(0, liquidada.getSaldoRetenido().compareTo(BigDecimal.ZERO));
            var detalle = estados.consultar(nuevoPago.getUpc(), usuarioId);
            assertEquals(GestoPagoEstadoPago.EXITOSO, detalle.estatus());

            var historial = estados.consultarHistorial(usuarioId, solicitudHistorial);
            assertEquals(2, historial.getTotalElements());
            var compra = historial.getContent().get(0);
            assertEquals(nuevoPago.getUpc(), compra.upc());
            assertEquals("PRODUCTO 100", compra.producto());
            assertEquals(new BigDecimal("100.00"), compra.monto());
            assertEquals(detalle.fechaResolucion(), compra.fecha());
            assertEquals(detalle.fechaCreacion(), compra.fechaCreacion());
            assertEquals(GestoPagoEstadoPago.EXITOSO, compra.estatus());
            assertEquals(1, compra.tipoFront());

            var otroCliente = guardarCliente("PAGI900101HDFABC02", "PAGI900101ABD");
            var otroUsuario = guardarUsuario(otroCliente, "otro-pagos-integracion@example.com");
            assertTrue(estados.consultarHistorial(otroUsuario.getId(), solicitudHistorial).isEmpty());
            assertTrue(consultaCuentas.consultarCuentasPropias(otroUsuario.getId()).isEmpty());
            assertTrue(consultaCuentas.consultarCuentasParaGestion(otroUsuario.getId()).isEmpty());
            assertThrows(GestoPagoCuentaNoEncontradaException.class,
                    () -> reservas.reservar(comandoPorId, otroUsuario.getId()));

            solicitudHistorial.setPagina(1);
            var fallido = estados.consultarHistorial(usuarioId, solicitudHistorial).getContent().get(0);
            assertEquals(aceptado.getUpc(), fallido.upc());
            assertEquals(GestoPagoEstadoPago.FALLIDO, fallido.estatus());
        } finally {
            ejecutor.shutdownNow();
        }
    }

    @Test
    void desactivaLaCuentaPropiaSinSaldoYLaExcluyeDelSelectorDePagos() {
        var cliente = guardarCliente("CTAI900101HDFABC01", "CTAI900101ABC");
        var usuario = guardarUsuario(cliente, "cuenta-id@example.com");
        var otroCliente = guardarCliente("CTAI900101HDFABC02", "CTAI900101ABD");
        var otroUsuario = guardarUsuario(otroCliente, "cuenta-ajena@example.com");
        var cuenta = new GestoPagoCuenta();
        cuenta.setCliente(cliente);
        cuenta.setNumeroCuenta("00000000000000000003");
        cuenta.setSaldo(BigDecimal.ZERO);
        cuenta = cuentas.saveAndFlush(cuenta);
        int id = cuenta.getId();

        assertThrows(GestoPagoCuentaNoEncontradaException.class,
                () -> consultaCuentas.desactivarCuentaPorId(id, otroUsuario.getId()));
        assertEquals("ACTIVA", cuentas.findById(id).orElseThrow().getEstatus());

        consultaCuentas.desactivarCuentaPorId(id, usuario.getId());
        consultaCuentas.desactivarCuentaPorId(id, usuario.getId());

        assertEquals("INACTIVA", cuentas.findById(id).orElseThrow().getEstatus());
        assertTrue(consultaCuentas.consultarCuentasPropias(usuario.getId()).isEmpty());
        assertEquals("INACTIVA",
                consultaCuentas.consultarCuentasParaGestion(usuario.getId()).get(0).estatus());
        assertTrue(usuarios.findById(usuario.getId()).orElseThrow().isActivo());
    }

    private GestoPagoCliente guardarCliente(String curp, String rfc) {
        GestoPagoCliente cliente = new GestoPagoCliente();
        cliente.setNombre("Prueba");
        cliente.setApellidoPaterno("Pagos");
        cliente.setApellidoMaterno("Integracion");
        cliente.setFechaNacimiento(LocalDate.of(1990, 1, 1));
        cliente.setCurp(curp);
        cliente.setRfc(rfc);
        cliente.setSexo("HOMBRE");
        cliente.setNacionalidad("MEXICANA");
        cliente.setEstadoCivil("SOLTERO");
        cliente.setTelefonoMovil("5512345678");
        cliente.setOcupacion("Pruebas");
        cliente.setEmpresa("Escuela");
        cliente.setIngresoMensual(new BigDecimal("1000.00"));
        return clientes.save(cliente);
    }

    private GestoPagoUsuario guardarUsuario(GestoPagoCliente cliente, String correo) {
        GestoPagoUsuario usuario = new GestoPagoUsuario();
        usuario.setCliente(cliente);
        usuario.setCorreo(correo);
        usuario.setPasswordHash("hash-de-prueba");
        return usuarios.save(usuario);
    }

    private GestoPagoReservaPagoCommand comando() {
        return new GestoPagoReservaPagoCommand("00000000000000000001", 2284L, 14302L, 1,
                new BigDecimal("100.00"), "5512345678", null);
    }
}
