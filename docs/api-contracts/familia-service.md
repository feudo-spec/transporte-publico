# familia-service — Contrato de API

Servicio responsable de los grupos familiares: quién es el titular y quiénes son los miembros. Puerto `8087`. Base de datos propia `familia_db` (PostgreSQL, puerto local 5436), creada con Flyway. Tablas según la Figura 2: `grupo_familiar` y `miembro_grupo`.

Este documento describe **lo que hace el código hoy**, salvo donde se indica **pendiente**. Lo que todavía no existe está en la sección 8.

## 1. Convenciones

- JSON, UTF-8, nombres en `camelCase`.
- `id` de familia y de miembro: numérico. `usuarioId`: UUID (el `sub` del JWT).
- Fechas: ISO-8601 en UTC.

## 2. Autenticación y roles

Cabecera `Authorization: Bearer <accessToken>`. El token lo emite auth-service (ver [auth-service.md](auth-service.md)). Se valida HS256 con `JWT_SECRET` (mínimo 32 caracteres) e `iss = auth-service`; los roles salen del claim `roles`.

| Endpoint | Acceso |
|---|---|
| `POST /api/familias` | `USUARIO` o `ADMINISTRADOR` |
| `POST /api/familias/{id}/miembros` | Titular de esa familia o `ADMINISTRADOR` |
| `PATCH /api/familias/{familiaId}/miembros/{usuarioId}` | Titular de esa familia o `ADMINISTRADOR` |
| `DELETE /api/familias/{familiaId}/miembros/{usuarioId}` | Titular de esa familia o `ADMINISTRADOR` |
| `DELETE /api/familias/{familiaId}` | Titular de esa familia o `ADMINISTRADOR` |
| `GET /api/familias/{id}` | Miembro de la familia o `ADMINISTRADOR` |
| `GET /api/familias/mia` | El titular de una familia (usuario del token) |
| `GET /api/familias/titular/{usuarioId}` | El propio usuario o `ADMINISTRADOR` |
| `GET /internal/familia/titular/{usuarioId}` | Cualquier token válido (sección 5) |
| `GET /internal/familia/miembros/{usuarioId}` | Cualquier token válido (sección 5) |

Rutas sin token: `/swagger-ui.html`, `/swagger-ui/**` y `/v3/api-docs/**`.

## 3. Familia

```json
{
  "id": 1,
  "nombre": "Familia Pérez",
  "estado": "ACTIVO",
  "fechaCreacion": "2026-11-15T12:30:00Z",
  "titularId": "00000000-0000-4000-8000-000000000001",
  "miembros": [
    {
      "id": 1, "usuarioId": "00000000-0000-4000-8000-000000000001", "esTitular": true,
      "rolEnGrupo": "TITULAR", "parentesco": null, "limiteMensualRecarga": null, "fechaAlta": "2026-11-15"
    },
    {
      "id": 2, "usuarioId": "00000000-0000-4000-8000-000000000002", "esTitular": false,
      "rolEnGrupo": "DEPENDIENTE", "parentesco": "HIJO", "limiteMensualRecarga": 30.00, "fechaAlta": "2026-11-16"
    }
  ]
}
```

Reglas:

- Quien crea la familia queda como titular. El titular no se puede cambiar.
- Un usuario pertenece a una sola familia, como titular o como miembro.
- `miembros` incluye al titular y está ordenado por orden de ingreso.
- `rolEnGrupo`: `TITULAR` o `DEPENDIENTE`. `esTitular` se mantiene por compatibilidad y equivale a `rolEnGrupo = TITULAR`.
- `parentesco` (solo dependientes): `HIJO`, `CONYUGE`, `PADRE_MADRE`, `HERMANO` u `OTRO`. El titular tiene `null`.
- `fechaAlta`: fecha (sin hora) en que entró al grupo.
- Cada dependiente tiene un `limiteMensualRecarga`; el titular no tiene límite. Lo aplica recargas-service.
- Los dependientes agregados antes de este cambio quedan con `parentesco: null`.

## 4. Endpoints

### POST /api/familias

```json
// Request
{ "nombre": "Familia Pérez" }
```

`nombre` es obligatorio, de hasta 80 caracteres; se recortan los espacios de los extremos. El titular sale del token.

Response **201**: la familia.

Códigos: 201, 400 `VALIDACION`, 401, 403, 409 `USUARIO_YA_EN_FAMILIA`.

### POST /api/familias/{id}/miembros

```json
// Request
{ "cedula": "8-123-456", "parentesco": "HIJO", "limiteMensualRecarga": 30.00 }
```

Agrega un dependiente buscándolo por cédula en usuarios-service.

