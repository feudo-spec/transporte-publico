# beneficios-service

Servicio de beneficios y descuentos de la Plataforma Digital de Transporte Público.
Maneja el catálogo de tipos de beneficio, las solicitudes de los usuarios con su documento de soporte
y los beneficios asignados a cada tarjeta, con su vigencia.

Contrato de API: [docs/api-contracts/beneficios-service.md](../docs/api-contracts/beneficios-service.md)

## Tecnologías

Java 25, Spring Boot 4.0, Spring Security (resource server), Spring Data JPA, PostgreSQL, Flyway, RabbitMQ, Maven.

## Cómo funciona

1. El usuario pide un beneficio para una de sus tarjetas y adjunta un PDF, JPG o PNG de hasta 5 MB.
   Antes de guardar se le pregunta a tarjetas-service si la tarjeta existe y es suya.
2. El administrador revisa el documento y aprueba o rechaza.
3. Al aprobar se crea el beneficio asignado (desde hoy hasta hoy + vigencia del tipo) y se publica `BeneficioAprobado`
   para que tarjetas-service aplique el descuento.
4. Todos los días a las 00:05 (hora de Panamá) una tarea revisa los beneficios cuya fecha de fin ya pasó,
   los marca como `VENCIDO` y publica `BeneficioVencido`. El administrador también puede revocar uno antes de tiempo.

## Endpoints

| Método y ruta | Acceso | Descripción |
|---|---|---|
| `GET /api/beneficios/tipos` | USUARIO, ADMINISTRADOR | Catálogo de tipos (el usuario solo ve los activos) |
| `POST /api/beneficios/tipos` | ADMINISTRADOR | Crea un tipo |
| `PUT /api/beneficios/tipos/{id}` | ADMINISTRADOR | Modifica o desactiva un tipo |
| `POST /api/beneficios/solicitudes` | USUARIO | Solicita un beneficio (multipart con el documento) |
| `GET /api/beneficios/solicitudes/mias` | USUARIO, ADMINISTRADOR | Solicitudes propias |
| `GET /api/beneficios/solicitudes/{id}` | dueño, ADMINISTRADOR | Detalle de una solicitud |
| `GET /api/beneficios/solicitudes/{id}/documento` | dueño, ADMINISTRADOR | Descarga el documento |
| `GET /api/beneficios/solicitudes` | ADMINISTRADOR | Lista paginada, filtro por `estado` |
| `PUT /api/beneficios/solicitudes/{id}/resolucion` | ADMINISTRADOR | Aprueba o rechaza |
| `GET /api/beneficios/asignados/mios` | USUARIO, ADMINISTRADOR | Beneficios de mis tarjetas |
| `GET /api/beneficios/asignados` | ADMINISTRADOR | Lista paginada, filtros por `estado` e `idTarjeta` |
| `POST /api/beneficios/asignados/{id}/revocar` | ADMINISTRADOR | Revoca y publica `BeneficioVencido` |
| `GET /actuator/health` | público | Estado del servicio |
| `GET /actuator/prometheus` | público | Métricas para Prometheus |

## Cómo ejecutar en local

Requisitos: JDK 25 y Docker.

1. Levantar primero el compose de auth-service, porque este servicio usa su RabbitMQ y hace falta un token:

   ```bash
   cd ../auth-service
   docker compose -f docker-compose.dev.yml up -d
   ```

2. Levantar `beneficios_db` y el servicio:

   ```bash
   cd ../beneficios-service
   docker compose -f docker-compose.dev.yml up -d --build
   ```

   La base queda en el puerto 5435 del PC y el servicio en el 8086. Las tablas y los tres tipos iniciales
   (estudiantil, jubilados y discapacidad) los crea Flyway al arrancar. Los documentos se guardan en el volumen
   `beneficios_documentos`.

En el compose la validación de la tarjeta va apagada (`TARJETAS_VALIDAR=false`) porque tarjetas-service
todavía no tiene el endpoint que se necesita (sección 6 del contrato). Con la validación apagada se acepta
cualquier `idTarjeta`.

Para correrlo con Maven en vez de Docker, levanta solo la base (`docker compose -f docker-compose.dev.yml up -d postgres`)
y en PowerShell:

```powershell
$env:JWT_SECRET = "secreto-solo-para-desarrollo-local-0123456789"
$env:TARJETAS_VALIDAR = "false"
.\mvnw.cmd spring-boot:run
```

## Pruebas

```bash
./mvnw test        # en Windows: .\mvnw.cmd test
```

Usan H2 en memoria, un RabbitTemplate simulado y tarjetas-service simulado, no necesitan Docker.

## Probar a mano

Con los compose arriba, haz login en auth-service para tener el `accessToken` (ver el README de auth-service).
Para subir el archivo se usa `curl.exe`, que viene con Windows:

```powershell
$t = $tokens.accessToken
curl.exe -H "Authorization: Bearer $t" http://localhost:8086/api/beneficios/tipos
curl.exe -H "Authorization: Bearer $t" -F idTipoBeneficio=1 -F idTarjeta=42 -F "documento=@constancia.pdf;type=application/pdf" http://localhost:8086/api/beneficios/solicitudes
```

Para aprobar hace falta un token con rol `ADMINISTRADOR` (el administrador inicial de auth-service,
con `ADMIN_CORREO` y `ADMIN_PASSWORD`).

## Estructura

```
src/main/java/com/transporte/beneficios/
├── client/       Llamada a tarjetas-service
├── config/       Seguridad, JWT, RabbitMQ, reloj y cliente REST
├── controller/   Endpoints REST
├── dto/          Objetos de entrada y salida
├── entity/       Entidades JPA (TIPO_BENEFICIO, SOLICITUD_BENEFICIO, BENEFICIO_ASIGNADO)
├── exception/    Manejo de errores con el formato del contrato
├── messaging/    Publicación de eventos
├── repository/   Acceso a datos
├── security/     Respuestas 401 y 403
└── service/      Lógica de negocio, documentos y tarea de vencimiento
```
