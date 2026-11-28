-- Datos de ejemplo de beneficios_db (ficticios; contraseña de todas las cuentas: Demo2026*). Solo para desarrollo.
BEGIN;

INSERT INTO beneficio (id, nombre, descripcion, porcentaje_descuento, vigencia_meses) VALUES
    ('40000000-0000-4000-8000-000000000001', 'Descuento estudiantil', 'Para estudiantes de centros educativos públicos o particulares.', 30, 12),
    ('40000000-0000-4000-8000-000000000002', 'Jubilados y tercera edad', 'Para personas jubiladas, pensionadas o de la tercera edad.', 50, 24),
    ('40000000-0000-4000-8000-000000000003', 'Personas con discapacidad', 'Para personas con certificación de discapacidad.', 40, 36);
INSERT INTO beneficio_requisito (beneficio_id, orden, descripcion) VALUES
    ('40000000-0000-4000-8000-000000000001', 1, 'Constancia de matrícula del periodo vigente'),
    ('40000000-0000-4000-8000-000000000001', 2, 'Cédula o carné juvenil'),
    ('40000000-0000-4000-8000-000000000002', 1, 'Cédula vigente'),
    ('40000000-0000-4000-8000-000000000002', 2, 'Carné de jubilado o resolución de pensión'),
    ('40000000-0000-4000-8000-000000000003', 1, 'Certificación oficial de discapacidad'),
    ('40000000-0000-4000-8000-000000000003', 2, 'Cédula vigente');
INSERT INTO solicitud_beneficio (id, beneficio_id, usuario_id, estado, documento_nombre, documento_tamano_bytes, fecha_solicitud, fecha_resolucion, vigente_hasta, motivo_rechazo) VALUES
    ('50000000-0000-4000-8000-000000000001', '40000000-0000-4000-8000-000000000001', '00000000-0000-4000-8000-000000000001', 'APROBADO', 'matricula-ana.pdf', 245000, CURRENT_TIMESTAMP - INTERVAL '6047823 seconds', CURRENT_TIMESTAMP - INTERVAL '5615823 seconds', CURRENT_TIMESTAMP + INTERVAL '25920000 seconds', NULL),
    ('50000000-0000-4000-8000-000000000002', '40000000-0000-4000-8000-000000000003', '00000000-0000-4000-8000-000000000001', 'RECHAZADO', 'certificacion.jpg', 812000, CURRENT_TIMESTAMP - INTERVAL '10367823 seconds', CURRENT_TIMESTAMP - INTERVAL '9935823 seconds', NULL, 'El documento adjunto no es legible.'),
    ('50000000-0000-4000-8000-000000000003', '40000000-0000-4000-8000-000000000002', '00000000-0000-4000-8000-000000000004', 'PENDIENTE', 'carne-jubilado.pdf', 390000, CURRENT_TIMESTAMP - INTERVAL '259023 seconds', NULL, NULL, NULL),
    ('50000000-0000-4000-8000-000000000004', '40000000-0000-4000-8000-000000000001', '00000000-0000-4000-8000-000000000002', 'PENDIENTE', 'constancia-luis.pdf', 158000, CURRENT_TIMESTAMP - INTERVAL '86223 seconds', NULL, NULL, NULL);

COMMIT;
