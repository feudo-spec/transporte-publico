# api-gateway — Contrato

Punto de entrada único del sistema, puerto 8080. No tiene base de datos. El frontend y el simulador de validadores
llaman siempre a la Gateway; los microservicios no se exponen directamente.

## 1. Rutas

| Prefijo | Servicio | Puerto interno |
|---|---|---|
| `/api/auth/**` | auth-service | 8081 |
| `/api/usuarios/**` | usuarios-service | 8082 |
| `/api/tarjetas/**` | tarjetas-service | 8083 |
| `/api/recargas/**` | recargas-service | 8084 |
| `/api/transacciones/**` | transacciones-service | 8085 |
| `/api/beneficios/**` | beneficios-service | 8086 |
| `/api/familias/**` | familia-service | 8087 |

La ruta, los parámetros, el cuerpo y las cabeceras se reenvían sin cambios. Las URLs de los servicios se configuran
con variables de entorno (`AUTH_SERVICE_URL`, `USUARIOS_SERVICE_URL`, etc.).

Las rutas `/internal/**` de los servicios no tienen ruta en la Gateway: desde afuera responden 404.

## 2. Autenticación

Rutas públicas: `/api/auth/registro`, `/api/auth/login`, `/api/auth/refresh`, `/api/auth/oauth2/token`,
`/actuator/health`, `/actuator/prometheus` y las peticiones `OPTIONS` de CORS.

El resto de `/api/**` exige `Authorization: Bearer <accessToken>`. La Gateway revisa:

- Firma HS256 con `JWT_SECRET` (el mismo de auth-service).
- Emisor `auth-service`.
- Que no esté vencido.

Si algo falla responde 401 `NO_AUTENTICADO` y la petición no llega al servicio. Si el token es válido se reenvía
igual; los roles y los permisos sobre cada recurso los revisa el servicio, que puede responder 403.

## 3. Límite de peticiones

Ventana fija de un minuto:

| Ruta | Límite | Se cuenta por |
|---|---|---|
| `/api/auth/login`, `/registro`, `/refresh`, `/oauth2/token` | 10 | IP |
| Resto de `/api/**` | 60 | Usuario del token (`sub`), o IP si no hay token |

La IP se toma del último valor de `X-Forwarded-For` (lo agrega el Nginx del frontend) o de la conexión.
Los límites se cambian con `LIMITE_AUTENTICACION_POR_MINUTO` y `LIMITE_POR_MINUTO`. El conteo se guarda en memoria,
por lo que vale para una sola instancia de la Gateway.

Al pasarse responde 429 `LIMITE_EXCEDIDO` con la cabecera `Retry-After` (segundos que faltan para la siguiente ventana).

## 4. CORS

Orígenes permitidos en `CORS_ORIGENES`, por defecto `http://localhost:5173,http://localhost`. Métodos `GET`, `POST`,
`PUT`, `PATCH`, `DELETE`, `OPTIONS`; cabeceras `Authorization` y `Content-Type`. Un preflight de otro origen recibe 403.

## 5. Errores propios de la Gateway

Mismo formato que los servicios:

```json
{ "codigo": "NO_AUTENTICADO", "mensaje": "Token ausente, vencido o inválido", "timestamp": "2026-12-01T15:00:00Z", "ruta": "/api/tarjetas" }
```

| HTTP | Código | Cuándo |
|---|---|---|
| 401 | `NO_AUTENTICADO` | Falta el token, está vencido, la firma no es válida o el emisor no es `auth-service` |
| 404 | `NO_ENCONTRADO` | La ruta no corresponde a ningún servicio |
| 429 | `LIMITE_EXCEDIDO` | Se pasó el límite de peticiones |
| 503 | `SERVICIO_NO_DISPONIBLE` | El servicio no responde (caído o tardó más de 15 s) |

Cualquier otra respuesta (incluidos los errores 400, 403, 404 o 409 de negocio) viene del servicio y se devuelve tal cual.

## 6. Monitoreo

`GET /actuator/health` y `GET /actuator/prometheus`, públicos.
