CREATE TABLE gestopago_codigos_acceso (
    usuario_id          INTEGER PRIMARY KEY REFERENCES gestopago_usuarios(id) ON DELETE CASCADE,
    id_verificacion     UUID NOT NULL UNIQUE,
    huella              VARCHAR(64),
    expira_en           TIMESTAMP WITH TIME ZONE NOT NULL,
    reenviar_desde      TIMESTAMP WITH TIME ZONE NOT NULL,
    intentos_restantes  INTEGER NOT NULL CHECK (intentos_restantes BETWEEN 0 AND 5)
);
