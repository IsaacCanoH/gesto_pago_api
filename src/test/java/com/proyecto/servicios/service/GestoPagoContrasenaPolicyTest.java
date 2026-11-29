package com.proyecto.servicios.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.proyecto.servicios.exception.GestoPagoContrasenaInvalidaException;

class GestoPagoContrasenaPolicyTest {
    @Test
    void aceptaOchoCaracteresConTodosLosRequisitos() {
        for (String contrasena : List.of("Abcd12!A", "Ábcd12!A", " Abcd1! ")) {
            assertDoesNotThrow(() -> GestoPagoContrasenaPolicy.validar(contrasena));
        }
    }

    @Test
    void rechazaLongitudDistintaDeOcho() {
        assertThrows(GestoPagoContrasenaInvalidaException.class,
                () -> GestoPagoContrasenaPolicy.validar(null));
        for (String contrasena : List.of("", "Abcd1!A", "Abcd12!A9", "A".repeat(65) + "a1!", "Á".repeat(40) + "a1!")) {
            assertThrows(GestoPagoContrasenaInvalidaException.class,
                    () -> GestoPagoContrasenaPolicy.validar(contrasena), contrasena);
        }
    }

    @Test
    void rechazaCadaRequisitoFaltanteYSaltosDeLinea() {
        for (String contrasena : List.of("abcd12!a", "ABCD12!A", "Abcdef!A", "Abcde12A",
                "Abcd1!A\n", "Abcd1!A\u0085", "Abcd1!A\u2028", "Abcd1!A\u2029")) {
            assertThrows(GestoPagoContrasenaInvalidaException.class,
                    () -> GestoPagoContrasenaPolicy.validar(contrasena), contrasena);
        }
    }
}
