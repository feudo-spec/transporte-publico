-- Datos de ejemplo de auth_db (ficticios; contraseña de todas las cuentas: Demo2026*). Solo para desarrollo.
-- Ejecutar después de las migraciones Flyway de auth-service.
BEGIN;

INSERT INTO credencial (id_usuario, correo, password_hash, estado, fecha_creacion) VALUES
    ('00000000-0000-4000-8000-000000000001', 'ana@correo.pa', '$2b$10$vCibKWIsaY3O41TslhgYbuaNqblNbYy5DObsRIqve4bjXCZ7b7x6O', 'ACTIVO', CURRENT_TIMESTAMP - INTERVAL '17279823 seconds'),
    ('00000000-0000-4000-8000-000000000002', 'luis@correo.pa', '$2b$10$vCibKWIsaY3O41TslhgYbuaNqblNbYy5DObsRIqve4bjXCZ7b7x6O', 'ACTIVO', CURRENT_TIMESTAMP - INTERVAL '17279823 seconds'),
    ('00000000-0000-4000-8000-000000000003', 'sofia@correo.pa', '$2b$10$vCibKWIsaY3O41TslhgYbuaNqblNbYy5DObsRIqve4bjXCZ7b7x6O', 'ACTIVO', CURRENT_TIMESTAMP - INTERVAL '17279823 seconds'),
    ('00000000-0000-4000-8000-000000000004', 'mario@correo.pa', '$2b$10$vCibKWIsaY3O41TslhgYbuaNqblNbYy5DObsRIqve4bjXCZ7b7x6O', 'ACTIVO', CURRENT_TIMESTAMP - INTERVAL '17279823 seconds'),
    ('00000000-0000-4000-8000-000000000005', 'rosa@correo.pa', '$2b$10$vCibKWIsaY3O41TslhgYbuaNqblNbYy5DObsRIqve4bjXCZ7b7x6O', 'DESACTIVADO', CURRENT_TIMESTAMP - INTERVAL '17279823 seconds'),
    ('00000000-0000-4000-8000-000000000006', 'admin@correo.pa', '$2b$10$vCibKWIsaY3O41TslhgYbuaNqblNbYy5DObsRIqve4bjXCZ7b7x6O', 'ACTIVO', CURRENT_TIMESTAMP - INTERVAL '17279823 seconds');
INSERT INTO credencial_rol (id_credencial, id_rol)
SELECT c.id_credencial, r.id_rol FROM credencial c, rol r WHERE c.correo = 'ana@correo.pa' AND r.nombre = 'USUARIO';
INSERT INTO credencial_rol (id_credencial, id_rol)
SELECT c.id_credencial, r.id_rol FROM credencial c, rol r WHERE c.correo = 'luis@correo.pa' AND r.nombre = 'USUARIO';
INSERT INTO credencial_rol (id_credencial, id_rol)
SELECT c.id_credencial, r.id_rol FROM credencial c, rol r WHERE c.correo = 'sofia@correo.pa' AND r.nombre = 'USUARIO';
INSERT INTO credencial_rol (id_credencial, id_rol)
SELECT c.id_credencial, r.id_rol FROM credencial c, rol r WHERE c.correo = 'mario@correo.pa' AND r.nombre = 'USUARIO';
INSERT INTO credencial_rol (id_credencial, id_rol)
SELECT c.id_credencial, r.id_rol FROM credencial c, rol r WHERE c.correo = 'rosa@correo.pa' AND r.nombre = 'USUARIO';
INSERT INTO credencial_rol (id_credencial, id_rol)
SELECT c.id_credencial, r.id_rol FROM credencial c, rol r WHERE c.correo = 'admin@correo.pa' AND r.nombre = 'ADMINISTRADOR';

COMMIT;
