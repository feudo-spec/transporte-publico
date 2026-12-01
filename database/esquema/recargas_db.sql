-- recargas-service (parte de recargas-service/db/init.sql, con restricciones e índices)
CREATE TABLE metodos_pago (
    id             UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    usuario_id     UUID        NOT NULL,  -- ref. lógica a usuarios_db.usuario
    tipo           VARCHAR(20) NOT NULL CHECK (tipo IN ('VISA', 'MASTERCARD', 'YAPPY', 'ACH')),
    alias          VARCHAR(50),
    referencia     VARCHAR(100),                        -- token del proveedor; nunca el número real
    activo         BOOLEAN     NOT NULL DEFAULT TRUE,  -- FALSE = eliminado (baja lógica)
    fecha_creacion TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE recargas (
    id              UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    tarjeta_id      UUID          NOT NULL,  -- ref. lógica a tarjetas_db.tarjetas
    usuario_id      UUID          NOT NULL,  -- quien paga (puede ser el titular familiar)
    usuario_destino_id UUID,                  -- dueño de la tarjeta recargada (límite familiar)
    metodo_pago_id  UUID          NOT NULL REFERENCES metodos_pago (id),
    monto           NUMERIC(10,2) NOT NULL CHECK (monto > 0),
    estado          VARCHAR(20)   NOT NULL DEFAULT 'APROBADA' CHECK (estado IN ('APROBADA', 'RECHAZADA')),
    referencia_pago VARCHAR(100)  NOT NULL UNIQUE,
    fecha_recarga   TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_metodos_pago_usuario ON metodos_pago (usuario_id);
CREATE INDEX idx_recargas_usuario ON recargas (usuario_id, fecha_recarga DESC);
CREATE INDEX idx_recargas_tarjeta ON recargas (tarjeta_id, fecha_recarga);
CREATE INDEX idx_recargas_destino ON recargas (usuario_destino_id, fecha_recarga);
