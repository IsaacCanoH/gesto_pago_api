ALTER TABLE gestopago_sesiones ADD COLUMN plataforma VARCHAR(12) NOT NULL DEFAULT 'DESCONOCIDA';
ALTER TABLE gestopago_sesiones ADD COLUMN sustituida BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE gestopago_sesiones SET revocada = TRUE WHERE expira_en <= CURRENT_TIMESTAMP;

WITH ordenadas AS (
    SELECT id, ROW_NUMBER() OVER (PARTITION BY usuario_id ORDER BY expira_en DESC, id DESC) AS posicion
    FROM gestopago_sesiones WHERE revocada = FALSE
)
UPDATE gestopago_sesiones SET revocada = TRUE, sustituida = TRUE
WHERE id IN (SELECT id FROM ordenadas WHERE posicion > 1);

CREATE UNIQUE INDEX uq_gestopago_sesion_activa_usuario
    ON gestopago_sesiones (usuario_id) WHERE revocada = FALSE;

CREATE TABLE gestopago_reemplazos_sesion (
    usuario_id INTEGER PRIMARY KEY REFERENCES gestopago_usuarios(id) ON DELETE CASCADE,
    huella VARCHAR(64) NOT NULL UNIQUE,
    sesion_anterior UUID NOT NULL REFERENCES gestopago_sesiones(id) ON DELETE CASCADE,
    plataforma VARCHAR(12) NOT NULL,
    expira_en TIMESTAMPTZ NOT NULL,
    consumido BOOLEAN NOT NULL DEFAULT FALSE
);
