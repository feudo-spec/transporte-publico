# Eventos RabbitMQ

Eventos de tarjetas-service. Este documento describe **lo que hace el código hoy**. recargas-service no publica ni consume eventos.

## 1. Exchange y sobre común

- Exchange: `transporte.eventos`, tipo `topic`, durable.
- Mensajes JSON dentro del sobre común:

```json
{
  "eventId": "7c1d2e3f-0000-4000-8000-000000000001",
  "tipo": "SaldoActualizado",
  "version": 1,
  "ocurridoEn": "2026-11-15T12:30:00Z",
  "datos": {}
}
```

- El `eventId` permite descartar eventos repetidos: los consumidores deben ser idempotentes.

## 2. Resumen

| Evento | Routing key | Publica | Consume | Cola de tarjetas-service |
|---|---|---|---|---|
| `SaldoActualizado` | `saldo.actualizado` | tarjetas | transacciones | — |
| `BeneficioAprobado` | `beneficio.aprobado` | beneficios | tarjetas | `tarjetas.beneficio-aprobado` |
| `BeneficioVencido` | `beneficio.vencido` | beneficios | tarjetas | `tarjetas.beneficio-vencido` |
| `UsuarioDesactivado` | `usuario.desactivado` | usuarios | tarjetas y auth | `tarjetas.usuario-desactivado` |

## 3. SaldoActualizado — publica tarjetas-service

Se guarda en la tabla `outbox_evento` en la misma transacción que cambia el saldo, en cada recarga y cada pasaje, y un proceso programado lo publica después (ver abajo).

`datos` de un pasaje (tarjeta con 30 % de descuento):

```json
{
  "idOperacion": "90000000-0000-4000-8000-000000000001",
  "idTarjeta": 42,
  "idUsuario": "00000000-0000-4000-8000-000000000001",
  "tipo": "PASAJE",
  "naturaleza": "DEBITO",
  "monto": 0.59,
  "saldoAnterior": 5.00,
  "saldoResultante": 4.41,
  "idReferencia": "90000000-0000-4000-8000-000000000001",
  "pasaje": {
    "sistema": "METRO",
    "estacionRuta": "Albrook",
    "tarifaBase": 0.85,
    "descuentoAplicado": 0.26,
    "montoCobrado": 0.59
  }
}
```

`datos` de una recarga:

```json
{
  "idOperacion": "90000000-0000-4000-8000-000000000002",
  "idTarjeta": 42,
  "idUsuario": "00000000-0000-4000-8000-000000000001",
  "tipo": "RECARGA",
  "naturaleza": "CREDITO",
  "monto": 5.00,
  "saldoAnterior": 4.41,
  "saldoResultante": 9.41,
  "idReferencia": "3f2b8c1e-6a4d-4e2f-9b7a-1c5d8e9f0a12",
  "pasaje": null
}
```

| Campo | Regla |
|---|---|
| `idOperacion` | Pasaje: el `idOperacion` que envía el validador. Recarga: UUID nuevo |
| `idUsuario` | Dueño de la tarjeta. `null` si la tarjeta es anónima (sin vincular) |
| `tipo` / `naturaleza` | `RECARGA` / `CREDITO` o `PASAJE` / `DEBITO` |
| `monto` | Lo realmente aplicado al saldo (en un pasaje, igual a `montoCobrado`) |
| `idReferencia` | Recarga: la `referencia` que envía recargas-service (obligatoria). Pasaje: `idOperacion` |
| `pasaje` | `null` en las recargas |
| `pasaje.sistema`, `pasaje.estacionRuta` | `null` si el validador no los envía |

En un pasaje, `monto` es el cobro (0.59) y no la tarifa base (0.85), para que `saldoAnterior - monto = saldoResultante`. transacciones-service guarda la tarifa base desde `pasaje.tarifaBase`.

**Outbox.** Cada evento se guarda con una `clave_idempotencia` única (`RECARGA:<referencia>` o `PASAJE:<idOperacion>`), así que una recarga o un pasaje repetido no genera un segundo evento. El publicador envía los pendientes cada `OUTBOX_INTERVALO_MS` (2000 ms por defecto), en orden de creación, y marca `publicado_en`. Si RabbitMQ falla, el evento queda pendiente y se reintenta en la siguiente vuelta. Puede llegar más de una vez (si se cae justo después de enviarlo), así que el consumidor debe descartar `eventId` repetidos.

## 4. Eventos que consume tarjetas-service

### BeneficioAprobado

`datos` completos en [beneficios-service.md](beneficios-service.md) (sección 5). Se usan:

```json
{ "idTarjeta": 42, "porcentajeDescuento": 30.00 }
```

Aplica el porcentaje (0 a 100) **solo a la tarjeta** `idTarjeta`.

### BeneficioVencido

`datos` completos en [beneficios-service.md](beneficios-service.md) (sección 5). Se usa:

```json
{ "idTarjeta": 42 }
```

Pone en 0 el descuento **solo de la tarjeta** `idTarjeta`.

### UsuarioDesactivado

Definido en [usuarios-service.md](usuarios-service.md) (sección 5).

```json
{ "idUsuario": "00000000-0000-4000-8000-000000000001", "desactivadoEn": "2026-11-15T12:30:00Z" }
```

Cambia a `BLOQUEADA` todas las tarjetas del usuario. Una tarjeta bloqueada no admite recargas ni pasajes.

## 5. Errores al consumir

- Se descarta, sin reintentar: JSON inválido, mensaje sin sobre común (`eventId`, `version: 1`, `datos`), datos obligatorios ausentes o inválidos y tarjeta inexistente.
- Otros fallos (por ejemplo, la base caída o una modificación concurrente) devuelven el mensaje a la cola.
- No hay cola de errores (DLQ).
- Todavía no se guarda el `eventId`. Un evento repetido deja el mismo resultado, pero uno atrasado (por ejemplo, un `BeneficioVencido` anterior a un `BeneficioAprobado` más nuevo) puede pisar el valor actual.
