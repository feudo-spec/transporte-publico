# tarjetas-service — Contrato de API

Servicio responsable de las tarjetas de transporte: alta, consulta, saldo, acreditación, cobro de pasajes y descuento por beneficio. Base de datos: tabla `tarjetas`.

Este documento describe **lo que hace el código hoy**. Lo acordado que todavía no existe está en la sección 7.

## 1. Convenciones

- JSON, UTF-8, nombres en `camelCase`. Identificadores: UUID. Además, cada tarjeta tiene un `idTarjeta` numérico que usan los eventos y beneficios-service.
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
| `GET /api/tarjetas/{idTarjeta}` | Dueño o `ADMINISTRADOR` |
| `GET /api/tarjetas/{id}/saldo` | Dueño o `ADMINISTRADOR` |
| `POST /api/tarjetas/{numero}/usos` | Solo `VALIDADOR` |
| `GET /internal/tarjetas/{id}` | Cabecera `X-Internal-Key` (sin JWT) |
| `POST /internal/tarjetas/acreditar` | Cabecera `X-Internal-Key` (sin JWT) |

Rutas sin token: `/swagger-ui.html`, `/swagger-ui/**` y `/v3/api-docs/**`.

## 3. Tarjeta

```json
{
  "id": "10000000-0000-4000-8000-000000000001",
  "idTarjeta": 42,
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
- `idTarjeta` lo asigna la base de datos.
- `estado` pasa a `BLOQUEADA` al recibir `UsuarioDesactivado`.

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

`{id}` es el UUID de la tarjeta (cualquier valor no numérico entra por esta ruta). Response **200**: la tarjeta.

Códigos: 200, 400 (`{id}` no es un UUID), 401, 403 (la tarjeta es de otro usuario), 404.

### GET /api/tarjetas/{idTarjeta}

Validación que usa beneficios-service, reenviando el token del usuario. `{idTarjeta}` es numérico.

```json
// Response 200
{ "idTarjeta": 42, "idUsuario": "00000000-0000-4000-8000-000000000001", "estado": "ACTIVA" }
```

Códigos: 200, 401, 403 (la tarjeta es de otro usuario), 404.

### GET /api/tarjetas/{id}/saldo

```json
// Response 200
{ "id": "10000000-0000-4000-8000-000000000001", "numeroTarjeta": "3849561294731028", "saldo": 45.50 }
```

Códigos: 200, 400, 401, 403, 404.

### POST /api/tarjetas/{numero}/usos

Cobra un pasaje. `{numero}` es el número de tarjeta. Lo usa el simulador de validadores con un token `client_credentials`.

```json
// Request: monto es la tarifa completa, mínimo 0.01. sistema y estacionRuta son opcionales
{ "monto": 0.35, "sistema": "METRO", "estacionRuta": "Albrook" }
// Response 200 (tarjeta con 30 % de descuento)
{
  "numeroTarjeta": "3849561294731028",
  "montoOriginal": 0.35,
  "descuentoAplicado": 0.11,
  "montoDebitado": 0.24,
  "saldoRestante": 45.26
}
```

`sistema`: `METRO` o `METROBUS`. `estacionRuta`: hasta 100 caracteres.

Efecto: descuenta el saldo y publica `SaldoActualizado` (ver [eventos.md](eventos.md)). **No es idempotente:** repetir la petición cobra otra vez.

Códigos: 200, 400, 401, 403, 404, 409 (modificación concurrente, reintentar), 422 (saldo insuficiente o tarjeta no activa).

### GET /internal/tarjetas/{id}

Lo llama recargas-service antes de acreditar, para saber quién es el dueño de la tarjeta. `{id}` es el UUID.

```
X-Internal-Key: <INTERNAL_API_KEY>
```

```json
// Response 200
{
  "tarjetaId": "10000000-0000-4000-8000-000000000001",
  "idUsuario": "00000000-0000-4000-8000-000000000001",
  "estado": "ACTIVA"
}
```

Códigos: 200, 400, 401 (sin clave o incorrecta y sin token), 403 (token válido pero sin la clave), 404.

### POST /internal/tarjetas/acreditar

Lo llama recargas-service dentro de la red interna. La Gateway no debe exponer `/internal/**`.

```
X-Internal-Key: <INTERNAL_API_KEY>
```

```json
// Request: monto mínimo 0.01. referencia es opcional (hasta 100)
{ "tarjetaId": "10000000-0000-4000-8000-000000000001", "monto": 5.00, "referencia": "REC-1763209800123" }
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

Exchange `transporte.eventos` (`topic`, durable) y sobre común. Detalle y `datos` en [eventos.md](eventos.md).

| Evento | Dirección | Routing key | Efecto |
|---|---|---|---|
| `SaldoActualizado` | Publica | `saldo.actualizado` | Informa cada recarga y pasaje |
| `BeneficioAprobado` | Consume | `beneficio.aprobado` | Aplica el descuento a la tarjeta `idTarjeta` |
| `BeneficioVencido` | Consume | `beneficio.vencido` | Quita el descuento de la tarjeta `idTarjeta` |
| `UsuarioDesactivado` | Consume | `usuario.desactivado` | Bloquea las tarjetas del usuario |

## 7. Pendiente (acordado, todavía no implementado)

| Tema | Hoy | Acordado |
|---|---|---|
| Identificadores y fechas | Llave primaria UUID más `idTarjeta` numérico, sin fechas | `BIGSERIAL` como llave, `fecha_emision` y `fecha_vencimiento` |
| Familia | No se consulta | Consultar a familia-service si el usuario es titular |
| Puerto | `8082` | `8083` |
