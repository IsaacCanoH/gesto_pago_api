package com.proyecto.servicios.security;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import com.proyecto.servicios.config.GestoPagoTotpProperties;

class GestoPagoTotpCifradorTest {
    private GestoPagoTotpCifrador cifrador() {
        var properties = new GestoPagoTotpProperties();
        properties.setKey(Base64.getEncoder().encodeToString(new byte[32]));
        return new GestoPagoTotpCifrador(properties);
    }

    @Test
    void protegeElSecretoConNonceDistintoYLoVinculaAlUsuario() {
        var cifrador = cifrador();
        byte[] secreto = "12345678901234567890".getBytes(StandardCharsets.US_ASCII);
        String primero = cifrador.cifrar(7, secreto);
        assertNotEquals(primero, cifrador.cifrar(7, secreto));
        assertFalse(primero.contains(new String(secreto, StandardCharsets.US_ASCII)));
        assertArrayEquals(secreto, cifrador.descifrar(7, primero));
        assertThrows(IllegalStateException.class, () -> cifrador.descifrar(8, primero));
    }

    @Test
    void rechazaUnSecretoManipulado() {
        var cifrador = cifrador();
        byte[] cifrado = Base64.getDecoder().decode(cifrador.cifrar(7, new byte[20]).substring(3));
        cifrado[cifrado.length - 1] ^= 1;
        String manipulado = "v1:" + Base64.getEncoder().encodeToString(cifrado);
        assertThrows(IllegalStateException.class, () -> cifrador.descifrar(7, manipulado));
    }

    @Test
    void nuncaGuardaElSecretoSinUnaClaveValida() {
        var properties = new GestoPagoTotpProperties();
        var sinClave = new GestoPagoTotpCifrador(properties);
        assertThrows(IllegalStateException.class, () -> sinClave.cifrar(7, new byte[20]));
        properties.setKey("incorrecta");
        assertThrows(IllegalStateException.class, () -> new GestoPagoTotpCifrador(properties));
    }
}
