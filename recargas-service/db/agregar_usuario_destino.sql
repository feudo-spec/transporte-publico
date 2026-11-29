-- Ejecutar una sola vez en una base ya creada, antes de levantar el servicio (ddl-auto: validate).
ALTER TABLE recargas ADD COLUMN usuario_destino_id UUID;
CREATE INDEX idx_recargas_destino ON recargas (usuario_destino_id, fecha_recarga);
