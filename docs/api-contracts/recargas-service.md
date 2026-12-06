# recargas-service — Contrato de API

Servicio responsable de los métodos de pago y las recargas de saldo. Cobra con la pasarela de pago **PayPal en modo sandbox**. Base de datos propia `recargas_db` (PostgreSQL, puerto local 5438), creada con Flyway: tablas `metodo_pago` y `recarga`. Puerto del servicio: 8084.

## 1. Convenciones

- JSON, UTF-8, nombres en `camelCase`.
- Identificadores: la recarga es UUID; el método de pago es numérico (`BIGSERIAL`); `tarjetaId` es el `idTarjeta` numérico de tarjetas-service.
- Fechas: ISO-8601 **sin zona horaria** (`2026-11-15T12:30:00.123`).
- Importes en dólares (`USD`) con 2 decimales.

## 2. Autenticación y roles

Cabecera `Authorization: Bearer <accessToken>`. El token lo emite auth-service (ver [auth-service.md](auth-service.md)).

- Firma HS256 con `JWT_SECRET` (mínimo 32 caracteres), `iss = auth-service` y sin vencer.
- Los roles salen del claim `roles` y se usan como `ROLE_<rol>`.
- El usuario se toma **siempre** del claim `sub`. Un `usuarioId` enviado en el cuerpo se ignora.
- Todos los endpoints `/api/**` exigen `USUARIO` o `ADMINISTRADOR`. `VALIDADOR` recibe 403.

| Endpoint | Qué ve o hace |
|---|---|
| `GET /api/recargas/metodos-pago` | Usuario: los suyos activos. Administrador: todos |
| `DELETE /api/recargas/metodos-pago/{id}` | El dueño del método o el administrador |
| `GET /api/recargas/metodos-pago/usuario/{usuarioId}` | El propio usuario o el administrador |
| `POST /api/recargas` | Recarga a nombre del `sub`, a una tarjeta propia o de un dependiente |
| `POST /api/recargas/{id}/confirmar` | Quien hizo la recarga o el administrador |
| `POST /api/recargas/{id}/cancelar` | Quien hizo la recarga o el administrador |
| `GET /api/recargas` | Usuario: las suyas. Administrador: todas |
| `GET /api/recargas/{id}` | Quien la hizo o el administrador |
| `GET /api/recargas/usuario/{usuarioId}` | El propio usuario, el titular de su cuenta familiar o el administrador |

Rutas sin token: `/swagger-ui.html`, `/swagger-ui/**` y `/v3/api-docs/**`.

## 3. Métodos de pago

El usuario paga cada recarga con su cuenta PayPal, en la ventana de PayPal. Cuando paga por primera vez con una cuenta, esa cuenta queda guardada sola como método de pago:

| Campo | Valor |
|---|---|
| `tipo` | `PAYPAL` |
| `alias` | Correo de la cuenta PayPal con la que pagó |
| `ultimos4` | `null` (no hay tarjeta) |
| `token_pasarela` | Id de la cuenta PayPal del pagador. Nunca se devuelve al cliente |

Si vuelve a pagar con la misma cuenta se reutiliza el mismo método, y se activa otra vez si lo había eliminado. No hay endpoint para crear métodos.

> PayPal sandbox no permite guardar tarjetas (*vault*) en la cuenta usada, por eso no se guardan tarjetas ni últimos 4 dígitos.

### GET /api/recargas/metodos-pago

Response **200**: lista de métodos de pago. El usuario solo ve los activos; el administrador, todos.

Códigos: 200, 401, 403.

### DELETE /api/recargas/metodos-pago/{id}

Queda con `activo: false`, porque las recargas hechas con él siguen apuntando a él. Ya no se lista. Eliminar uno que ya estaba inactivo también responde 204.

Response **204** sin cuerpo.

Códigos: 204, 400 (no es un número), 401, 403 (es de otro usuario), 404 `RECURSO_NO_ENCONTRADO`.

### GET /api/recargas/metodos-pago/usuario/{usuarioId}

Response **200**: lista de métodos del usuario.

Códigos: 200, 400 (no es un UUID), 401, 403.

## 4. Recargas

### POST /api/recargas

Crea la recarga `PENDIENTE` y una orden en PayPal. El front debe llevar al usuario a `urlAprobacion` para que apruebe el pago con su cuenta PayPal.

```json
// Request
{ "tarjetaId": 42, "monto": 5.00 }
// Response 201
{
  "id": "70000000-0000-4000-8000-000000000001",
  "tarjetaId": 42,
  "usuarioId": "00000000-0000-4000-8000-000000000001",
  "metodoPagoId": null,
  "monto": 5.00,
  "estado": "PENDIENTE",
  "referenciaPasarela": null,
  "urlAprobacion": "https://www.sandbox.paypal.com/checkoutnow?token=5O190127TN364715T",
  "motivoRechazo": null,
  "fechaSolicitud": "2026-11-15T12:30:00.123",
  "fechaConfirmacion": null
}
```

