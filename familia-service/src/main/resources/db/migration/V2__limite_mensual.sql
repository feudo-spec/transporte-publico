-- Solo los dependientes tienen límite; en el titular queda vacío.
ALTER TABLE familia_usuarios ADD COLUMN limite_mensual_recarga NUMERIC(10,2)
    CHECK (limite_mensual_recarga BETWEEN 1 AND 500);
