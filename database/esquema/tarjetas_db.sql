-- tarjetas-service (compatible con la entidad Tarjeta, identificadores UUID)
CREATE TABLE tarjetas (
    id                   UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    id_tarjeta           BIGSERIAL     NOT NULL UNIQUE,     -- id numérico para eventos y beneficios
    numero_tarjeta       VARCHAR(50)   NOT NULL UNIQUE,
    usuario_id           UUID,                              -- ref. lógica a usuarios_db.usuario
    saldo                NUMERIC(10,2) NOT NULL DEFAULT 0 CHECK (saldo >= 0),
    estado               VARCHAR(20)   NOT NULL DEFAULT 'ACTIVA' CHECK (estado IN ('ACTIVA', 'BLOQUEADA')),
    porcentaje_descuento NUMERIC(5,2)  NOT NULL DEFAULT 0 CHECK (porcentaje_descuento BETWEEN 0 AND 100),
    version              INTEGER       NOT NULL DEFAULT 0,  -- bloqueo optimista
    alias                VARCHAR(30)   -- nuevo: usado por el frontend
);

CREATE INDEX idx_tarjetas_usuario ON tarjetas (usuario_id);
