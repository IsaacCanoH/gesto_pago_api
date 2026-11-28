package com.proyecto.servicios.security;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class GestoPagoTotpSeguroTest {
    private final GestoPagoTotpSeguro totp = new GestoPagoTotpSeguro();
    private final byte[] secreto = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);

    @Test
    void coincideConLosVectoresSha1DeRfc6238EnSeisDigitos() {
        long[] segundos = {59, 1111111109, 1111111111, 1234567890, 2000000000, 20000000000L};
        String[] esperados = {"287082", "081804", "050471", "005924", "279037", "353130"};
        for (int i = 0; i < segundos.length; i++) {
            assertEquals(esperados[i], totp.codigo(secreto, segundos[i] / 30));
        }
    }

    @Test
    void codificaLaClaveBase32YConservaCerosIniciales() {
        assertEquals("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", totp.claveConfiguracion(secreto));
        assertEquals(37037036, totp.verificar(secreto, "081804", Instant.ofEpochSecond(1111111109), -1).orElseThrow());
        assertTrue(totp.verificar(secreto, "81804", Instant.ofEpochSecond(1111111109), -1).isEmpty());
    }

    @Test
    void aceptaSoloLaVentanaPermitidaYRechazaUnCodigoYaUtilizado() {
        Instant ahora = Instant.ofEpochSecond(1234567890);
        long paso = ahora.getEpochSecond() / 30;
        assertEquals(paso, totp.verificar(secreto, "005924", ahora, -1).orElseThrow());
        assertTrue(totp.verificar(secreto, "005924", ahora, paso).isEmpty());
        assertEquals(paso - 1, totp.verificar(secreto, totp.codigo(secreto, paso - 1), ahora, -1).orElseThrow());
        assertEquals(paso + 1, totp.verificar(secreto, totp.codigo(secreto, paso + 1), ahora, -1).orElseThrow());
        assertTrue(totp.verificar(secreto, totp.codigo(secreto, paso - 2), ahora, -1).isEmpty());
    }
}
