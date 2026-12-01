CREATE TABLE metodos_pago (
    id             UUID         PRIMARY KEY,
    usuario_id     UUID         NOT NULL,
    tipo           VARCHAR(20)  NOT NULL,
    alias          VARCHAR(50),
    referencia     VARCHAR(100),
    activo         BOOLEAN      NOT NULL DEFAULT TRUE,
    fecha_creacion TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_metodos_pago_usuario ON metodos_pago (usuario_id);

CREATE TABLE recargas (
    id                 UUID          PRIMARY KEY,
    tarjeta_id         BIGINT        NOT NULL,
    usuario_id         UUID          NOT NULL,
    usuario_destino_id UUID,
    metodo_pago_id     UUID          NOT NULL REFERENCES metodos_pago (id),
    monto              NUMERIC(10,2) NOT NULL CHECK (monto > 0),
    estado             VARCHAR(20)   NOT NULL DEFAULT 'APROBADA' CHECK (estado IN ('APROBADA', 'RECHAZADA')),
    referencia_pago    VARCHAR(100)  UNIQUE,
    fecha_recarga      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_recargas_usuario ON recargas (usuario_id, fecha_recarga);
CREATE INDEX idx_recargas_destino ON recargas (usuario_destino_id, fecha_recarga);
