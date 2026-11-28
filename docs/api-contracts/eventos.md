# Eventos RabbitMQ

> **Atención:** tarjetas-service todavía **no** usa el formato acordado. Usa otro exchange, otra routing key para el saldo y no usa el sobre común, así que hoy **no se comunica** con auth, usuarios ni beneficios.

## 1. Formato acordado

- Exchange: `transporte.eventos`, tipo `topic`, durable.
- Los consumidores deben ser idempotentes: el mismo `eventId` puede llegar dos veces.

### Sobre común

```json
{
  "eventId": "uuid",
  "tipo": "SaldoActualizado",
  "version": 1,
  "ocurridoEn": "2026-11-15T12:30:00Z",
  "datos": {}
}
```

### Eventos de tarjetas-service y recargas-service

| Evento | Routing key | Publica | Consume | Estado en tarjetas-service |
|---|---|---|---|---|
| `SaldoActualizado` | `saldo.actualizado` | tarjetas | transacciones | Pendiente |
| `BeneficioAprobado` | `beneficio.aprobado` | beneficios | tarjetas | Pendiente |
| `BeneficioVencido` | `beneficio.vencido` | beneficios | tarjetas | Pendiente |
| `UsuarioDesactivado` | `usuario.desactivado` | usuarios | tarjetas y auth | Pendiente en tarjetas |

recargas-service no publica ni consume eventos.

### SaldoActualizado — `datos` propuestos (pendiente)

```json
{
  "idOperacion": "uuid",
  "idTarjeta": 42,
  "idUsuario": "uuid",
  "tipo": "RECARGA | PASAJE",
  "naturaleza": "CREDITO | DEBITO",
  "monto": 0.85,
  "saldoAnterior": 5.00,
  "saldoResultante": 4.15,
  "idReferencia": "REC-... o id del uso",
  "pasaje": {
    "sistema": "METRO | METROBUS",
    "estacionRuta": "Albrook",
    "tarifaBase": 0.85,
    "descuentoAplicado": 0.26,
    "montoCobrado": 0.59
  }
}
```

Por confirmar: en esta propuesta `monto` y la diferencia de saldos son 0.85, pero `montoCobrado` es 0.59.

### BeneficioAprobado, BeneficioVencido y UsuarioDesactivado

Sus `datos` están definidos en [beneficios-service.md](beneficios-service.md) (sección 5) y [usuarios-service.md](usuarios-service.md) (sección 5). Los beneficios se aplican **por tarjeta** (`idTarjeta`).

## 2. Implementación actual de tarjetas-service

Exchange `transporte.events`, tipo `topic`, durable. Mensajes JSON **sin** sobre común ni `eventId`.

### SaldoActualizado — publica

Routing key `tarjeta.saldo-actualizado`. Se publica después de confirmar la transacción, en cada acreditación y cada uso.

```json
{
  "tarjetaId": "10000000-0000-4000-8000-000000000001",
  "numeroTarjeta": "3849561294731028",
  "usuarioId": "00000000-0000-4000-8000-000000000001",
  "saldoAnterior": 5.00,
  "saldoNuevo": 4.65,
  "monto": 0.35,
  "tipo": "DEBITO",
  "fecha": [2026, 11, 15, 12, 30, 5]
}
```

- `tipo`: `ACREDITACION` o `DEBITO`.
- `fecha`: arreglo `[año, mes, día, hora, minuto, segundo, nanosegundos]`, sin zona horaria. Los ceros finales pueden omitirse.
- Si RabbitMQ falla, el saldo queda confirmado, el error se registra en el log y **el evento se pierde**.

### BeneficioAprobado — consume

Cola `tarjetas.beneficio-aprobado`, routing key `beneficio.aprobado`.

```json
{ "usuarioId": "00000000-0000-4000-8000-000000000001", "porcentajeDescuento": 30.00 }
```

Aplica el porcentaje (0 a 100) a **todas** las tarjetas del usuario.

### BeneficioVencido — consume

Cola `tarjetas.beneficio-vencido`, routing key `beneficio.vencido`.

```json
{ "usuarioId": "00000000-0000-4000-8000-000000000001" }
```

Pone en 0 el descuento de **todas** las tarjetas del usuario.

No hay cola de errores. Un mensaje que no se pueda convertir desde JSON se descarta. Uno que se convierta pero falle al procesarse (por ejemplo, un porcentaje inválido) vuelve a la cola y se reintenta sin límite.