| Campo | Regla |
|---|---|
| `cedula` | Obligatoria, hasta 20 caracteres |
| `parentesco` | Obligatorio: `HIJO`, `CONYUGE`, `PADRE_MADRE`, `HERMANO` u `OTRO` |
| `limiteMensualRecarga` | Obligatorio, entre 1.00 y 500.00, con hasta 2 decimales |

Comprobaciones, en este orden:

1. La familia existe y quien llama es su titular o un `ADMINISTRADOR`.
2. Existe un usuario con esa cédula en usuarios-service (sección 6).
3. Su `estado` es `ACTIVO`.
4. No pertenece ya a una familia.

Response **201**: la familia completa.

| Código | `codigo` | Causa |
|---|---|---|
| 201 | | Miembro agregado |
| 400 | `VALIDACION` | Datos inválidos |
| 401 | `NO_AUTENTICADO` | Sin token válido |
| 403 | `ACCESO_DENEGADO` | No es el titular |
| 404 | `FAMILIA_NO_ENCONTRADA` | La familia no existe |
| 404 | `USUARIO_NO_ENCONTRADO` | No hay usuario con esa cédula |
| 409 | `USUARIO_YA_EN_FAMILIA` | Ya pertenece a una familia |
| 422 | `USUARIO_INACTIVO` | El estado no es `ACTIVO` |
| 503 | `SERVICIO_NO_DISPONIBLE` | No se pudo comprobar el usuario; no se agrega |

Esta comprobación se hace solo al agregar un miembro. Al crear una familia no se consulta a usuarios-service, y un usuario desactivado después sigue en su familia.

### PATCH /api/familias/{familiaId}/miembros/{usuarioId}

Cambia el límite mensual de un dependiente.

```json
// Request
{ "limiteMensualRecarga": 50.00 }
```

`limiteMensualRecarga` es obligatorio, entre 1.00 y 500.00, con hasta 2 decimales. El nuevo límite se aplica desde la siguiente recarga; lo ya recargado en el mes sigue contando.

Response **200**: la familia completa.

Códigos: 200, 400 `VALIDACION` (JSON o identificador mal formado), 401, 403 `ACCESO_DENEGADO`, 404 `FAMILIA_NO_ENCONTRADA` o `MIEMBRO_NO_ENCONTRADO`, 409 `OPERACION_SOBRE_TITULAR` (el titular no tiene límite), 422 `LIMITE_INVALIDO`.

### DELETE /api/familias/{familiaId}/miembros/{usuarioId}

Saca a un dependiente de la familia. Deja de tener límite y puede entrar en otra familia.

Response **204**, sin cuerpo.

Códigos: 204, 400, 401, 403 `ACCESO_DENEGADO`, 404 `FAMILIA_NO_ENCONTRADA` o `MIEMBRO_NO_ENCONTRADO`, 409 `OPERACION_SOBRE_TITULAR` (el titular no se puede eliminar).

### DELETE /api/familias/{familiaId}

Elimina la familia y todos sus miembros, sin conservar historial. Las cuentas y tarjetas no se tocan.

Response **204**, sin cuerpo.

Códigos: 204, 400, 401, 403 `ACCESO_DENEGADO`, 404 `FAMILIA_NO_ENCONTRADA`.

### GET /api/familias/{id}

Response **200**: la familia.

Códigos: 200, 400, 401, 403, 404 `FAMILIA_NO_ENCONTRADA`.

### GET /api/familias/mia

La familia de la que el usuario del token es titular, con datos de cada miembro que guardan otros servicios:

```json
{
  "id": 1, "nombre": "Familia Pérez", "estado": "ACTIVO", "fechaCreacion": "2026-11-15T12:30:00Z",
  "titularId": "00000000-0000-4000-8000-000000000001",
  "miembros": [
    {
      "id": 1, "usuarioId": "00000000-0000-4000-8000-000000000001", "esTitular": true, "rolEnGrupo": "TITULAR",
      "parentesco": null, "limiteMensualRecarga": null, "fechaAlta": "2026-11-15",
      "nombre": "Ana Pérez", "cedula": "8-123-456", "recargadoEsteMes": null
    },
    {
      "id": 2, "usuarioId": "00000000-0000-4000-8000-000000000002", "esTitular": false, "rolEnGrupo": "DEPENDIENTE",
      "parentesco": "HIJO", "limiteMensualRecarga": 30.00, "fechaAlta": "2026-11-16",
      "nombre": "Luis Pérez", "cedula": "8-765-432", "recargadoEsteMes": 12.50
    }
  ]
}
```

