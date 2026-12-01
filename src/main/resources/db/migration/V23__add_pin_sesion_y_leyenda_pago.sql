ALTER TABLE gestopago_sesiones ADD COLUMN pin_compras_hash VARCHAR(255);
ALTER TABLE gestopago_reemplazos_sesion ADD COLUMN pin_compras_hash VARCHAR(255);
ALTER TABLE gestopago_pagos ADD COLUMN leyenda_producto TEXT;
UPDATE gestopago_pagos pago SET leyenda_producto = producto.leyenda
    FROM gestopago_productos producto WHERE producto.id = pago.producto_id;
