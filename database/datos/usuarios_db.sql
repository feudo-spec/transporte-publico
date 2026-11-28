-- Datos de ejemplo de usuarios_db (ficticios; contraseña de todas las cuentas: Demo2026*). Solo para desarrollo.
BEGIN;

INSERT INTO usuario (id_usuario, cedula, nombres, apellidos, correo, fecha_nacimiento, telefono, activo, creado_en) VALUES
    ('00000000-0000-4000-8000-000000000001', '8-123-456', 'Ana', 'Pérez', 'ana@correo.pa', '2001-04-12', '6123-4567', true, CURRENT_TIMESTAMP - INTERVAL '17279823 seconds'),
    ('00000000-0000-4000-8000-000000000002', '8-1010-2020', 'Luis', 'Pérez', 'luis@correo.pa', '2012-08-03', '6000-0000', true, CURRENT_TIMESTAMP - INTERVAL '17279823 seconds'),
    ('00000000-0000-4000-8000-000000000003', '8-1111-2222', 'Sofía', 'Pérez', 'sofia@correo.pa', '2014-01-25', '6000-0000', true, CURRENT_TIMESTAMP - INTERVAL '17279823 seconds'),
    ('00000000-0000-4000-8000-000000000004', '4-777-888', 'Mario', 'Gómez', 'mario@correo.pa', '1958-11-09', '6000-0000', true, CURRENT_TIMESTAMP - INTERVAL '17279823 seconds'),
    ('00000000-0000-4000-8000-000000000005', '2-345-678', 'Rosa', 'Castillo', 'rosa@correo.pa', '1990-06-30', '6000-0000', false, CURRENT_TIMESTAMP - INTERVAL '17279823 seconds'),
    ('00000000-0000-4000-8000-000000000006', '8-000-001', 'Admin', 'Demo', 'admin@correo.pa', '1985-01-01', '6000-0000', true, CURRENT_TIMESTAMP - INTERVAL '17279823 seconds');

COMMIT;
