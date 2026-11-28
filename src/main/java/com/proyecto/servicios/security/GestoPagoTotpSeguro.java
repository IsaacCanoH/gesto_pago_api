package com.proyecto.servicios.security;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;
import java.util.OptionalLong;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

@Component
public class GestoPagoTotpSeguro {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final char[] BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".toCharArray();

    public byte[] generarSecreto() {
        byte[] secreto = new byte[20];
        RANDOM.nextBytes(secreto);
        return secreto;
    }

    public String claveConfiguracion(byte[] secreto) {
        StringBuilder resultado = new StringBuilder();
        int acumulado = 0;
        int bits = 0;
        for (byte valor : secreto) {
            acumulado = (acumulado << 8) | (valor & 255);
            bits += 8;
            while (bits >= 5) {
                bits -= 5;
                resultado.append(BASE32[(acumulado >>> bits) & 31]);
            }
        }
        if (bits > 0) resultado.append(BASE32[(acumulado << (5 - bits)) & 31]);
        return resultado.toString();
    }

    public String codigo(byte[] secreto, long paso) {
        try {
            Mac mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(secreto, "HmacSHA1"));
            byte[] hash = mac.doFinal(ByteBuffer.allocate(8).putLong(paso).array());
            int offset = hash[hash.length - 1] & 15;
            int numero = ((hash[offset] & 127) << 24)
                    | ((hash[offset + 1] & 255) << 16)
                    | ((hash[offset + 2] & 255) << 8)
                    | (hash[offset + 3] & 255);
            return String.format(Locale.ROOT, "%06d", numero % 1_000_000);
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("No fue posible verificar el autenticador", exception);
        }
    }

    public OptionalLong verificar(byte[] secreto, String codigo, Instant ahora, long ultimoPaso) {
        if (codigo == null || !codigo.matches("[0-9]{6}")) return OptionalLong.empty();
        long actual = ahora.getEpochSecond() / 30;
        byte[] recibido = codigo.getBytes(StandardCharsets.US_ASCII);
        for (long paso = actual - 1; paso <= actual + 1; paso++) {
            if (paso >= 0 && paso > ultimoPaso && MessageDigest.isEqual(
                    recibido, codigo(secreto, paso).getBytes(StandardCharsets.US_ASCII))) {
                return OptionalLong.of(paso);
            }
        }
        return OptionalLong.empty();
    }
}
