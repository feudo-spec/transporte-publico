-- Ejecutar una sola vez en la base de datos (Neon) antes de levantar el servicio.
CREATE TABLE metodos_pago (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    usuario_id UUID NOT NULL,
    tipo VARCHAR(20) NOT NULL,
    alias VARCHAR(50),
    referencia VARCHAR(100),
    activo BOOLEAN DEFAULT TRUE,
    fecha_creacion TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE recargas (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tarjeta_id UUID NOT NULL,
    usuario_id UUID NOT NULL,
    usuario_destino_id UUID,
    metodo_pago_id UUID NOT NULL,
    monto NUMERIC(10,2) NOT NULL,
    estado VARCHAR(20) DEFAULT 'APROBADA',
    referencia_pago VARCHAR(100) UNIQUE,
    fecha_recarga TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (metodo_pago_id) REFERENCES metodos_pago(id)
);

-- Datos iniciales
INSERT INTO metodos_pago (usuario_id, tipo, alias)
VALUES
('00000000-0000-4000-8000-000000000001', 'VISA', 'Visa Demo'),
('00000000-0000-4000-8000-000000000001', 'YAPPY', 'Yappy Demo');
