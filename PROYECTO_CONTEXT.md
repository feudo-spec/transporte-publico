Proyecto: Sistema de Transporte Público
Arquitectura
Microservicios desarrollados en:

Java 21
Spring Boot 3
PostgreSQL (Supabase)
Spring Data JPA
OpenFeign
RabbitMQ
Maven
Microservicios
auth-service
usuarios-service
tarjetas-service
recargas-service
beneficios-service
familia-service
transacciones-service
Responsabilidades de tarjetas-service
Asociar tarjetas
Consultar tarjetas
Consultar saldo
Acreditar saldo
Debitar saldo por uso
Aplicar descuentos
Publicar evento SaldoActualizado
Consumir BeneficioAprobado
Consumir BeneficioVencido
Estructura del proyecto
src/main/java/com/proyecto/tarjetas

controller
dto
entity
repository
service
Tabla tarjetas
CREATE TABLE tarjetas(
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    numero_tarjeta VARCHAR(50) UNIQUE NOT NULL,
    usuario_id UUID,
    saldo NUMERIC(10,2),
    estado VARCHAR(20),
    porcentaje_descuento NUMERIC(5,2),
    version INT
);
Entidad Tarjeta
Campos:

id
numeroTarjeta
usuarioId
saldo
estado
porcentajeDescuento
version
Endpoints requeridos
POST /api/tarjetas

GET /api/tarjetas

GET /api/tarjetas/{id}

POST /api/tarjetas/acreditar

POST /api/tarjetas/{numero}/usos

GET /api/tarjetas/{id}/saldo

Base de datos
Supabase PostgreSQL

Requisitos
Lombok
Constructor Injection
JpaRepository
DTOs
RestController
Service Layer
Repository Layer


# Responsabilidades de recargas-service

- Administrar métodos de pago
- Registrar recargas de saldo
- Simular aprobación de pagos
- Generar referencias de recarga
- Comunicarse con tarjetas-service mediante OpenFeign
- Solicitar acreditación de saldo
- Consultar historial de recargas
- Mantener registro de recargas realizadas

# Estructura del proyecto

src/main/java/com/proyecto/recargas

- controller
- dto
- entity
- repository
- service
- exception
- feign

# Tabla metodos_pago

CREATE TABLE metodos_pago (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    usuario_id UUID NOT NULL,

    tipo VARCHAR(20) NOT NULL,

    alias VARCHAR(50),

    referencia VARCHAR(100),

    activo BOOLEAN DEFAULT TRUE,

    fecha_creacion TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

# Datos iniciales

INSERT INTO metodos_pago
(usuario_id, tipo, alias)
VALUES
('00000000-0000-4000-8000-000000000001', 'VISA', 'Visa Demo'),
('00000000-0000-4000-8000-000000000001', 'YAPPY', 'Yappy Demo');

# Tabla recargas

CREATE TABLE recargas (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    tarjeta_id UUID NOT NULL,

    usuario_id UUID NOT NULL,

    metodo_pago_id UUID NOT NULL,

    monto NUMERIC(10,2) NOT NULL,

    estado VARCHAR(20) DEFAULT 'APROBADA',

    referencia_pago VARCHAR(100) UNIQUE,

    fecha_recarga TIMESTAMP DEFAULT CURRENT_TIMESTAMP,

    FOREIGN KEY (metodo_pago_id)
        REFERENCES metodos_pago(id)
);

# Entidad MetodoPago

Campos:

- id
- usuarioId
- tipo
- alias
- referencia
- activo
- fechaCreacion

# Entidad Recarga

Campos:

- id
- tarjetaId
- usuarioId
- metodoPagoId
- monto
- estado
- referenciaPago
- fechaRecarga

# Integración con tarjetas-service

Existe un microservicio externo llamado tarjetas-service.

Endpoint:

POST /api/tarjetas/acreditar

Request:

{
    "tarjetaId": "10000000-0000-4000-8000-000000000001",
    "monto": 5.00
}

Response:

{
    "tarjetaId": "10000000-0000-4000-8000-000000000001",
    "saldoAnterior": 10.00,
    "montoRecargado": 5.00,
    "saldoNuevo": 15.00
}

La comunicación debe realizarse mediante OpenFeign.

# Endpoints requeridos

POST /api/metodos-pago

GET /api/metodos-pago

GET /api/metodos-pago/usuario/{usuarioId}

POST /api/recargas

GET /api/recargas

GET /api/recargas/{id}

GET /api/recargas/usuario/{usuarioId}

# Flujo de recarga

1. Usuario selecciona método de pago.
2. Se valida que el método exista.
3. Se simula aprobación de pago.
4. Se genera referencia única.

Ejemplo:

REC-1700000000000

5. Se llama a tarjetas-service.
6. Se acredita saldo.
7. Se guarda la recarga.
8. Se devuelve respuesta al cliente.

# Base de datos

PostgreSQL (Neon)

# Requisitos

- Lombok
- Constructor Injection
- JpaRepository
- DTOs
- RestController
- Service Layer
- Repository Layer
- OpenFeign
- Manejo global de excepciones

# Regla temporal del proyecto

Los métodos de pago son simulados.

No se requiere integración real con:

- Visa
- Mastercard
- Yappy
- ACH

Las recargas se considerarán aprobadas automáticamente durante el desarrollo del proyecto.