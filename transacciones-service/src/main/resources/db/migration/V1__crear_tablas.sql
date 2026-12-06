CREATE TABLE transaccion (
    id_transaccion   BIGSERIAL     PRIMARY KEY,
    id_operacion     UUID          NOT NULL UNIQUE,
    id_tarjeta       BIGINT        NOT NULL,
    id_usuario       UUID,
    tipo             VARCHAR(15)   NOT NULL,
    naturaleza       VARCHAR(10)   NOT NULL,
    monto            NUMERIC(10,2) NOT NULL,
    saldo_resultante NUMERIC(10,2) NOT NULL,
    id_referencia    VARCHAR(64)   NOT NULL,
    fecha_hora       TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_transaccion_tipo CHECK (tipo IN ('RECARGA', 'PASAJE')),
    CONSTRAINT ck_transaccion_naturaleza CHECK (naturaleza IN ('CREDITO', 'DEBITO'))
);

CREATE INDEX idx_transaccion_tarjeta_fecha ON transaccion (id_tarjeta, fecha_hora);

CREATE TABLE pago_pasaje (
    id_pago            BIGSERIAL    PRIMARY KEY,
    id_transaccion     BIGINT       NOT NULL UNIQUE REFERENCES transaccion (id_transaccion),
    sistema            VARCHAR(10),
    estacion_ruta      VARCHAR(80),
    tarifa_base        NUMERIC(6,2) NOT NULL,
    descuento_aplicado NUMERIC(6,2) NOT NULL,
    monto_cobrado      NUMERIC(6,2) NOT NULL
);
