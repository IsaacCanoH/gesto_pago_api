CREATE TABLE gestopago_autenticadores_totp (
    usuario_id INTEGER PRIMARY KEY REFERENCES gestopago_usuarios(id) ON DELETE CASCADE,
    secreto_cifrado TEXT NOT NULL,
    activado BOOLEAN NOT NULL DEFAULT FALSE,
    ultimo_paso BIGINT NOT NULL DEFAULT -1,
    intentos_fallidos INTEGER NOT NULL DEFAULT 0 CHECK (intentos_fallidos BETWEEN 0 AND 5),
    bloqueado_hasta TIMESTAMP WITH TIME ZONE,
    id_verificacion UUID UNIQUE,
    verificacion_expira_en TIMESTAMP WITH TIME ZONE,
    configuracion_expira_en TIMESTAMP WITH TIME ZONE
);
