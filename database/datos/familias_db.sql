-- Datos de ejemplo de familias_db (ficticios; contraseña de todas las cuentas: Demo2026*). Solo para desarrollo.
BEGIN;

INSERT INTO grupo_familiar (id, nombre, titular_id) VALUES
    ('60000000-0000-4000-8000-000000000001', 'Familia Pérez', '00000000-0000-4000-8000-000000000001');
INSERT INTO miembro_familiar (grupo_id, usuario_id, parentesco, limite_mensual_recarga) VALUES
    ('60000000-0000-4000-8000-000000000001', '00000000-0000-4000-8000-000000000002', 'HIJO', 30.00);

COMMIT;
