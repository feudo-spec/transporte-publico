CREATE TABLE tipo_beneficio (
    id_tipo_beneficio    SERIAL       PRIMARY KEY,
    nombre               VARCHAR(60)  NOT NULL UNIQUE,
    porcentaje_descuento NUMERIC(5,2) NOT NULL CHECK (porcentaje_descuento > 0 AND porcentaje_descuento <= 100),
    requisitos           TEXT,
    vigencia_meses       SMALLINT     NOT NULL CHECK (vigencia_meses > 0),
    activo               BOOLEAN      NOT NULL DEFAULT TRUE
);

CREATE TABLE solicitud_beneficio (
    id_solicitud          BIGSERIAL    PRIMARY KEY,
    id_usuario            UUID         NOT NULL,
    id_tarjeta            BIGINT       NOT NULL,
    id_tipo_beneficio     INT          NOT NULL REFERENCES tipo_beneficio (id_tipo_beneficio),
    documento_soporte_url VARCHAR(255) NOT NULL,
    estado                VARCHAR(15)  NOT NULL,
    id_revisor            UUID,
    motivo_rechazo        VARCHAR(200),
    fecha_solicitud       TIMESTAMP WITH TIME ZONE NOT NULL,
    fecha_resolucion      TIMESTAMP WITH TIME ZONE
);

CREATE TABLE beneficio_asignado (
    id_asignacion     BIGSERIAL   PRIMARY KEY,
    id_solicitud      BIGINT      NOT NULL UNIQUE REFERENCES solicitud_beneficio (id_solicitud),
    id_tipo_beneficio INT         NOT NULL REFERENCES tipo_beneficio (id_tipo_beneficio),
    id_tarjeta        BIGINT      NOT NULL,
    fecha_inicio      DATE        NOT NULL,
    fecha_fin         DATE        NOT NULL,
    estado            VARCHAR(15) NOT NULL
);

CREATE INDEX idx_solicitud_usuario ON solicitud_beneficio (id_usuario);
CREATE INDEX idx_solicitud_tarjeta_estado ON solicitud_beneficio (id_tarjeta, estado);
CREATE INDEX idx_asignado_tarjeta_estado ON beneficio_asignado (id_tarjeta, estado);
CREATE INDEX idx_asignado_estado_fin ON beneficio_asignado (estado, fecha_fin);
