ALTER TABLE gestopago_pagos
    ALTER COLUMN mensaje_proveedor TYPE TEXT,
    ADD COLUMN detalle_comunicacion TEXT,
    ADD COLUMN codigo_http_proveedor INTEGER;
