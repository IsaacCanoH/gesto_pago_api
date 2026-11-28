package com.proyecto.servicios.security;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;
import com.proyecto.servicios.config.GestoPagoTotpProperties;

@Component
public class GestoPagoTotpCifrador {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final SecretKeySpec llave;

    public GestoPagoTotpCifrador(GestoPagoTotpProperties properties) {
        String configurada = properties.getKey();
        if (configurada == null || configurada.isBlank()) {
            llave = null;
            return;
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(configurada);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("GESTOPAGO_TOTP_KEY debe ser una clave Base64 de 32 bytes");
        }
        if (bytes.length != 32) {
            throw new IllegalStateException("GESTOPAGO_TOTP_KEY debe contener 32 bytes");
        }
        llave = new SecretKeySpec(bytes, "AES");
    }

    public String cifrar(Integer usuarioId, byte[] secreto) {
        comprobarConfiguracion();
        byte[] iv = new byte[12];
        RANDOM.nextBytes(iv);
        try {
            Cipher cipher = preparar(Cipher.ENCRYPT_MODE, usuarioId, iv);
            byte[] cifrado = cipher.doFinal(secreto);
            return "v1:" + Base64.getEncoder().encodeToString(
                    ByteBuffer.allocate(iv.length + cifrado.length).put(iv).put(cifrado).array());
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("No fue posible proteger el autenticador", exception);
        }
    }

    public byte[] descifrar(Integer usuarioId, String protegido) {
        comprobarConfiguracion();
        try {
            if (protegido == null || !protegido.startsWith("v1:")) throw new GeneralSecurityException();
            byte[] bytes = Base64.getDecoder().decode(protegido.substring(3));
            if (bytes.length < 29) throw new GeneralSecurityException();
            ByteBuffer buffer = ByteBuffer.wrap(bytes);
            byte[] iv = new byte[12];
            buffer.get(iv);
            byte[] cifrado = new byte[buffer.remaining()];
            buffer.get(cifrado);
            return preparar(Cipher.DECRYPT_MODE, usuarioId, iv).doFinal(cifrado);
        } catch (GeneralSecurityException | IllegalArgumentException exception) {
            throw new IllegalStateException("No fue posible leer el autenticador protegido", exception);
        }
    }

    private Cipher preparar(int modo, Integer usuarioId, byte[] iv) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(modo, llave, new GCMParameterSpec(128, iv));
        cipher.updateAAD(("gestopago:totp:v1:" + usuarioId).getBytes(StandardCharsets.UTF_8));
        return cipher;
    }

    private void comprobarConfiguracion() {
        if (llave == null) throw new IllegalStateException("Configura GESTOPAGO_TOTP_KEY para usar el autenticador");
    }
}
