CREATE TABLE gestopago_sesiones (
    id UUID PRIMARY KEY,
    usuario_id INTEGER NOT NULL REFERENCES gestopago_usuarios(id) ON DELETE CASCADE,
    expira_en TIMESTAMP WITH TIME ZONE NOT NULL,
    revocada BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX idx_gestopago_sesiones_expiracion ON gestopago_sesiones (expira_en);

CREATE TABLE gestopago_refresh_tokens (
    huella VARCHAR(64) PRIMARY KEY,
    sesion_id UUID NOT NULL REFERENCES gestopago_sesiones(id) ON DELETE CASCADE,
    consumido BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX idx_gestopago_refresh_sesion ON gestopago_refresh_tokens (sesion_id);
