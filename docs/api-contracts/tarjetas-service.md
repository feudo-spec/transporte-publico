# tarjetas-service — Contrato de API

Servicio responsable de las tarjetas de transporte: alta, consulta, saldo, acreditación, cobro de pasajes y descuento por beneficio. Base de datos: tabla `tarjetas`.

Este documento describe **lo que hace el código hoy**. Lo acordado que todavía no existe está en la sección 7.

## 1. Convenciones

- Puerto actual: `8082` (el acordado es `8083`, ver sección 7).
- JSON, UTF-8, nombres en `camelCase`. Identificadores: UUID.
- Importes: números decimales. El servicio los redondea a 2 decimales (mitad hacia arriba).

## 2. Autenticación y roles

Cabecera `Authorization: Bearer <accessToken>`. El token lo emite auth-service (ver [auth-service.md](auth-service.md)).

- Firma HS256 con `JWT_SECRET` (mínimo 32 caracteres), `iss = auth-service` y sin vencer.
- Los roles salen del claim `roles` y se usan como `ROLE_<rol>`.
- El usuario se toma **siempre** del claim `sub`. Un `usuarioId` enviado en el cuerpo se ignora.

| Endpoint | Acceso |
|---|---|
| `POST /api/tarjetas` | `USUARIO` o `ADMINISTRADOR` |
| `GET /api/tarjetas` | `USUARIO` (solo las suyas) o `ADMINISTRADOR` (todas) |
| `GET /api/tarjetas/{id}` | Dueño o `ADMINISTRADOR` |
| `GET /api/tarjetas/{id}/saldo` | Dueño o `ADMINISTRADOR` |
| `POST /api/tarjetas/{numero}/usos` | Solo `VALIDADOR` |
| `POST /internal/tarjetas/acreditar` | Cabecera `X-Internal-Key` (sin JWT) |

Rutas sin token: `/swagger-ui.html`, `/swagger-ui/**` y `/v3/api-docs/**`.

## 3. Tarjeta

```json
{
  "id": "10000000-0000-4000-8000-000000000001",
  "numeroTarjeta": "3849561294731028",
  "usuarioId": "00000000-0000-4000-8000-000000000001",
  "saldo": 45.50,
  "estado": "ACTIVA",
  "porcentajeDescuento": 30.00,
  "version": 3
}
```

- Solo las tarjetas con `estado = "ACTIVA"` admiten acreditaciones y usos.
- `version` controla las modificaciones concurrentes.

## 4. Endpoints

### POST /api/tarjetas

```json
// Request
{ "numeroTarjeta": "3849561294731028" }
```

`numeroTarjeta` es obligatorio, de hasta 50 caracteres. No se aceptan `saldoInicial`, `porcentajeDescuento` ni `usuarioId`: si se envían, se ignoran.

Response **201**: la tarjeta, a nombre del `sub`, con `saldo: 0.00`, `porcentajeDescuento: 0.00` y `estado: "ACTIVA"`.

Códigos: 201, 400 (validación), 401, 403, 422 (el número ya existe).

### GET /api/tarjetas

Response **200**: lista de tarjetas. Un `USUARIO` recibe solo las suyas (`[]` si no tiene); un `ADMINISTRADOR`, todas. Sin paginación.

Códigos: 200, 401, 403.

### GET /api/tarjetas/{id}

`{id}` es el UUID de la tarjeta. Response **200**: la tarjeta.

Códigos: 200, 400 (`{id}` no es un UUID), 401, 403 (la tarjeta es de otro usuario), 404.

### GET /api/tarjetas/{id}/saldo

```json
// Response 200
{ "id": "10000000-0000-4000-8000-000000000001", "numeroTarjeta": "3849561294731028", "saldo": 45.50 }
```

Códigos: 200, 400, 401, 403, 404.

### POST /api/tarjetas/{numero}/usos

Cobra un pasaje. `{numero}` es el número de tarjeta. Lo usa el simulador de validadores con un token `client_credentials`.

```json
// Request: tarifa completa, mínimo 0.01
{ "monto": 0.35 }
// Response 200 (tarjeta con 30 % de descuento)
{
  "numeroTarjeta": "3849561294731028",
  "montoOriginal": 0.35,
  "descuentoAplicado": 0.11,
  "montoDebitado": 0.24,
  "saldoRestante": 45.26
}
```

Efecto: descuenta el saldo y publica `SaldoActualizado` (ver [eventos.md](eventos.md)). **No es idempotente:** repetir la petición cobra otra vez.

Códigos: 200, 400, 401, 403, 404, 409 (modificación concurrente, reintentar), 422 (saldo insuficiente o tarjeta no activa).

### POST /internal/tarjetas/acreditar

Lo llama recargas-service dentro de la red interna. La Gateway no debe exponer `/internal/**`.

```
X-Internal-Key: <INTERNAL_API_KEY>
```

```json
// Request: monto mínimo 0.01
{ "tarjetaId": "10000000-0000-4000-8000-000000000001", "monto": 5.00 }
// Response 200
{
  "tarjetaId": "10000000-0000-4000-8000-000000000001",
  "saldoAnterior": 10.00,
  "montoRecargado": 5.00,
  "saldoNuevo": 15.00
}
```

Efecto: suma el saldo y publica `SaldoActualizado`. **No es idempotente.**

Códigos: 200, 400, 401 (sin clave o incorrecta y sin token), 403 (token válido pero sin la clave), 404, 409, 422 (tarjeta no activa).

La ruta anterior `POST /api/tarjetas/acreditar` ya no existe.

## 5. Errores

401 y 403:

```json
{
  "codigo": "NO_AUTENTICADO",
  "mensaje": "Token ausente, vencido o inválido",
  "timestamp": "2026-11-15T12:30:00Z",
  "ruta": "/api/tarjetas"
}
```

`codigo`: `NO_AUTENTICADO` (401) o `ACCESO_DENEGADO` (403).

400 de validación, 404, 409 y 422 usan todavía otro formato:

```json
{ "timestamp": "2026-11-15T12:30:00.123", "status": 422, "error": "Saldo insuficiente: saldo 0.10, requerido 0.35" }
```

Un JSON mal formado o un UUID inválido devuelven el error 400 estándar de Spring Boot.

## 6. Eventos

Detalle en [eventos.md](eventos.md).

| Evento | Dirección | Routing key actual |
|---|---|---|
| `SaldoActualizado` | Publica | `tarjeta.saldo-actualizado` |
| `BeneficioAprobado` | Consume | `beneficio.aprobado` |
| `BeneficioVencido` | Consume | `beneficio.vencido` |

## 7. Pendiente (acordado, todavía no implementado)

| Tema | Hoy | Acordado |
|---|---|---|
| Consulta de beneficios-service | `GET /api/tarjetas/{id}` con UUID; responde `id` y `usuarioId` | `GET /api/tarjetas/{idTarjeta}` → `{ "idTarjeta": 42, "idUsuario": "uuid", "estado": "ACTIVA" }`, 404 si no existe. Un `idTarjeta` numérico recibe hoy 400 |
| Identificadores y fechas | UUID, sin fechas | `BIGSERIAL`, `fecha_emision` y `fecha_vencimiento` |
| `SaldoActualizado` | Formato propio | Sobre común y routing key `saldo.actualizado`, con datos del pasaje |
| Exchange | `transporte.events` | `transporte.eventos` |
| `UsuarioDesactivado` | No se consume | Bloquear las tarjetas del usuario |
| Beneficios | Por usuario | Por tarjeta (`idTarjeta`) |
| Familia | No se consulta | Consultar a familia-service si el usuario es titular |
| Puerto | `8082` | `8083` |
