CREATE TABLE gestopago_verificaciones_registro (
    correo VARCHAR(100) PRIMARY KEY,
    id_verificacion UUID NOT NULL UNIQUE,
    codigo_hash VARCHAR(255),
    enviado_en TIMESTAMPTZ NOT NULL,
    expira_en TIMESTAMPTZ NOT NULL,
    verificado_hasta TIMESTAMPTZ,
    intentos INTEGER NOT NULL DEFAULT 0 CHECK (intentos BETWEEN 0 AND 5),
    consumido BOOLEAN NOT NULL DEFAULT FALSE
);
