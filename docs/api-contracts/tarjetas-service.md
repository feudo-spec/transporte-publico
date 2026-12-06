# tarjetas-service — Contrato de API

Servicio responsable de las tarjetas de transporte: emisión, vinculación a una cuenta, consulta, saldo, acreditación, cobro de pasajes y descuento por beneficio. Base de datos propia `tarjetas_db` (PostgreSQL, puerto local 5437), creada con Flyway: tablas `tarjeta` y `outbox_evento` (Figura 2). Puerto del servicio: 8083.

Este documento describe **lo que hace el código hoy**.

## 1. Convenciones

- JSON, UTF-8, nombres en `camelCase`.
- La tarjeta se identifica con `idTarjeta` (numérico, lo asigna la base). El validador usa el `numeroTarjeta` impreso.
- Importes: números decimales. El servicio los redondea a 2 decimales (mitad hacia arriba).
- Fechas (`fechaEmision`, `fechaVencimiento`): `AAAA-MM-DD`, en hora de Panamá.

## 2. Autenticación y roles

Cabecera `Authorization: Bearer <accessToken>`. El token lo emite auth-service (ver [auth-service.md](auth-service.md)).

- Firma HS256 con `JWT_SECRET` (mínimo 32 caracteres), `iss = auth-service` y sin vencer.
- Los roles salen del claim `roles` y se usan como `ROLE_<rol>`.
- El usuario se toma **siempre** del claim `sub`. Un `usuarioId` enviado en el cuerpo se ignora.

| Endpoint | Acceso |
|---|---|
| `POST /api/tarjetas/lotes` | Solo `ADMINISTRADOR` |
| `POST /api/tarjetas/especiales` | Solo `ADMINISTRADOR` |
| `POST /api/tarjetas` | `USUARIO` o `ADMINISTRADOR` (vincula a nombre del `sub`) |
| `POST /api/tarjetas/{idTarjeta}/desvincular` | Dueño o `ADMINISTRADOR` |
| `GET /api/tarjetas` | `USUARIO` (solo las suyas) o `ADMINISTRADOR` (todas) |
| `GET /api/tarjetas/familia` | `USUARIO` titular de un grupo familiar |
| `GET /api/tarjetas/{idTarjeta}` | Dueño, titular del grupo del dueño o `ADMINISTRADOR` |
| `GET /api/tarjetas/{idTarjeta}/saldo` | Dueño, titular del grupo del dueño o `ADMINISTRADOR` |
| `POST /api/tarjetas/{numero}/usos` | Solo `VALIDADOR` |
| `GET /internal/tarjetas/{idTarjeta}` | Cabecera `X-Internal-Key` (sin JWT) |
| `POST /internal/tarjetas/acreditar` | Cabecera `X-Internal-Key` (sin JWT) |

Rutas sin token: `/swagger-ui.html`, `/swagger-ui/**` y `/v3/api-docs/**`.

## 3. Tarjeta

```json
{
  "idTarjeta": 42,
  "numeroTarjeta": "48508819",
  "usuarioId": "00000000-0000-4000-8000-000000000001",
  "saldo": 45.50,
  "estado": "ACTIVA",
  "porcentajeDescuento": 30.00,
  "fechaEmision": "2026-11-30",
  "fechaVencimiento": null,
  "version": 3
}
```

Ciclo de vida:

1. **Emisión.** Las tarjetas las crea el sistema, nunca el usuario. Las normales se emiten por lote, **sin dueño** (`usuarioId: null`) y **sin vencimiento**. Las de estudiante y jubilado las emite el administrador ya asignadas a un usuario, con vencimiento.
2. **Tarjeta anónima.** Una tarjeta sin dueño funciona igual: puede tener saldo y pagar pasajes. No se puede recargar en línea (recargas-service solo recarga tarjetas propias o de un dependiente).
3. **Vinculación.** El usuario la asocia a su cuenta con el número impreso y conserva el saldo que tenga. Una tarjeta solo puede estar en una cuenta a la vez (RN-06).
4. **Desvinculación.** Vuelve a ser anónima: conserva el saldo, pierde el descuento y otro usuario la puede vincular.

Reglas:

- `numeroTarjeta`: 8 dígitos aleatorios, único.
- Solo las tarjetas con `estado = "ACTIVA"` y **sin vencer** admiten acreditaciones, usos y vinculación. Una tarjeta vence al terminar el día de `fechaVencimiento`.
- `estado` pasa a `BLOQUEADA` al recibir `UsuarioDesactivado`.
- `version` controla las modificaciones concurrentes.
- `porcentajeDescuento` solo cambia por los eventos de beneficios-service.

## 4. Endpoints

### POST /api/tarjetas/lotes

Emite tarjetas normales, anónimas y sin vencimiento.

```json
// Request: cantidad entre 1 y 500
{ "cantidad": 3 }
```

