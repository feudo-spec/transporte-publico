# api-gateway

Punto de entrada único de la Plataforma Digital de Transporte Público. El frontend y el simulador de
validadores solo hablan con la Gateway, y ella reenvía cada petición al microservicio que corresponde.

Contrato: [docs/api-contracts/api-gateway.md](../docs/api-contracts/api-gateway.md)

## Tecnologías

Java 25, Spring Boot 4.0, Spring Cloud Gateway (WebFlux), Spring Security (resource server), Maven.

## Qué hace

- Enruta `/api/auth`, `/api/usuarios`, `/api/tarjetas`, `/api/recargas`, `/api/transacciones`,
  `/api/beneficios` y `/api/familias` a su servicio. Las rutas `/internal/**` no se exponen.
- Valida el JWT (firma HS256, emisor `auth-service` y vencimiento) antes de reenviar. El token se reenvía tal
  cual y cada servicio revisa los roles.
- Limita las peticiones: 60 por minuto por usuario (o por IP si no hay token) y 10 por minuto por IP en
  login, registro, refresh y token.
- Configura CORS para el frontend.
- Responde con el mismo formato de error que los servicios cuando el error es suyo (401, 404, 429, 503).

## Cómo ejecutar en local

Requisitos: JDK 25 y Docker. Los servicios tienen que estar arriba con sus compose.

```bash
docker compose -f docker-compose.dev.yml up -d --build
```

La Gateway queda en el puerto 8080. Sin Docker:

```bash
JWT_SECRET=secreto-solo-para-desarrollo-local-0123456789 ./mvnw spring-boot:run
```

## Pruebas

```bash
./mvnw test
```

Usan un servidor HTTP falso en lugar de los microservicios.
