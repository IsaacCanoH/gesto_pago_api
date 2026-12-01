package com.proyecto.servicios.job;

import com.proyecto.servicios.service.GestoPagoComprobanteEnvioService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class GestoPagoComprobanteCorreoJob {
    private final GestoPagoComprobanteEnvioService envios;

    @Scheduled(scheduler = "comprobantesScheduler", fixedDelayString = "${gestopago.correo.interval-ms:15000}",
            initialDelayString = "${gestopago.correo.initial-delay-ms:15000}")
    public void enviarPendientes() {
        try {
            for (int enviados = 0; enviados < 5 && envios.enviarSiguiente(); enviados++) {}
        } catch (RuntimeException exception) {
            log.warn("No se pudo procesar la cola de comprobantes; tipo={}", exception.getClass().getSimpleName());
        }
    }
}