Response **201**: lista de las tarjetas emitidas, con `saldo: 0.00` y `usuarioId: null`.

Códigos: 201, 400, 401, 403.

### POST /api/tarjetas/especiales

Emite una tarjeta de estudiante o jubilado ya asignada a un usuario.

```json
// Request
{ "idUsuario": "00000000-0000-4000-8000-000000000001", "tipo": "ESTUDIANTE" }
```

`tipo`: `ESTUDIANTE` (vence en 1 año) o `JUBILADO` (vence en 5 años), contados desde la emisión. El descuento **no** se aplica aquí: llega cuando beneficios-service aprueba el beneficio (`BeneficioAprobado`). No se comprueba que el usuario exista.

Response **201**: la tarjeta. Códigos: 201, 400, 401, 403.

### POST /api/tarjetas

Vincula una tarjeta ya emitida a la cuenta del usuario del token.

```json
// Request
{ "numeroTarjeta": "48508819" }
```

Response **200**: la tarjeta, ya con `usuarioId` del `sub` y su saldo actual.

| Código | `codigo` | Causa |
|---|---|---|
| 200 | | Vinculada |
| 400 | `VALIDACION` | El número no tiene 8 dígitos |
| 401 / 403 | | Sin token válido o rol no permitido |
| 404 | `TARJETA_NO_ENCONTRADA` | No existe una tarjeta con ese número |
| 409 | `TARJETA_YA_VINCULADA` | Ya está en una cuenta (también si es la propia) |
| 422 | `OPERACION_INVALIDA` | Tarjeta bloqueada o vencida |

### POST /api/tarjetas/{idTarjeta}/desvincular

La tarjeta vuelve a ser anónima: `usuarioId: null`, conserva el saldo y `porcentajeDescuento` vuelve a 0 (el beneficio era del dueño anterior).

Response **200**: la tarjeta.

Códigos: 200, 400, 401, 403 (no es el dueño), 404, 422 (no está vinculada, o es de estudiante o jubilado: esas no se desvinculan).

### GET /api/tarjetas

Response **200**: lista de tarjetas. Un `USUARIO` recibe solo las suyas (`[]` si no tiene); un `ADMINISTRADOR`, todas, incluidas las anónimas. Sin paginación.

Códigos: 200, 401, 403.

### GET /api/tarjetas/familia

Devuelve las tarjetas de los dependientes del grupo familiar en el que el usuario del token es titular. Para saberlo consulta `GET /internal/familia/titular/{sub}` en familia-service, reenviando el token.

Response **200**: lista de tarjetas. `[]` si el usuario no es titular o sus dependientes no tienen tarjetas.

Códigos: 200, 401, 403, 503 (familia-service no responde).

### GET /api/tarjetas/{idTarjeta}

Response **200**: la tarjeta. Si es de otro usuario, se consulta a familia-service: el titular del grupo puede ver las tarjetas de sus dependientes.

beneficios-service usa este endpoint para validar la tarjeta antes de registrar una solicitud, reenviando el token del usuario. Lee `idTarjeta`, `usuarioId` y `estado`.

Códigos: 200, 400 (`{idTarjeta}` no es numérico), 401, 403, 404, 503 (familia-service no responde).

### GET /api/tarjetas/{idTarjeta}/saldo

```json
// Response 200
{ "idTarjeta": 42, "numeroTarjeta": "48508819", "saldo": 45.50 }
```

Mismas reglas de acceso que el detalle. Códigos: 200, 400, 401, 403, 404, 503.

### POST /api/tarjetas/{numero}/usos

Cobra un pasaje. `{numero}` es el número impreso de la tarjeta (vinculada o anónima). Lo usa el simulador de validadores con un token `client_credentials`.

```json
// Request: idOperacion lo genera el validador. monto es la tarifa completa, mínimo 0.01. sistema y estacionRuta son opcionales
{ "idOperacion": "7b1f2c3d-0000-4000-8000-000000000099", "monto": 0.35, "sistema": "METRO", "estacionRuta": "Albrook" }
// Response 200 (tarjeta con 30 % de descuento)
{
  "numeroTarjeta": "48508819",
  "montoOriginal": 0.35,
  "descuentoAplicado": 0.11,
  "montoDebitado": 0.24,
  "saldoRestante": 45.26
}
```

`idOperacion` es obligatorio (UUID). `sistema`: `METRO` o `METROBUS`. `estacionRuta`: hasta 80 caracteres.

Efecto: descuenta el saldo y guarda el evento `SaldoActualizado` en `outbox_evento` en la misma transacción (ver sección 6).

**Idempotente por `idOperacion`:** si el validador reintenta con el mismo `idOperacion`, no se cobra otra vez y se responde 200 con el mismo resultado del primer cobro. Si ese `idOperacion` ya se usó con otra tarjeta, responde 422.

