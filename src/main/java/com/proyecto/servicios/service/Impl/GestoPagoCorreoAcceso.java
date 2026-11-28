package com.proyecto.servicios.service.Impl;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import com.proyecto.servicios.exception.GestoPagoVerificacionException;

@Component
public class GestoPagoCorreoAcceso {
    private final JavaMailSender mailSender;
    private final String remitente;

    public GestoPagoCorreoAcceso(JavaMailSender mailSender,
            @Value("${spring.mail.username:}") String remitente) {
        this.mailSender = mailSender;
        this.remitente = remitente;
    }

    public void enviar(String destinatario, String codigo) {
        if (remitente.isBlank()) {
            throw GestoPagoVerificacionException.correoNoDisponible();
        }

        var correo = new SimpleMailMessage();
        correo.setFrom(remitente);
        correo.setTo(destinatario);
        correo.setSubject("Código de acceso a Gesto Pago");
        correo.setText("Tu código para iniciar sesión en Gesto Pago es " + codigo + ".\n"
                + "Úsalo antes de que termine la verificación. Si no lo solicitaste, ignora este correo.");
        try {
            mailSender.send(correo);
        } catch (MailException exception) {
            throw GestoPagoVerificacionException.correoNoDisponible();
        }
    }
}
