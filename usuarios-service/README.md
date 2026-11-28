# usuarios-service

Servicio de perfiles de usuario de la Plataforma Digital de Transporte Público.
Guarda los datos personales (tabla `USUARIO`) y permite al administrador consultar y desactivar usuarios.
No maneja contraseñas ni tokens: valida los JWT que emite auth-service.

Contrato de API: [docs/api-contracts/usuarios-service.md](../docs/api-contracts/usuarios-service.md)

## Tecnologías

Java 25, Spring Boot 4.0, Spring Security (resource server), Spring Data JPA, PostgreSQL, Flyway, RabbitMQ, Maven.

## Endpoints

| Método y ruta | Acceso | Descripción |
|---|---|---|
| `GET /api/usuarios/me` | USUARIO, ADMINISTRADOR | Perfil del usuario del token |
| `PUT /api/usuarios/me` | USUARIO, ADMINISTRADOR | Actualiza nombres, apellidos, fecha de nacimiento y teléfono |
| `GET /api/usuarios` | ADMINISTRADOR | Lista paginada, filtros por `cedula` y `estado` |
| `GET /api/usuarios/{idUsuario}` | ADMINISTRADOR | Consulta un usuario |
| `POST /api/usuarios/{idUsuario}/desactivar` | ADMINISTRADOR | Desactiva y publica `UsuarioDesactivado` |
| `GET /internal/usuarios/cedula/{cedula}` | token válido | Búsqueda interna para familia-service (no pasa por la Gateway) |
| `GET /actuator/health` | público | Estado del servicio |
| `GET /actuator/prometheus` | público | Métricas para Prometheus |

## Eventos

- Consume `UsuarioRegistrado` (cola `usuarios.usuario-registrado`) y crea el perfil.
  Si la cédula o el correo ya existen, el mensaje pasa a `usuarios.usuario-registrado.dlq`.
- Publica `UsuarioDesactivado` (routing key `usuario.desactivado`).

## Cómo ejecutar en local

Requisitos: JDK 25 y Docker.

1. Levantar primero el compose de auth-service, porque este servicio usa su RabbitMQ:

   ```bash
   cd ../auth-service
   docker compose -f docker-compose.dev.yml up -d
   ```

2. Levantar `usuarios_db` y el servicio:

   ```bash
   cd ../usuarios-service
   docker compose -f docker-compose.dev.yml up -d --build
   ```

   La base queda en el puerto 5434 del PC y el servicio en el 8082. Las tablas las crea Flyway al arrancar.

Para correrlo con Maven en vez de Docker, levanta solo la base (`docker compose -f docker-compose.dev.yml up -d postgres`)
y en PowerShell:

```powershell
$env:JWT_SECRET = "secreto-solo-para-desarrollo-local-0123456789"
.\mvnw.cmd spring-boot:run
```

El `JWT_SECRET` tiene que ser el mismo que usa auth-service, si no los tokens dan 401.

## Pruebas

```bash
./mvnw test        # en Windows: .\mvnw.cmd test
```

Usan H2 en memoria y un RabbitTemplate simulado, no necesitan Docker.

## Probar a mano

Con los dos compose arriba, registra un usuario en auth-service y haz login para obtener el `accessToken`:

```powershell
$registro = @{ correo="ana@mail.com"; password="MiClave#2026"; cedula="8-123-456"; nombres="Ana"; apellidos="Perez"; fechaNacimiento="2000-05-17" } | ConvertTo-Json
Invoke-RestMethod -Method Post -Uri http://localhost:8081/api/auth/registro -ContentType "application/json" -Body $registro

$login = @{ correo="ana@mail.com"; password="MiClave#2026" } | ConvertTo-Json
$tokens = Invoke-RestMethod -Method Post -Uri http://localhost:8081/api/auth/login -ContentType "application/json" -Body $login

Invoke-RestMethod http://localhost:8082/api/usuarios/me -Headers @{ Authorization = "Bearer $($tokens.accessToken)" }
```

## Estructura

```
src/main/java/com/transporte/usuarios/
├── config/       Seguridad, JWT y RabbitMQ
├── controller/   Endpoints REST (públicos e internos)
├── dto/          Objetos de entrada y salida
├── entity/       Entidad JPA (USUARIO)
├── exception/    Manejo de errores con el formato del contrato
├── messaging/    Consumo y publicación de eventos
├── repository/   Acceso a datos
├── security/     Respuestas 401 y 403
└── service/      Lógica de negocio
```
