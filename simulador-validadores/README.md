# Simulador de validadores

Programa Java de un solo archivo (`Simulador.java`, sin dependencias) que hace de validador del Metro y Metrobus.
Pide un token con `client_credentials` y reporta cada viaje con `POST /api/tarjetas/{numero}/usos`. tarjetas-service
aplica el descuento del beneficio y descuenta el saldo; transacciones-service lo registra como pago de pasaje.

## Uso

Desde la raíz del repositorio, con el sistema levantado:

```bash
docker compose run --rm simulador help
docker compose run --rm simulador pasaje <numero> [METRO|METROBUS] [estación o ruta]
docker compose run --rm simulador viajes <numero> <cantidad>
docker compose run --rm simulador repetir <numero>
```

| Comando | Qué hace |
|---|---|
| `help` | Muestra los comandos, para qué sirve cada uno, las tarifas y ejemplos. |
| `pasaje` | Cobra un viaje. Sin sistema o sin estación elige uno al azar; la estación se busca por parte del nombre. |
| `viajes` | Cobra varios viajes al azar. Se detiene si la tarjeta se queda sin saldo, está bloqueada o no existe. |
| `repetir` | Envía dos veces el mismo uso (mismo `idOperacion`), como un validador que reintenta: se cobra una sola vez. |

Ejemplos:

```bash
docker compose run --rm simulador pasaje 48508819 METRO Albrook
docker compose run --rm simulador pasaje 48508819 METROBUS "Corredor Sur"
docker compose run --rm simulador viajes 48508819 10
```

Salida:

```
METRO · Línea 1 · 5 de Mayo · tarifa $0.35 · cobrado $0.35 · saldo $4.65
METRO · Línea 2 · Nuevo Tocumen · tarifa $0.50 · descuento $0.15 · cobrado $0.35 · saldo $0.65
RECHAZADO · Línea 3 · Ciudad del Futuro · SALDO_INSUFICIENTE · Saldo insuficiente: saldo 0.13, requerido 0.35
```

El validador no puede listar tarjetas; los números se sacan de "Tarjetas disponibles" en el panel del administrador o
de "Mis tarjetas".

## Tarifas

| Sistema | Tarifa |
|---|---|
| Metro, Línea 1 | $0.35 |
| Metro, Líneas 2 y 3 | $0.50 |
| Metrobus, rutas normales | $0.25 |
| Metrobus, corredores | $0.75 |

Las estaciones, rutas y tarifas están al inicio de `Simulador.java`.

## Configuración

| Variable | Por defecto | En Docker Compose |
|---|---|---|
| `GATEWAY_URL` | `http://localhost:8080` | `http://api-gateway:8080` |
| `VALIDADOR_CLIENT_ID` | `simulador-validadores` | igual |
| `VALIDADOR_CLIENT_SECRET` | (obligatorio) | el de `.env`, el mismo que usa auth-service |

Sin Docker, con JDK 25: `java Simulador.java pasaje <numero>` (con las variables anteriores).
