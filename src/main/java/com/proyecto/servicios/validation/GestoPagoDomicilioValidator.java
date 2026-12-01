package com.proyecto.servicios.validation;

import com.proyecto.servicios.entity.gestopago.GestoPagoDomicilio;
import com.proyecto.servicios.exception.GestoPagoClienteInvalidoException;
import com.proyecto.servicios.model.gestopago.GestoPagoDomicilioRequest;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.text.Normalizer;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Locale;

public class GestoPagoDomicilioValidator implements ConstraintValidator<GestoPagoDomicilioValido, GestoPagoDomicilioRequest> {
    @Override
    public boolean isValid(GestoPagoDomicilioRequest domicilio, ConstraintValidatorContext context) {
        if (domicilio == null) return true;
        var errores = errores(domicilio.getPais(), domicilio.getCodigoPostal(), campos(domicilio));
        if (errores.isEmpty()) return true;
        context.disableDefaultConstraintViolation();
        errores.forEach((campo, mensaje) -> context.buildConstraintViolationWithTemplate(mensaje)
                .addPropertyNode(campo).addConstraintViolation());
        return false;
    }

    public static void validar(GestoPagoDomicilioRequest domicilio) {
        if (domicilio != null) comprobar(errores(domicilio.getPais(), domicilio.getCodigoPostal(), campos(domicilio)));
    }

    public static void validar(GestoPagoDomicilio domicilio) {
        var campos = new LinkedHashMap<String, String>();
        campos.put("estado", domicilio.getEstado());
        campos.put("municipio", domicilio.getMunicipio());
        campos.put("colonia", domicilio.getColonia());
        campos.put("calle", domicilio.getCalle());
        campos.put("numeroExterior", domicilio.getNumeroExterior());
        campos.put("numeroInterior", domicilio.getNumeroInterior());
        comprobar(errores(domicilio.getPais(), domicilio.getCodigoPostal(), campos));
    }

    private static Map<String, String> campos(GestoPagoDomicilioRequest domicilio) {
        var campos = new LinkedHashMap<String, String>();
        campos.put("estado", domicilio.getEstado());
        campos.put("municipio", domicilio.getMunicipio());
        campos.put("colonia", domicilio.getColonia());
        campos.put("calle", domicilio.getCalle());
        campos.put("numeroExterior", domicilio.getNumeroExterior());
        campos.put("numeroInterior", domicilio.getNumeroInterior());
        return campos;
    }

    private static Map<String, String> errores(String pais, String codigoPostal, Map<String, String> campos) {
        var errores = new LinkedHashMap<String, String>();
        if (pais == null || pais.isBlank()) return errores;
        String normalizado = Normalizer.normalize(pais.strip(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
        boolean mexico = normalizado.equals("mexico") || normalizado.equals("mx");
        if (codigoPostal != null && !codigoPostal.isBlank()) {
            if (mexico && !codigoPostal.matches("[0-9]{5}")) {
                errores.put("codigoPostal", "debe tener exactamente 5 dígitos para México");
            } else if (!mexico && !codigoPostal.matches("[\\p{L}\\p{N}][\\p{L}\\p{N} -]{0,19}")) {
                errores.put("codigoPostal", "solo admite letras, números, espacios y guion, hasta 20 caracteres");
            }
        }
        if (!mexico) {
            campos.forEach((campo, valor) -> {
                if (valor != null && !valor.matches("[\\p{L}\\p{M}\\p{N} ]*")) {
                    errores.put(campo, "solo admite letras, números y espacios");
                }
            });
        }
        return errores;
    }

    private static void comprobar(Map<String, String> errores) {
        if (!errores.isEmpty()) {
            var error = errores.entrySet().iterator().next();
            throw new GestoPagoClienteInvalidoException(error.getKey() + ": " + error.getValue());
        }
    }
}
