-- beneficios-service
CREATE TABLE beneficio (
    id                   UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    nombre               VARCHAR(80)  NOT NULL UNIQUE,
    descripcion          VARCHAR(255) NOT NULL,
    porcentaje_descuento NUMERIC(5,2) NOT NULL CHECK (porcentaje_descuento > 0 AND porcentaje_descuento <= 100),
    vigencia_meses       SMALLINT     NOT NULL CHECK (vigencia_meses > 0)
);

CREATE TABLE beneficio_requisito (
    beneficio_id UUID         NOT NULL REFERENCES beneficio (id) ON DELETE CASCADE,
    orden        SMALLINT     NOT NULL,
    descripcion  VARCHAR(200) NOT NULL,
    PRIMARY KEY (beneficio_id, orden)
);

CREATE TABLE solicitud_beneficio (
    id                     UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    beneficio_id           UUID         NOT NULL REFERENCES beneficio (id),
    usuario_id             UUID         NOT NULL,  -- ref. lógica a usuarios_db.usuario
    estado                 VARCHAR(10)  NOT NULL DEFAULT 'PENDIENTE'
                                        CHECK (estado IN ('PENDIENTE', 'APROBADO', 'RECHAZADO')),
    documento_nombre       VARCHAR(255) NOT NULL,
    documento_tamano_bytes INTEGER      NOT NULL CHECK (documento_tamano_bytes BETWEEN 1 AND 5242880),
    documento_ruta         VARCHAR(500),                -- ubicación del archivo; el archivo no va en la BD
    fecha_solicitud        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_resolucion       TIMESTAMP WITH TIME ZONE,
    vigente_hasta          TIMESTAMP WITH TIME ZONE,
    motivo_rechazo         VARCHAR(200),

    CONSTRAINT chk_resolucion CHECK (
        (estado = 'PENDIENTE' AND num_nonnulls(fecha_resolucion, vigente_hasta, motivo_rechazo) = 0)
        OR (estado = 'APROBADO' AND num_nonnulls(fecha_resolucion, vigente_hasta) = 2 AND motivo_rechazo IS NULL)
        OR (estado = 'RECHAZADO' AND num_nonnulls(fecha_resolucion, motivo_rechazo) = 2 AND vigente_hasta IS NULL)
    )
);

-- Una sola solicitud pendiente por usuario y beneficio
CREATE UNIQUE INDEX uq_solicitud_pendiente ON solicitud_beneficio (usuario_id, beneficio_id)
    WHERE estado = 'PENDIENTE';
CREATE INDEX idx_solicitud_usuario ON solicitud_beneficio (usuario_id, fecha_solicitud DESC);
CREATE INDEX idx_solicitud_estado ON solicitud_beneficio (estado, fecha_solicitud);