- `nombre` (nombres y apellidos) y `cedula` salen de usuarios-service.
- `recargadoEsteMes` sale de recargas-service, solo para los dependientes: lo que lleva recargado en el mes y cuenta para su límite.
- Si usuarios-service o recargas-service no responden, la familia se devuelve igual con esos campos en `null`.

Códigos: 200, 401, 403, 404 `NO_ES_TITULAR` (no es titular, aunque sea dependiente de una familia).

### GET /api/familias/titular/{usuarioId}

Response **200**: la familia de la que `usuarioId` es titular.

Códigos: 200, 400, 401, 403, 404 `NO_ES_TITULAR` (también si es un miembro que no es titular).

## 5. Endpoint interno

### GET /internal/familia/titular/{usuarioId}

Para otros microservicios, dentro de la red interna y reenviando el token del usuario. La Gateway **no** debe exponer `/internal/**`.

```json
// Response 200: titular
{
  "usuarioId": "00000000-0000-4000-8000-000000000001",
  "esTitular": true,
  "familiaId": 1,
  "dependientes": ["00000000-0000-4000-8000-000000000002"]
}
// Response 200: no es titular
{ "usuarioId": "00000000-0000-4000-8000-000000000002", "esTitular": false, "familiaId": null, "dependientes": [] }
```

Responde 200 aunque el usuario no exista. Cualquier token válido, de cualquier rol, puede consultar a cualquier usuario.

Códigos: 200, 400, 401.

### GET /internal/familia/miembros/{usuarioId}

Lo usa recargas-service para aplicar el límite mensual, reenviando el token del usuario que paga.

```json
// Response 200: dependiente
{ "esDependiente": true, "familiaId": 1, "limiteMensualRecarga": 30.00 }
// Response 200: titular, sin familia o inexistente
{ "esDependiente": false, "familiaId": null, "limiteMensualRecarga": null }
```

Un dependiente agregado antes de existir el límite responde `esDependiente: true` con `limiteMensualRecarga: null` (sin límite).

Cualquier token válido puede consultar a cualquier usuario.

Códigos: 200, 400, 401.

## 6. Comunicación con otros servicios

### usuarios-service

Mediante OpenFeign, a `USUARIOS_SERVICE_URL` (por defecto `http://localhost:8082`), **reenviando el token** de quien agrega el miembro. Tiempos de espera: 3 s para conectar y 5 s para leer. Contrato en [usuarios-service.md](usuarios-service.md).

```
GET /internal/usuarios/cedula/{cedula}
Authorization: Bearer <accessToken>
```

```json
// Response 200
{ "idUsuario": "uuid", "cedula": "8-123-456", "nombres": "Ana", "apellidos": "Pérez", "estado": "ACTIVO" }
```

familia-service usa `idUsuario` (lo guarda como `id_usuario` del miembro) y `estado`. Un 404 se interpreta como cédula inexistente; otro error, un tiempo agotado o una respuesta sin `idUsuario` o sin `estado` producen 503.

Para `GET /api/familias/mia` llama también a `GET /internal/usuarios?ids=...` con los ids de los miembros.

### recargas-service

Mediante OpenFeign, a `RECARGAS_SERVICE_URL` (por defecto `http://localhost:8084`), reenviando el token. Tiempos de espera: 3 s para conectar y 5 s para leer. Solo para `GET /api/familias/mia`:

```
GET /internal/recargas/recargado-mes?usuarios={dependientes}
Authorization: Bearer <accessToken>
```

Contrato en [recargas-service.md](recargas-service.md).

## 7. Errores

```json
{
  "codigo": "USUARIO_YA_EN_FAMILIA",
  "mensaje": "El usuario ya pertenece a una familia",
  "timestamp": "2026-11-15T12:30:00Z",
  "ruta": "/api/familias"
}
```

| HTTP | `codigo` |
|---|---|
| 400 | `VALIDACION` |
| 401 | `NO_AUTENTICADO` |
| 403 | `ACCESO_DENEGADO` |
| 404 | `FAMILIA_NO_ENCONTRADA`, `MIEMBRO_NO_ENCONTRADO`, `NO_ES_TITULAR`, `USUARIO_NO_ENCONTRADO` |
| 409 | `USUARIO_YA_EN_FAMILIA`, `OPERACION_SOBRE_TITULAR`, `CONFLICTO` (dos operaciones simultáneas) |
| 422 | `LIMITE_INVALIDO` (solo al cambiar un límite; al agregar un miembro es 400), `USUARIO_INACTIVO` |
| 503 | `SERVICIO_NO_DISPONIBLE` |

Otros errores (ruta o método inexistente, `Content-Type` no admitido, fallo interno) usan el formato estándar de Spring Boot.

Este servicio no publica ni consume eventos de RabbitMQ.
