# transacciones-service

Servicio de historial de la Plataforma Digital de Transporte Público.
Guarda cada recarga y cada pasaje que informa tarjetas-service (tablas `TRANSACCION` y `PAGO_PASAJE`)
y permite consultarlos. No modifica saldos: el saldo solo lo cambia tarjetas-service.

Contrato de API: [docs/api-contracts/transacciones-service.md](../docs/api-contracts/transacciones-service.md)

## Tecnologías

Java 25, Spring Boot 4.0, Spring Security (resource server), Spring Data JPA, PostgreSQL, Flyway, RabbitMQ,
OpenFeign, Maven.

## Endpoints

| Método y ruta | Acceso | Descripción |
|---|---|---|
| `GET /api/transacciones?tarjeta={idTarjeta}` | USUARIO, ADMINISTRADOR | Historial paginado, filtros por `tipo`, `desde` y `hasta` |
| `GET /api/transacciones/pagos?tarjeta={idTarjeta}` | USUARIO, ADMINISTRADOR | Pagos de pasaje, filtros por `sistema`, `desde` y `hasta` |
| `GET /actuator/health` | público | Estado del servicio |
| `GET /actuator/prometheus` | público | Métricas para Prometheus |

Antes de responder consulta la tarjeta en tarjetas-service con el token del usuario: así se sabe si es el dueño,
el titular de su cuenta familiar o un administrador.

## Eventos

- Consume `SaldoActualizado` (cola `transacciones.saldo-actualizado`). Si llega dos veces, la segunda se ignora
  por el `idOperacion`. Si llega mal formado, pasa a `transacciones.saldo-actualizado.dlq`.

## Cómo ejecutar en local

Requisitos: JDK 25 y Docker. Primero tiene que estar arriba el compose de auth-service (por su RabbitMQ)
y tarjetas-service.

```bash
docker compose -f docker-compose.dev.yml up -d --build
```

La base queda en el puerto 5439 del PC y el servicio en el 8085. Las tablas las crea Flyway al arrancar.
