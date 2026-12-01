-- transacciones-service: historial unificado de recargas y pagos de pasaje
CREATE TABLE transaccion (
    id                 UUID          PRIMARY KEY DEFAULT gen_random_uuid(),
    evento_id          UUID          UNIQUE,  -- evita registrar dos veces el mismo evento
    tarjeta_id         UUID          NOT NULL,  -- ref. lógica a tarjetas_db.tarjetas
    usuario_id         UUID          NOT NULL,  -- dueño de la tarjeta
    tipo               VARCHAR(15)   NOT NULL CHECK (tipo IN ('RECARGA', 'PAGO_PASAJE')),
    fecha              TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    monto              NUMERIC(10,2) NOT NULL CHECK (monto >= 0),
    saldo_resultante   NUMERIC(10,2) NOT NULL CHECK (saldo_resultante >= 0),
    -- Solo recargas
    referencia_pago    VARCHAR(100)  UNIQUE,
    metodo_pago        VARCHAR(60),                     -- etiqueta enmascarada, p. ej. 'Visa •••• 4821'
    -- Solo pagos de pasaje
    medio              VARCHAR(10)   CHECK (medio IN ('METRO', 'METROBUS')),
    lugar              VARCHAR(100),                    -- estación (Metro) o ruta (Metrobus)
    tarifa_base        NUMERIC(10,2) CHECK (tarifa_base > 0),
    descuento_aplicado NUMERIC(10,2) CHECK (descuento_aplicado >= 0),

    CONSTRAINT chk_campos_por_tipo CHECK (
        (tipo = 'RECARGA'
            AND monto > 0
            AND num_nonnulls(referencia_pago, metodo_pago) = 2
            AND num_nonnulls(medio, lugar, tarifa_base, descuento_aplicado) = 0)
        OR
        (tipo = 'PAGO_PASAJE'
            AND num_nonnulls(medio, lugar, tarifa_base, descuento_aplicado) = 4
            AND num_nonnulls(referencia_pago, metodo_pago) = 0
            AND monto = tarifa_base - descuento_aplicado)
    )
);

CREATE INDEX idx_transaccion_tarjeta_fecha ON transaccion (tarjeta_id, fecha DESC);
