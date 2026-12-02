# transacciones-service — Contrato de API

Servicio responsable del historial de movimientos de cada tarjeta y del detalle de los pagos de pasaje. Base de datos propia `transacciones_db` (PostgreSQL, puerto local 5439), creada con Flyway: tablas `transaccion` y `pago_pasaje`. Puerto del servicio: 8085.

No modifica saldos. Solo guarda una copia histórica de lo que informa tarjetas-service con el evento `SaldoActualizado`.

## 1. Convenciones

- JSON, UTF-8, nombres en `camelCase`.
- La tarjeta se identifica con su `idTarjeta` numérico de tarjetas-service.
- Importes: números decimales con 2 decimales.
- `fechaHora`: instante en UTC (ISO-8601), el `ocurridoEn` del evento.
- Filtros `desde` y `hasta`: fechas `AAAA-MM-DD`, en hora de Panamá, ambas incluidas.
- Listas paginadas con `pagina` (desde 0, por defecto 0) y `tamano` (1 a 100, por defecto 20), ordenadas de la más reciente a la más antigua.

```json
{ "contenido": [ ... ], "pagina": 0, "tamano": 20, "totalElementos": 35, "totalPaginas": 2 }
```

## 2. Autenticación y acceso

Cabecera `Authorization: Bearer <accessToken>` emitido por auth-service. Roles permitidos: `USUARIO` y `ADMINISTRADOR`.

Antes de responder, el servicio consulta `GET /api/tarjetas/{idTarjeta}` en tarjetas-service por OpenFeign, reenviando el token. tarjetas-service decide si quien pregunta puede ver la tarjeta: el dueño, el titular de la cuenta familiar del dueño (que consulta a familia-service) o un administrador.

Qué movimientos ve cada uno:

| Quién | Ve |
|---|---|
| Dueño actual | Sus movimientos y los que la tarjeta hizo como **anónima** después del último movimiento de un dueño anterior |
| Titular | Lo mismo que vería su dependiente, dueño de la tarjeta |
| Administrador | Todos los movimientos de la tarjeta |

Así, si una tarjeta anónima se vincula, el nuevo dueño ve lo que hizo antes de vincularla. Si pasa de un dueño a otro, el nuevo no ve los movimientos del anterior.

## 3. Endpoints

### GET /api/transacciones?tarjeta={idTarjeta}

Historial de la tarjeta.

| Parámetro | Regla |
|---|---|
| `tarjeta` | Obligatorio |
| `tipo` | Opcional: `RECARGA` o `PASAJE` |
| `desde`, `hasta` | Opcionales. `desde` no puede ser mayor que `hasta` |
| `pagina`, `tamano` | Ver convenciones |

```json
// Response 200: contenido de un pasaje
{
  "idTransaccion": 15,
  "idOperacion": "90000000-0000-4000-8000-000000000001",
  "idTarjeta": 42,
  "tipo": "PASAJE",
  "naturaleza": "DEBITO",
  "monto": 0.59,
  "saldoResultante": 4.41,
  "idReferencia": "90000000-0000-4000-8000-000000000001",
  "fechaHora": "2026-11-20T16:00:00Z",
  "pasaje": {
    "idPago": 7,
    "sistema": "METRO",
    "estacionRuta": "Albrook",
    "tarifaBase": 0.85,
    "descuentoAplicado": 0.26,
    "montoCobrado": 0.59
  }
}
```

En una recarga, `tipo` es `RECARGA`, `naturaleza` es `CREDITO`, `idReferencia` es la referencia de la recarga y `pasaje` es `null`.

Códigos: 200, 400 `VALIDACION`, 401, 403 (`ACCESO_DENEGADO` por rol, `TARJETA_AJENA` si la tarjeta no es suya ni de un dependiente), 404 `TARJETA_NO_ENCONTRADA`, 503 `SERVICIO_NO_DISPONIBLE` (tarjetas-service no responde).

### GET /api/transacciones/pagos?tarjeta={idTarjeta}

Pagos de pasaje en Metro y Metrobus.

| Parámetro | Regla |
|---|---|
| `tarjeta` | Obligatorio |
| `sistema` | Opcional: `METRO` o `METROBUS` |
| `desde`, `hasta`, `pagina`, `tamano` | Igual que el historial |

```json
// Response 200: contenido
{
  "idPago": 7,
  "idTransaccion": 15,
  "idTarjeta": 42,
  "sistema": "METRO",
  "estacionRuta": "Albrook",
  "tarifaBase": 0.85,
  "descuentoAplicado": 0.26,
  "montoCobrado": 0.59,
  "saldoResultante": 4.41,
  "fechaHora": "2026-11-20T16:00:00Z"
}
```

`sistema` y `estacionRuta` pueden ser `null` si el validador no los envió.

Códigos: los mismos que el historial.

## 4. Errores

Todos los errores usan el mismo formato:

```json
{ "codigo": "TARJETA_AJENA", "mensaje": "...", "timestamp": "2026-11-20T16:00:00Z", "ruta": "/api/transacciones" }
```

| HTTP | `codigo` |
|---|---|
| 400 | `VALIDACION` |
| 401 | `NO_AUTENTICADO` |
| 403 | `ACCESO_DENEGADO`, `TARJETA_AJENA` |
| 404 | `TARJETA_NO_ENCONTRADA`, `NO_ENCONTRADO` (ruta inexistente) |
| 405 | `METODO_NO_PERMITIDO` |
| 500 | `ERROR_INTERNO` |
| 503 | `SERVICIO_NO_DISPONIBLE` |

## 5. Eventos

Consume `SaldoActualizado` (routing key `saldo.actualizado`) en la cola `transacciones.saldo-actualizado`. El formato está en [eventos.md](eventos.md).

- Cada evento crea una fila en `transaccion`. Si es un pasaje, también una en `pago_pasaje`.
- `idOperacion` es único: si el outbox de tarjetas-service manda el mismo evento dos veces, el segundo se ignora.
- Un evento mal formado o incompleto pasa a la cola `transacciones.saldo-actualizado.dlq`.
- `monto` es lo aplicado al saldo. En un pasaje es el monto cobrado, y la tarifa base va en `pasaje.tarifaBase`.
