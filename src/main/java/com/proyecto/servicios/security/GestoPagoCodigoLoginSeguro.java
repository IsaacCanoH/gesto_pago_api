package com.proyecto.servicios.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class GestoPagoCodigoLoginSeguro {
    private static final String HMAC = "HmacSHA256";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final SecretKeySpec llave;

    public GestoPagoCodigoLoginSeguro(@Value("${gestopago.jwt.secret}") String secreto) {
        llave = new SecretKeySpec(secreto.getBytes(StandardCharsets.UTF_8), HMAC);
    }

    public String generar() {
        return String.format(Locale.ROOT, "%06d", RANDOM.nextInt(1_000_000));
    }

    public String huella(UUID idVerificacion, String codigo) {
        try {
            Mac mac = Mac.getInstance(HMAC);
            mac.init(llave);
            String entrada = "gestopago:login-email:v1:" + idVerificacion + ":" + codigo;
            return HexFormat.of().formatHex(mac.doFinal(entrada.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("No fue posible proteger el código de acceso", exception);
        }
    }

    public boolean coincide(UUID idVerificacion, String codigo, String huellaGuardada) {
        if (huellaGuardada == null) {
            return false;
        }
        return MessageDigest.isEqual(
                huellaGuardada.getBytes(StandardCharsets.US_ASCII),
                huella(idVerificacion, codigo).getBytes(StandardCharsets.US_ASCII));
    }
}