Códigos: 200, 400, 401, 403, 404, 409 (modificación concurrente, reintentar con el mismo `idOperacion`), 422 (saldo insuficiente, tarjeta no activa o vencida, u operación de otra tarjeta).

### GET /internal/tarjetas/{idTarjeta}

Lo llama recargas-service antes de crear el pago, para saber quién es el dueño de la tarjeta y cuánto saldo tiene.

```
X-Internal-Key: <INTERNAL_API_KEY>
```

```json
// Response 200
{
  "idTarjeta": 42,
  "idUsuario": "00000000-0000-4000-8000-000000000001",
  "estado": "ACTIVA",
  "saldo": 10.00,
  "fechaVencimiento": null
}
```

Códigos: 200, 400, 401 (sin clave o incorrecta y sin token), 403 (token válido pero sin la clave), 404.

### POST /internal/tarjetas/acreditar

Lo llama recargas-service dentro de la red interna. La Gateway no debe exponer `/internal/**`.

```
X-Internal-Key: <INTERNAL_API_KEY>
```

```json
// Request: monto mínimo 0.01. referencia es obligatoria (hasta 50): el id de la recarga
{ "idTarjeta": 42, "monto": 5.00, "referencia": "3f2b8c1e-6a4d-4e2f-9b7a-1c5d8e9f0a12" }
// Response 200
{
  "idTarjeta": 42,
  "saldoAnterior": 10.00,
  "montoRecargado": 5.00,
  "saldoNuevo": 15.00
}
```

Efecto: suma el saldo y guarda `SaldoActualizado` en el outbox, en la misma transacción.

**Saldo máximo:** ninguna tarjeta puede quedar con más de $50.00. Si la recarga lo supera responde 422 `SALDO_MAXIMO_EXCEDIDO` y no acredita nada.

**Idempotente por `referencia`:** si recargas-service reintenta con la misma `referencia`, no se acredita otra vez y se responde 200 con el mismo resultado. Si la `referencia` ya se usó con otra tarjeta, responde 422.

Códigos: 200, 400, 401 (sin clave o incorrecta y sin token), 403 (token válido pero sin la clave), 404, 409, 422 (tarjeta no activa o vencida, referencia de otra tarjeta, o `SALDO_MAXIMO_EXCEDIDO`).

La ruta anterior `POST /api/tarjetas/acreditar` ya no existe.

## 5. Errores

Todos los errores usan el mismo formato:

```json
{
  "codigo": "SALDO_INSUFICIENTE",
  "mensaje": "Saldo insuficiente: saldo 0.10, requerido 0.35",
  "timestamp": "2026-11-15T12:30:00Z",
  "ruta": "/api/tarjetas/3849561294731028/usos"
}
```

| HTTP | `codigo` |
|---|---|
| 400 | `VALIDACION` (campos inválidos, JSON mal formado, identificador inválido, parámetro faltante) |
| 401 | `NO_AUTENTICADO` |
| 403 | `ACCESO_DENEGADO` |
| 404 | `TARJETA_NO_ENCONTRADA`, `NO_ENCONTRADO` (ruta inexistente) |
| 405 | `METODO_NO_PERMITIDO` |
| 409 | `CONFLICTO_CONCURRENCIA`, `OPERACION_DUPLICADA`, `TARJETA_YA_VINCULADA` |
| 415 | `VALIDACION` (Content-Type no soportado) |
| 422 | `SALDO_INSUFICIENTE`, `OPERACION_INVALIDA`, `SALDO_MAXIMO_EXCEDIDO` |
| 500 | `ERROR_INTERNO` |
| 503 | `SERVICIO_NO_DISPONIBLE` |

## 6. Eventos

Exchange `transporte.eventos` (`topic`, durable) y sobre común. Detalle y `datos` en [eventos.md](eventos.md).

| Evento | Dirección | Routing key | Efecto |
|---|---|---|---|
| `SaldoActualizado` | Publica | `saldo.actualizado` | Informa cada recarga y pasaje (por outbox) |
| `BeneficioAprobado` | Consume | `beneficio.aprobado` | Aplica el descuento a la tarjeta `idTarjeta` |
| `BeneficioVencido` | Consume | `beneficio.vencido` | Quita el descuento de la tarjeta `idTarjeta` |
| `UsuarioDesactivado` | Consume | `usuario.desactivado` | Bloquea las tarjetas del usuario |

**Outbox.** `SaldoActualizado` no se envía a RabbitMQ dentro de la transacción. Se guarda en `outbox_evento` junto con el cambio de saldo, con `clave_idempotencia` única (`RECARGA:<referencia>` o `PASAJE:<idOperacion>`). Un proceso programado (`OUTBOX_INTERVALO_MS`, 2000 ms por defecto) publica los pendientes en orden y marca `publicado_en`. Si RabbitMQ no está disponible, el evento queda pendiente y se reintenta; el saldo no se pierde.
