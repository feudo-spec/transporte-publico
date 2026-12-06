## Plataforma Digital de Transporte Público

Plataforma web para la gestión de la tarjeta nacional de transporte público de Panamá (Metro y Metrobus). Permite consultar saldo, recargar en línea, ver el historial de transacciones y pagos de pasaje, solicitar beneficios o descuentos y administrar cuentas familiares.

Proyecto semestral de Lenguajes de Programación Maestría en Ciencias Computacionales, Universidad Tecnológica de Panamá, II Semestre 2026 Profesor: José Chiru

Integrantes: `Carlos Avilés` y `Didier Villalaz`

## Cómo levantar todo el sistema

Requisito: Docker Desktop. Desde la raíz del repositorio:

```bash
docker compose up -d --build
```

Levanta el frontend, la API Gateway, los 7 microservicios, PostgreSQL (una base y un usuario por servicio) y RabbitMQ
en una red interna. La aplicación queda en `http://localhost`: Nginx sirve el frontend y manda `/api` a la Gateway.
La Gateway (`http://localhost:8080`), Prometheus y Grafana solo se pueden abrir desde la propia máquina (ver
[Monitoreo](#monitoreo)).

Los valores por defecto son para desarrollo (administrador `admin@transporte.pa` / `Admin#2026`). Para cambiarlos,
copiar `.env.example` como `.env` antes del primer arranque. Para borrar también los datos:

```bash
docker compose down -v
```

Si está corriendo el `docker-compose.dev.yml` de la Gateway hay que bajarlo antes, porque también usa el puerto 8080.

## Monitoreo

| Herramienta | Dirección | Uso |
|---|---|---|
| Grafana | `http://localhost:3000` (usuario `admin`, clave `admin`) | Tablero *Transporte Público - General* |
| Prometheus | `http://localhost:9090` | Consultas y estado de los destinos en `/targets` |

Prometheus lee cada 15 segundos `/actuator/prometheus` de la Gateway y de los 7 microservicios, además de las métricas
de RabbitMQ. El tablero muestra qué servicios están arriba, peticiones, errores 5xx, latencia, memoria, CPU,
conexiones a la base y colas de RabbitMQ.

La configuración está en `infra/prometheus/` y `infra/grafana/`. El tablero se carga desde
`infra/grafana/dashboards/`; para conservar un cambio hecho en la interfaz hay que exportar el JSON y reemplazar ese
archivo.

## Simulador de validadores

Representa los validadores del Metro y Metrobus: cobra pasajes a las tarjetas a través de la Gateway con el cliente
`simulador-validadores` (rol `VALIDADOR`). No arranca con `docker compose up`; se ejecuta cuando se necesita:

```bash
docker compose run --rm simulador pasaje 48508819 METRO "5 de Mayo"
docker compose run --rm simulador viajes 48508819 10
```

Comandos, tarifas y estaciones en [simulador-validadores/README.md](simulador-validadores/README.md).