`tarjetaId` y `monto` son obligatorios. `monto`: mínimo 0.01, hasta 8 enteros y 2 decimales.

Proceso:

1. Consulta en tarjetas-service quién es el dueño de la tarjeta (sección 5).
2. Si la tarjeta no es del usuario, consulta en familia-service si el usuario es titular y el dueño es uno de sus dependientes. Si no, responde 403 `TARJETA_AJENA`.
3. Si el dueño es un dependiente con límite, comprueba el límite mensual.
4. Guarda la recarga `PENDIENTE` con un id nuevo y `fecha_solicitud`.
5. Crea la orden en PayPal (`POST /v2/checkout/orders`, `intent: CAPTURE`, pago con cuenta PayPal) y guarda su id en `id_orden_pasarela`. La cabecera `PayPal-Request-Id` lleva el id de la recarga.

Si PayPal no responde al crear la orden, la recarga queda `RECHAZADA` y se responde 503.

Después de aprobar o cancelar, PayPal devuelve al usuario al front (`FRONTEND_URL`, por defecto `http://localhost:5173`):

- Aprobó: `/recargas/paypal/retorno?recarga=<id>&token=<orden>` → el front llama a `POST /api/recargas/{id}/confirmar`.
- Canceló: `/recargas/paypal/cancelado?recarga=<id>&token=<orden>` → el front llama a `POST /api/recargas/{id}/cancelar`.

### POST /api/recargas/{id}/confirmar

Sin cuerpo. Captura la orden en PayPal y acredita el saldo:

1. Captura la orden (`POST /v2/checkout/orders/{orden}/capture`). Repetirlo no cobra dos veces.
2. Si PayPal rechaza el pago, queda `RECHAZADA` con el motivo y responde 422 `PAGO_RECHAZADO`.
3. Si se cobró, guarda `referencia_pasarela` (id de la captura) y la cuenta PayPal como método de pago (sección 3).
4. Acredita en tarjetas-service usando el **id de la recarga** como `referencia` (tarjetas no acredita dos veces la misma referencia).
5. Queda `APROBADA` con `fecha_confirmacion`.

Responde **200** con la recarga `APROBADA`. Responde **202** si sigue `PENDIENTE`: el usuario todavía no aprobó en PayPal, o PayPal o tarjetas no respondieron. Si ya estaba `APROBADA`, la devuelve sin volver a cobrar.

Códigos: 200, 202, 400, 401, 403 (es de otro usuario), 404, 422 `PAGO_RECHAZADO`.

### POST /api/recargas/{id}/cancelar

Sin cuerpo. Si la recarga está `PENDIENTE` y no se cobró, queda `RECHAZADA` con el motivo "Cancelada por el usuario en PayPal". Si ya se cobró, responde 422 `OPERACION_INVALIDA`.

Códigos: 200, 400, 401, 403, 404, 422.

### Estados

| Estado | Significado |
|---|---|
| `PENDIENTE` | Esperando que el usuario apruebe en PayPal, o cobrada y falta acreditar |
| `APROBADA` | PayPal cobró y tarjetas-service acreditó el saldo |
| `RECHAZADA` | PayPal rechazó el pago, el usuario canceló, venció sin aprobar, o no se pudo acreditar y el cobro se reembolsó. `motivoRechazo` dice por qué |

`referenciaPasarela` es el id de la captura en PayPal; si tiene valor, el cobro ya se hizo.

### Recargas que quedan pendientes

Cada minuto una tarea revisa las `PENDIENTE` con más de 2 minutos:

- Sin `referenciaPasarela`: intenta capturar la orden. Así se cobran las que el usuario aprobó pero cerró la ventana antes de volver al front. Si pasan **3 horas** sin aprobarse, queda `RECHAZADA`.
- Con `referenciaPasarela`: vuelve a intentar la acreditación en tarjetas-service.
- Si tarjetas-service rechaza la acreditación de forma definitiva (por ejemplo, la tarjeta venció), se reembolsa el cobro en PayPal (`POST /v2/payments/captures/{id}/refund`) y la recarga queda `RECHAZADA`.

### Límite mensual familiar

- Depende del **dueño de la tarjeta**, no de quien paga: cuentan las recargas del titular y las del propio dependiente, a cualquiera de sus tarjetas.
- Se rechaza si lo acumulado en el mes más la nueva recarga **supera** el límite; igualarlo está permitido.
- El mes empieza el día 1 en hora de Panamá. Suman las recargas `APROBADA` y `PENDIENTE` (una pendiente deja de sumar si se cancela o vence).
- El bloqueo contra recargas simultáneas es en memoria: solo protege el límite con una instancia del servicio.

Códigos de `POST /api/recargas`:

