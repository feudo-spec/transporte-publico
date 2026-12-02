# recargas-service — Contrato de API

Servicio responsable de los métodos de pago y las recargas de saldo. Base de datos propia `recargas_db` (PostgreSQL, puerto local 5438), creada con Flyway: tablas `metodos_pago` y `recargas`. Puerto del servicio: 8084.

Este documento describe **lo que hace el código hoy**. Lo acordado que todavía no existe está en la sección 7.

## 1. Convenciones

- JSON, UTF-8, nombres en `camelCase`. Identificadores: UUID, salvo `tarjetaId`, que es el `idTarjeta` numérico de tarjetas-service.
- Fechas: ISO-8601 **sin zona horaria** (`2026-11-15T12:30:00.123`).

## 2. Autenticación y roles

Cabecera `Authorization: Bearer <accessToken>`. El token lo emite auth-service (ver [auth-service.md](auth-service.md)).

- Firma HS256 con `JWT_SECRET` (mínimo 32 caracteres), `iss = auth-service` y sin vencer.
- Los roles salen del claim `roles` y se usan como `ROLE_<rol>`.
- El usuario se toma **siempre** del claim `sub`. Un `usuarioId` enviado en el cuerpo se ignora.
- Todos los endpoints `/api/**` exigen `USUARIO` o `ADMINISTRADOR`. `VALIDADOR` recibe 403.

| Endpoint | Qué ve o hace |
|---|---|
| `POST /api/recargas/metodos-pago` | Crea un método a nombre del `sub` |
| `GET /api/recargas/metodos-pago` | Usuario: los suyos activos. Administrador: todos |
| `DELETE /api/recargas/metodos-pago/{id}` | El dueño del método o el administrador |
| `GET /api/recargas/metodos-pago/usuario/{usuarioId}` | El propio usuario o el administrador |
| `POST /api/recargas` | Recarga a nombre del `sub`, con un método propio, a una tarjeta propia o de un dependiente |
| `GET /api/recargas` | Usuario: las suyas. Administrador: todas |
| `GET /api/recargas/{id}` | Quien la hizo o el administrador |
| `GET /api/recargas/usuario/{usuarioId}` | El propio usuario, el titular de su cuenta familiar o el administrador |

Rutas sin token: `/swagger-ui.html`, `/swagger-ui/**` y `/v3/api-docs/**`.

## 3. Métodos de pago

### POST /api/recargas/metodos-pago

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

El servicio no limita los valores de `tipo`.

Códigos: 201, 400, 401, 403.

### GET /api/recargas/metodos-pago

Response **200**: lista de métodos de pago. El usuario solo ve los activos; el administrador, todos.

Códigos: 200, 401, 403.

### DELETE /api/recargas/metodos-pago/{id}

Elimina el método de pago: queda con `activo: false`, porque las recargas hechas con él siguen apuntando a él. Ya no se lista ni se puede usar para recargar. Eliminar uno que ya estaba inactivo también responde 204.

Response **204** sin cuerpo.

Códigos: 204, 400 (no es un UUID), 401, 403 (es de otro usuario), 404 `RECURSO_NO_ENCONTRADO`.

### GET /api/recargas/metodos-pago/usuario/{usuarioId}

Response **200**: lista de métodos del usuario.

Códigos: 200, 400 (no es un UUID), 401, 403.

## 4. Recargas

### POST /api/recargas

