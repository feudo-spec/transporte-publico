CREATE TABLE tarjeta (
    id_tarjeta           BIGSERIAL     PRIMARY KEY,
    numero_tarjeta       VARCHAR(20)   NOT NULL UNIQUE,
    id_usuario           UUID,
    saldo                NUMERIC(10,2) NOT NULL DEFAULT 0 CHECK (saldo >= 0),
    porcentaje_descuento NUMERIC(5,2)  NOT NULL DEFAULT 0 CHECK (porcentaje_descuento BETWEEN 0 AND 100),
    estado               VARCHAR(15)   NOT NULL DEFAULT 'ACTIVA' CHECK (estado IN ('ACTIVA', 'BLOQUEADA')),
    fecha_emision        DATE          NOT NULL DEFAULT CURRENT_DATE,
    fecha_vencimiento    DATE,
    version              INTEGER       NOT NULL DEFAULT 0
);

CREATE INDEX idx_tarjeta_usuario ON tarjeta (id_usuario);

CREATE TABLE outbox_evento (
    id_evento          UUID        PRIMARY KEY,
    id_tarjeta         BIGINT      NOT NULL REFERENCES tarjeta (id_tarjeta),
    tipo_evento        VARCHAR(40) NOT NULL,
    clave_idempotencia VARCHAR(64) NOT NULL UNIQUE,
    routing_key        VARCHAR(60) NOT NULL,
    payload            TEXT        NOT NULL,
    creado_en          TIMESTAMP WITH TIME ZONE NOT NULL,
    publicado_en       TIMESTAMP WITH TIME ZONE
);

CREATE INDEX idx_outbox_pendientes ON outbox_evento (publicado_en, creado_en);
