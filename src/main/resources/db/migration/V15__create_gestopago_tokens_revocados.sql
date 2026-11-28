CREATE TABLE gestopago_tokens_revocados (
    id_token VARCHAR(80) PRIMARY KEY,
    expira_en TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_gestopago_tokens_revocados_expiracion
    ON gestopago_tokens_revocados (expira_en);
