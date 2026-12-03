-- los metodos de pago anteriores no tienen token de PayPal y no sirven para cobrar,
-- asi que se crean las tablas de nuevo segun el modelo de datos
DROP TABLE recargas;
DROP TABLE metodos_pago;

CREATE TABLE metodo_pago (
    id_metodo_pago BIGSERIAL    PRIMARY KEY,
    id_usuario     UUID         NOT NULL,
    tipo           VARCHAR(20)  NOT NULL,
    alias          VARCHAR(40),
    ultimos_4      CHAR(4)      NOT NULL,
    token_pasarela VARCHAR(255) NOT NULL UNIQUE,
    activo         BOOLEAN      NOT NULL DEFAULT TRUE,
    fecha_creacion TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_metodo_pago_usuario ON metodo_pago (id_usuario);

CREATE TABLE recarga (
    id_recarga          UUID          PRIMARY KEY,
    id_usuario          UUID          NOT NULL,
    id_usuario_destino  UUID,
    id_tarjeta          BIGINT        NOT NULL,
    id_metodo_pago      BIGINT        NOT NULL REFERENCES metodo_pago (id_metodo_pago),
    monto               NUMERIC(10,2) NOT NULL CHECK (monto > 0),
    estado              VARCHAR(15)   NOT NULL CHECK (estado IN ('PENDIENTE', 'APROBADA', 'RECHAZADA')),
    referencia_pasarela VARCHAR(80)   UNIQUE,
    motivo_rechazo      VARCHAR(255),
    fecha_solicitud     TIMESTAMP     NOT NULL,
    fecha_confirmacion  TIMESTAMP
);

CREATE INDEX idx_recarga_usuario ON recarga (id_usuario, fecha_solicitud);
CREATE INDEX idx_recarga_destino ON recarga (id_usuario_destino, fecha_solicitud);
CREATE INDEX idx_recarga_pendiente ON recarga (estado) WHERE estado = 'PENDIENTE';