| Código | Causa |
|---|---|
| 201 | Recarga `PENDIENTE` con `urlAprobacion` |
| 400 | Datos inválidos |
| 401 / 403 | Sin token válido o rol no permitido |
| 403 `TARJETA_AJENA` | La tarjeta no es del usuario ni de un dependiente suyo (incluye las tarjetas anónimas) |
| 404 | Tarjeta inexistente |
| 422 `OPERACION_INVALIDA` | La tarjeta está bloqueada o vencida; no se crea la orden |
| 422 `LIMITE_MENSUAL` | Supera el límite familiar del mes; no se crea la orden |
| 422 `SALDO_MAXIMO_EXCEDIDO` | Con la recarga la tarjeta pasaría de $50.00; no se crea la orden |
| 503 | No se pudo consultar la tarjeta o la cuenta familiar, o PayPal no respondió |

### GET /api/recargas

Response **200**: lista de recargas, de la más reciente a la más antigua. Usuario: las suyas; administrador: todas. Sin paginación.

Códigos: 200, 401, 403.

### GET /api/recargas/{id}

Response **200**: la recarga, sin `urlAprobacion`. Sirve para consultar cómo terminó una que quedó `PENDIENTE`. Códigos: 200, 400, 401, 403 (es de otro usuario), 404.

### GET /api/recargas/usuario/{usuarioId}

Response **200**: recargas del usuario, de la más reciente a la más antigua.

- El propio usuario o el administrador: las recargas que hizo ese usuario.
- El titular de su cuenta familiar: las que hizo el dependiente **y** las que se hicieron a las tarjetas del dependiente (por ejemplo, las del propio titular). Para saberlo consulta `GET /internal/familia/titular/{sub}` en familia-service.

Códigos: 200, 400, 401, 403, 503 (familia-service no responde).

### GET /internal/recargas/recargado-mes?usuarios={id1},{id2} — cualquier token válido

No lo expone la Gateway. Lo usa familia-service para mostrar cuánto lleva recargado cada dependiente, reenviando el token del titular. `usuarios` también se puede repetir, hasta 100.

```json
// Response 200
[ { "usuarioId": "00000000-0000-4000-8000-000000000002", "recargado": 12.50 } ]
```

`recargado` es lo mismo que cuenta para el límite mensual familiar: recargas `APROBADA` y `PENDIENTE` a las tarjetas del usuario desde el día 1 del mes en hora de Panamá. Un usuario sin recargas devuelve `0`.

## 5. Comunicación con otros servicios

### PayPal (sandbox)

Por HTTPS a `PAYPAL_URL` (por defecto `https://api-m.sandbox.paypal.com`), con OAuth 2 client credentials (`PAYPAL_CLIENT_ID` y `PAYPAL_CLIENT_SECRET` de una app sandbox en developer.paypal.com). El token de acceso se guarda en memoria hasta un minuto antes de vencer. Tiempos de espera: 5 s para conectar y 20 s para leer.

| Uso | Llamada |
|---|---|
| Crear el pago | `POST /v2/checkout/orders` |
| Cobrar lo aprobado | `POST /v2/checkout/orders/{id}/capture` |
| Ver una orden ya cobrada | `GET /v2/checkout/orders/{id}` |
| Reembolsar | `POST /v2/payments/captures/{id}/refund` |

Para probar se aprueba el pago con una cuenta **personal** sandbox (developer.paypal.com → Testing Tools → Sandbox Accounts). Sin credenciales, crear la recarga responde 503.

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

{ "idTarjeta": 42, "monto": 5.00, "referencia": "70000000-0000-4000-8000-000000000001" }
```

La `referencia` es el id de la recarga. No se reenvía el token del usuario. `INTERNAL_API_KEY` (mínimo 16 caracteres) debe ser igual en los dos servicios. Tiempos de espera: 3 s para conectar y 10 s para leer. Contrato completo en [tarjetas-service.md](tarjetas-service.md).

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
  "codigo": "PAGO_RECHAZADO",
  "mensaje": "Pago rechazado por PayPal: INSTRUMENT_DECLINED - The instrument presented was declined.",
  "timestamp": "2026-11-15T12:30:00Z",
  "ruta": "/api/recargas"
}
```

| HTTP | `codigo` |
|---|---|
| 400 | `VALIDACION` (campos inválidos, JSON mal formado, id inválido) |
| 401 | `NO_AUTENTICADO` |
| 403 | `ACCESO_DENEGADO`, `TARJETA_AJENA` |
| 404 | `RECURSO_NO_ENCONTRADO`, `TARJETA_NO_ENCONTRADA`, `NO_ENCONTRADO` (ruta inexistente) |
| 405 | `METODO_NO_PERMITIDO` |
| 415 | `VALIDACION` (Content-Type no soportado) |
| 422 | `OPERACION_INVALIDA`, `LIMITE_MENSUAL`, `SALDO_MAXIMO_EXCEDIDO`, `PAGO_RECHAZADO` |
| 500 | `ERROR_INTERNO` |
| 503 | `SERVICIO_NO_DISPONIBLE` |
