# recargas-service — Contrato de API

Servicio responsable de los métodos de pago y las recargas de saldo. Base de datos: tablas `metodos_pago` y `recargas`.

Este documento describe **lo que hace el código hoy**. Lo acordado que todavía no existe está en la sección 7.

## 1. Convenciones


- JSON, UTF-8, nombres en `camelCase`. Identificadores: UUID.
- Fechas: ISO-8601 **sin zona horaria** (`2026-11-15T12:30:00.123`).

## 2. Autenticación y roles

Cabecera `Authorization: Bearer <accessToken>`. El token lo emite auth-service (ver [auth-service.md](auth-service.md)).

- Firma HS256 con `JWT_SECRET` (mínimo 32 caracteres), `iss = auth-service` y sin vencer.
- Los roles salen del claim `roles` y se usan como `ROLE_<rol>`.
- El usuario se toma **siempre** del claim `sub`. Un `usuarioId` enviado en el cuerpo se ignora.
- Todos los endpoints `/api/**` exigen `USUARIO` o `ADMINISTRADOR`. `VALIDADOR` recibe 403.

| Endpoint | Qué ve o hace |
|---|---|
| `POST /api/metodos-pago` | Crea un método a nombre del `sub` |
| `GET /api/metodos-pago` | Usuario: los suyos. Administrador: todos |
| `GET /api/metodos-pago/usuario/{usuarioId}` | El propio usuario o el administrador |
| `POST /api/recargas` | Recarga a nombre del `sub`, con un método propio |
| `GET /api/recargas` | Usuario: las suyas. Administrador: todas |
| `GET /api/recargas/{id}` | Quien la hizo o el administrador |
| `GET /api/recargas/usuario/{usuarioId}` | El propio usuario o el administrador |

Rutas sin token: `/swagger-ui.html`, `/swagger-ui/**` y `/v3/api-docs/**`.

## 3. Métodos de pago

### POST /api/metodos-pago

```json
// Request
{ "tipo": "VISA", "alias": "Visa personal", "referencia": "tok_demo_4821" }
// Response 201
{
  "id": "20000000-0000-4000-8000-000000000001",
  "usuarioId": "00000000-0000-4000-8000-000000000001",
  "tipo": "VISA",
  "alias": "Visa personal",
  "referencia": "tok_demo_4821",
  "activo": true,
  "fechaCreacion": "2026-11-15T12:30:00.123"
}
```

| Campo | Regla |
|---|---|
| `tipo` | Obligatorio, hasta 20 caracteres. Se guarda en mayúsculas |
| `alias` | Opcional, hasta 50 |
| `referencia` | Opcional, hasta 100. Nunca debe llevar el número real de la tarjeta; se devuelve tal cual |

El servicio no limita los valores de `tipo`. Si la base tiene la restricción de `database/esquema/recargas_db.sql` (`VISA`, `MASTERCARD`, `YAPPY`, `ACH`), otro valor produce un error 500.

Códigos: 201, 400, 401, 403.

### GET /api/metodos-pago

Response **200**: lista de métodos de pago.

Códigos: 200, 401, 403.

### GET /api/metodos-pago/usuario/{usuarioId}

Response **200**: lista de métodos del usuario.

Códigos: 200, 400 (no es un UUID), 401, 403.

## 4. Recargas

### POST /api/recargas

```json
// Request
{
  "tarjetaId": "10000000-0000-4000-8000-000000000001",
  "metodoPagoId": "20000000-0000-4000-8000-000000000001",
  "monto": 5.00
}
// Response 201
{
  "id": "70000000-0000-4000-8000-000000000001",
  "tarjetaId": "10000000-0000-4000-8000-000000000001",
  "usuarioId": "00000000-0000-4000-8000-000000000001",
  "metodoPagoId": "20000000-0000-4000-8000-000000000001",
  "monto": 5.00,
  "estado": "APROBADA",
  "referenciaPago": "REC-1763209800123",
  "fechaRecarga": "2026-11-15T12:30:00.123"
}
```

`tarjetaId`, `metodoPagoId` y `monto` son obligatorios. `monto`: mínimo 0.01, hasta 8 enteros y 2 decimales.

Proceso:

1. Verifica que el método exista, sea del usuario y esté activo.
2. **Pago simulado:** se aprueba automáticamente.
3. Consulta en tarjetas-service quién es el dueño de la tarjeta (sección 5).
4. Consulta en familia-service si el dueño es un dependiente con límite.
5. Si lo es, comprueba el límite mensual.
6. Genera la referencia `REC-<milisegundos>`.
7. Acredita el saldo en tarjetas-service.
8. Guarda la recarga con estado `APROBADA` y el dueño de la tarjeta (`usuario_destino_id`).

### Límite mensual familiar

- Depende del **dueño de la tarjeta**, no de quien paga: cuentan las recargas del titular y las del propio dependiente, a cualquiera de sus tarjetas.
- Se rechaza si lo acumulado en el mes más la nueva recarga **supera** el límite; igualarlo está permitido.
- El mes empieza el día 1 en hora de Panamá. Solo suman las recargas `APROBADA` guardadas con `usuario_destino_id`: las anteriores a este cambio no cuentan.
- El bloqueo contra recargas simultáneas es en memoria: solo protege el límite con una instancia del servicio.

