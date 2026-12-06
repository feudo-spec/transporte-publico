-- PayPal no permite guardar tarjetas en la cuenta sandbox, asi que cada recarga se aprueba en la ventana de PayPal.
-- El metodo de pago pasa a ser la cuenta PayPal con la que se pago (sin ultimos 4)
ALTER TABLE metodo_pago ALTER COLUMN ultimos_4 DROP NOT NULL;
ALTER TABLE metodo_pago DROP CONSTRAINT metodo_pago_token_pasarela_key;
ALTER TABLE metodo_pago ADD CONSTRAINT uk_metodo_pago_usuario_token UNIQUE (id_usuario, token_pasarela);
ALTER TABLE metodo_pago ALTER COLUMN alias TYPE VARCHAR(120);

-- el metodo se conoce cuando el usuario aprueba el pago
ALTER TABLE recarga ALTER COLUMN id_metodo_pago DROP NOT NULL;
ALTER TABLE recarga ADD COLUMN id_orden_pasarela VARCHAR(80) UNIQUE;
