CREATE TABLE familias (
    id             BIGSERIAL                PRIMARY KEY,
    nombre         VARCHAR(60)              NOT NULL,
    fecha_creacion TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE TABLE familia_usuarios (
    id         BIGSERIAL PRIMARY KEY,
    familia_id BIGINT    NOT NULL REFERENCES familias (id) ON DELETE CASCADE,
    usuario_id UUID      NOT NULL UNIQUE, -- un usuario pertenece a una sola familia
    es_titular BOOLEAN   NOT NULL
);

CREATE INDEX idx_familia_usuarios_familia ON familia_usuarios (familia_id);