Limitaciones actuales:

- **Sin idempotencia:** repetir la petición recarga otra vez.
- Si la acreditación funciona pero falla la respuesta o el guardado, queda saldo sin registro y hay que conciliarlo a mano con los logs.
- No se comprueba que la tarjeta sea del usuario: se puede recargar cualquier tarjeta activa.

| Código | Causa |
|---|---|
| 201 | Recarga registrada |
| 400 | Datos inválidos |
| 401 / 403 | Sin token válido o rol no permitido |
| 404 | Método de pago o tarjeta inexistente |
| 409 | La tarjeta se modificó al mismo tiempo; reintentar |
| 422 | Método ajeno o inactivo, o tarjetas-service rechazó la acreditación |
| 422 `LIMITE_MENSUAL` | Supera el límite familiar del mes; no se acredita |
| 502 | No se pudo consultar la tarjeta o el límite familiar (no se acredita), o no se pudo confirmar la acreditación (servicio caído, tiempo agotado o clave interna incorrecta) |
| 500 | Error al guardar; el saldo puede haber quedado acreditado |

### GET /api/recargas

Response **200**: lista de recargas. Para un usuario, de la más reciente a la más antigua; para el administrador, sin orden definido. Sin paginación.

Códigos: 200, 401, 403.

### GET /api/recargas/{id}

Response **200**: la recarga. Códigos: 200, 400, 401, 403 (es de otro usuario), 404.

### GET /api/recargas/usuario/{usuarioId}

Response **200**: recargas del usuario, de la más reciente a la más antigua. Códigos: 200, 400, 401, 403.

## 5. Comunicación con otros servicios

### tarjetas-service

Mediante OpenFeign, a `TARJETAS_SERVICE_URL` (por defecto `http://localhost:8083`).

```
GET /internal/tarjetas/{id}
X-Internal-Key: <INTERNAL_API_KEY>

-> { "tarjetaId": "uuid", "idUsuario": "uuid", "estado": "ACTIVA" }
```

```
POST /internal/tarjetas/acreditar
X-Internal-Key: <INTERNAL_API_KEY>

{ "tarjetaId": "uuid", "monto": 5.00, "referencia": "REC-1763209800123" }
```

No se reenvía el token del usuario. `INTERNAL_API_KEY` (mínimo 16 caracteres) debe ser igual en los dos servicios. Tiempos de espera: 3 s para conectar y 10 s para leer. Contrato completo en [tarjetas-service.md](tarjetas-service.md).

Este servicio no publica ni consume eventos de RabbitMQ. La `referencia` que envía viaja como `idReferencia` en `SaldoActualizado`, que publica tarjetas-service en el exchange `transporte.eventos` con routing key `saldo.actualizado` (ver [eventos.md](eventos.md)).

### familia-service

Mediante OpenFeign, a `FAMILIA_SERVICE_URL` (por defecto `http://localhost:8087`), **reenviando el token** del usuario. Tiempos de espera: 3 s para conectar y 5 s para leer. Contrato en [familia-service.md](familia-service.md).

```
GET /internal/familia/miembros/{usuarioId}
Authorization: Bearer <accessToken>

-> { "esDependiente": true, "familiaId": 1, "limiteMensualRecarga": 30.00 }
```

Si familia-service no responde, la recarga se rechaza con 502.

## 6. Errores

401 y 403:

```json
{
  "codigo": "ACCESO_DENEGADO",
  "mensaje": "No tiene permisos para realizar esta operación",
  "timestamp": "2026-11-15T12:30:00Z",
  "ruta": "/api/recargas/usuario/00000000-0000-4000-8000-000000000001"
}
```

`codigo`: `NO_AUTENTICADO` (401) o `ACCESO_DENEGADO` (403).

400 de validación, 404, 409, 422 y 502 usan todavía otro formato. El rechazo por límite agrega `"codigo": "LIMITE_MENSUAL"`:

```json
{ "timestamp": "2026-11-15T12:30:00.123", "status": 422, "error": "El método de pago está inactivo" }
```

## 7. Pendiente (acordado, todavía no implementado)

| Tema | Hoy | Acordado |
|---|---|---|
| Idempotencia | No existe | Recarga idempotente |
| Outbox | No existe | Tabla `OUTBOX_EVENTO` con `clave_idempotencia` |
| Pasarela de pago | Aprobación automática | Pasarela sandbox: la recarga se aplica solo si aprueba |
| Identificadores | UUID | `BIGSERIAL` en método de pago y recarga |
| Método de pago | `referencia` | `ultimos_4` y `token_pasarela` |
| Recarga | `referenciaPago`, `fechaRecarga` | `referencia_pasarela`, `fecha_solicitud`, `fecha_confirmacion` |
| Puerto | `8083` | `8084` |