```json
// Request
{
  "tarjetaId": 42,
  "metodoPagoId": "20000000-0000-4000-8000-000000000001",
  "monto": 5.00
}
// Response 201
{
  "id": "70000000-0000-4000-8000-000000000001",
  "tarjetaId": 42,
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
4. Si la tarjeta no es del usuario, consulta en familia-service si el usuario es titular y el dueño es uno de sus dependientes. Si no, responde 403 `TARJETA_AJENA` sin acreditar.
5. Consulta en familia-service si el dueño es un dependiente con límite.
6. Si lo es, comprueba el límite mensual.
7. Genera la referencia `REC-<milisegundos>`.
8. Acredita el saldo en tarjetas-service, enviando la referencia (tarjetas no acredita dos veces la misma referencia).
9. Guarda la recarga con estado `APROBADA` y el dueño de la tarjeta (`usuario_destino_id`).

### Límite mensual familiar

- Depende del **dueño de la tarjeta**, no de quien paga: cuentan las recargas del titular y las del propio dependiente, a cualquiera de sus tarjetas.
- Se rechaza si lo acumulado en el mes más la nueva recarga **supera** el límite; igualarlo está permitido.
- El mes empieza el día 1 en hora de Panamá. Solo suman las recargas `APROBADA` guardadas con `usuario_destino_id`: las anteriores a este cambio no cuentan.
- El bloqueo contra recargas simultáneas es en memoria: solo protege el límite con una instancia del servicio.

Limitaciones actuales:

- Repetir `POST /api/recargas` genera otra referencia, así que recarga otra vez (el cliente no envía una clave de idempotencia).
- Si la acreditación funciona pero falla la respuesta o el guardado, queda saldo sin registro y hay que conciliarlo a mano con los logs.

| Código | Causa |
|---|---|
| 201 | Recarga registrada |
| 400 | Datos inválidos |
| 401 / 403 | Sin token válido o rol no permitido |
| 403 `TARJETA_AJENA` | La tarjeta no es del usuario ni de un dependiente suyo (incluye las tarjetas anónimas); no se acredita |
| 404 | Método de pago o tarjeta inexistente |
| 409 | La tarjeta se modificó al mismo tiempo; reintentar |
| 422 | Método ajeno o inactivo, o tarjetas-service rechazó la acreditación |
| 422 `LIMITE_MENSUAL` | Supera el límite familiar del mes; no se acredita |
| 502 `ACREDITACION_NO_CONFIRMADA` | No se pudo confirmar la acreditación (tiempo agotado, error de tarjetas-service o clave interna incorrecta) |
| 503 | No se pudo consultar la tarjeta o la cuenta familiar; no se acredita |
| 500 | Error al guardar; el saldo puede haber quedado acreditado |

### GET /api/recargas

Response **200**: lista de recargas. Para un usuario, de la más reciente a la más antigua; para el administrador, sin orden definido. Sin paginación.

Códigos: 200, 401, 403.

### GET /api/recargas/{id}

Response **200**: la recarga. Códigos: 200, 400, 401, 403 (es de otro usuario), 404.

### GET /api/recargas/usuario/{usuarioId}

Response **200**: recargas del usuario, de la más reciente a la más antigua.

- El propio usuario o el administrador: las recargas que hizo ese usuario.
- El titular de su cuenta familiar: las que hizo el dependiente **y** las que se hicieron a las tarjetas del dependiente (por ejemplo, las del propio titular). Para saberlo consulta `GET /internal/familia/titular/{sub}` en familia-service.

Códigos: 200, 400, 401, 403, 503 (familia-service no responde).

## 5. Comunicación con otros servicios

### tarjetas-service

Mediante OpenFeign, a `TARJETAS_SERVICE_URL` (por defecto `http://localhost:8083`).

```
GET /internal/tarjetas/{idTarjeta}
X-Internal-Key: <INTERNAL_API_KEY>

-> { "idTarjeta": 42, "idUsuario": "uuid", "estado": "ACTIVA" }
```

```
POST /internal/tarjetas/acreditar
X-Internal-Key: <INTERNAL_API_KEY>

{ "idTarjeta": 42, "monto": 5.00, "referencia": "REC-1763209800123" }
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

```
GET /internal/familia/titular/{usuarioId}
Authorization: Bearer <accessToken>

-> { "usuarioId": "uuid", "esTitular": true, "familiaId": 1, "dependientes": ["uuid", "..."] }
```

El segundo se llama al recargar una tarjeta que no es del usuario, y al consultar las recargas de otro usuario. Si familia-service no responde, la recarga se rechaza con 503.

## 6. Errores

Todos los errores usan el mismo formato:

```json
{
  "codigo": "TARJETA_AJENA",
  "mensaje": "La tarjeta no es suya ni de un dependiente de su cuenta familiar",
  "timestamp": "2026-11-15T12:30:00Z",
  "ruta": "/api/recargas"
}
```

| HTTP | `codigo` |
|---|---|
| 400 | `VALIDACION` (campos inválidos, JSON mal formado, UUID inválido) |
| 401 | `NO_AUTENTICADO` |
| 403 | `ACCESO_DENEGADO`, `TARJETA_AJENA` |
| 404 | `RECURSO_NO_ENCONTRADO`, `TARJETA_NO_ENCONTRADA`, `NO_ENCONTRADO` (ruta inexistente) |
| 405 | `METODO_NO_PERMITIDO` |
| 409 | `CONFLICTO_CONCURRENCIA` |
| 415 | `VALIDACION` (Content-Type no soportado) |
| 422 | `OPERACION_INVALIDA`, `LIMITE_MENSUAL` |
| 500 | `ERROR_INTERNO` |
| 502 | `ACREDITACION_NO_CONFIRMADA` |
| 503 | `SERVICIO_NO_DISPONIBLE` |

## 7. Pendiente (acordado, todavía no implementado)

| Tema | Hoy | Acordado |
|---|---|---|
| Idempotencia de `POST /api/recargas` | La acreditación en tarjetas es idempotente por `referencia`, pero un POST repetido genera otra referencia | Recarga idempotente desde el cliente |
| Pasarela de pago | Aprobación automática | Pasarela sandbox: la recarga se aplica solo si aprueba |
| Identificadores | UUID en método de pago; `tarjeta_id` ya es BIGINT | `BIGSERIAL` en método de pago (la recarga sí es UUID en la Figura 2) |
| Método de pago | `referencia` | `ultimos_4` y `token_pasarela` |
| Recarga | `referenciaPago`, `fechaRecarga` | `referencia_pasarela`, `fecha_solicitud`, `fecha_confirmacion` |
