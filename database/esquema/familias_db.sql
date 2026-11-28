-- familia-service
CREATE TABLE grupo_familiar (
    id         UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    nombre     VARCHAR(60) NOT NULL,
    titular_id UUID        NOT NULL UNIQUE,  -- un grupo por titular
    creado_en  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE miembro_familiar (
    grupo_id               UUID          NOT NULL REFERENCES grupo_familiar (id) ON DELETE CASCADE,
    usuario_id             UUID          NOT NULL UNIQUE,  -- un usuario solo pertenece a un grupo
    parentesco             VARCHAR(10)   NOT NULL CHECK (parentesco IN ('HIJO', 'CONYUGE', 'PADRE', 'OTRO')),
    limite_mensual_recarga NUMERIC(10,2) NOT NULL CHECK (limite_mensual_recarga BETWEEN 1 AND 500),
    agregado_en            TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (grupo_id, usuario_id)
);
