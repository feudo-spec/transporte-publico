-- usuarios-service
CREATE TABLE usuario (
    id_usuario       UUID         PRIMARY KEY,  -- lo genera auth-service
    cedula           VARCHAR(20)  NOT NULL UNIQUE,
    nombres          VARCHAR(80)  NOT NULL,
    apellidos        VARCHAR(80)  NOT NULL,
    correo           VARCHAR(120) NOT NULL UNIQUE,
    fecha_nacimiento DATE         NOT NULL CHECK (fecha_nacimiento >= DATE '1900-01-01'),
    telefono         VARCHAR(20),
    activo           BOOLEAN      NOT NULL DEFAULT TRUE,
    creado_en        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
