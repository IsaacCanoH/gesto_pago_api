CREATE TABLE gestopago_limites_solicitudes (
    clave VARCHAR(64) PRIMARY KEY,
    solicitudes BIGINT NOT NULL CHECK (solicitudes > 0),
    expira_en TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_gestopago_limites_expiracion ON gestopago_limites_solicitudes (expira_en);
