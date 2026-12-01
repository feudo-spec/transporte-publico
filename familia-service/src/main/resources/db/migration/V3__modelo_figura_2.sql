-- pasa las tablas al modelo de la Figura 2 de la Tarea 2 (GRUPO_FAMILIAR y MIEMBRO_GRUPO)

ALTER TABLE familias RENAME TO grupo_familiar;
ALTER TABLE grupo_familiar RENAME COLUMN id TO id_grupo;
ALTER TABLE grupo_familiar ALTER COLUMN nombre SET DATA TYPE VARCHAR(80);
ALTER TABLE grupo_familiar ADD COLUMN id_usuario_titular UUID;
ALTER TABLE grupo_familiar ADD COLUMN estado VARCHAR(15) DEFAULT 'ACTIVO' NOT NULL;

ALTER TABLE familia_usuarios RENAME TO miembro_grupo;
ALTER TABLE miembro_grupo RENAME COLUMN id TO id_miembro;
ALTER TABLE miembro_grupo RENAME COLUMN familia_id TO id_grupo;
ALTER TABLE miembro_grupo RENAME COLUMN usuario_id TO id_usuario;
ALTER TABLE miembro_grupo RENAME COLUMN limite_mensual_recarga TO limite_recarga_mes;
ALTER TABLE miembro_grupo ADD COLUMN parentesco VARCHAR(30);
ALTER TABLE miembro_grupo ADD COLUMN rol_en_grupo VARCHAR(15);
ALTER TABLE miembro_grupo ADD COLUMN fecha_alta DATE DEFAULT CURRENT_DATE NOT NULL;

UPDATE miembro_grupo SET rol_en_grupo = CASE WHEN es_titular THEN 'TITULAR' ELSE 'DEPENDIENTE' END;
UPDATE miembro_grupo SET parentesco = 'OTRO' WHERE rol_en_grupo = 'DEPENDIENTE';
UPDATE grupo_familiar SET id_usuario_titular = (
    SELECT m.id_usuario FROM miembro_grupo m
    WHERE m.id_grupo = grupo_familiar.id_grupo AND m.rol_en_grupo = 'TITULAR');

ALTER TABLE miembro_grupo ALTER COLUMN rol_en_grupo SET NOT NULL;
ALTER TABLE miembro_grupo DROP COLUMN es_titular;
ALTER TABLE miembro_grupo ADD CONSTRAINT ck_miembro_rol CHECK (rol_en_grupo IN ('TITULAR', 'DEPENDIENTE'));
ALTER TABLE miembro_grupo ADD CONSTRAINT ck_miembro_parentesco
    CHECK (parentesco IN ('HIJO', 'CONYUGE', 'PADRE_MADRE', 'HERMANO', 'OTRO'));
ALTER TABLE grupo_familiar ALTER COLUMN id_usuario_titular SET NOT NULL;

ALTER INDEX idx_familia_usuarios_familia RENAME TO idx_miembro_grupo_grupo;
