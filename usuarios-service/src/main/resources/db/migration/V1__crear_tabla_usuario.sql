CREATE TABLE usuario (
    id_usuario       UUID         PRIMARY KEY,
    cedula           VARCHAR(20)  NOT NULL UNIQUE,
    nombres          VARCHAR(80)  NOT NULL,
    apellidos        VARCHAR(80)  NOT NULL,
    fecha_nacimiento DATE,
    correo           VARCHAR(120) NOT NULL UNIQUE,
    telefono         VARCHAR(20),
    estado           VARCHAR(15)  NOT NULL,
    fecha_registro   TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_usuario_estado ON usuario (estado);
