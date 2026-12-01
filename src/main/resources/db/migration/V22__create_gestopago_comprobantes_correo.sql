CREATE TABLE gestopago_comprobantes_correo (
    pago_id BIGINT PRIMARY KEY REFERENCES gestopago_pagos(id),
    destinatario VARCHAR(100) NOT NULL,
    asunto VARCHAR(180) NOT NULL,
    html TEXT NOT NULL,
    texto TEXT NOT NULL,
    clave_idempotencia UUID NOT NULL UNIQUE,
    intentos INTEGER NOT NULL DEFAULT 0 CHECK (intentos BETWEEN 0 AND 5),
    proximo_intento TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    bloqueo_hasta TIMESTAMPTZ,
    token_bloqueo UUID,
    primer_intento TIMESTAMPTZ,
    enviado_en TIMESTAMPTZ,
    id_mensaje VARCHAR(255),
    ultimo_codigo_error INTEGER,
    detenido BOOLEAN NOT NULL DEFAULT FALSE,
    fecha_creacion TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_comprobantes_correo_pendientes
    ON gestopago_comprobantes_correo (proximo_intento, pago_id)
    WHERE enviado_en IS NULL AND detenido = FALSE AND intentos < 5;
