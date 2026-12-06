INSERT INTO permiso (codigo, descripcion) VALUES
    ('ROL_ASIGNAR', 'Asignar roles a los usuarios');

INSERT INTO rol_permiso (id_rol, id_permiso)
SELECT r.id_rol, p.id_permiso FROM rol r, permiso p
WHERE r.nombre = 'ADMINISTRADOR'
  AND p.codigo = 'ROL_ASIGNAR';
