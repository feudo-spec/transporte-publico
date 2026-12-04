# usuarios-service — Contrato de API

Servicio responsable del perfil personal de los usuarios. Base de datos: `usuarios_db`. Entidad: `USUARIO`.

Las convenciones generales (formato JSON, formato de error, JWT y cabecera `Authorization`) son las mismas del [contrato de auth-service](auth-service.md). Este servicio no emite tokens: valida los que emite auth-service con el mismo `JWT_SECRET` y exige `iss = auth-service`.

## 1. Datos del perfil

```json
{
  "idUsuario": "b3f1c9e2-5a41-4c7e-9d0a-1f2e3a4b5c6d",
  "cedula": "8-123-456",
  "nombres": "Ana",
  "apellidos": "Pérez",
  "fechaNacimiento": "2000-05-17",
  "correo": "ana@mail.com",
  "telefono": "6000-0000",
  "estado": "ACTIVO",
  "fechaRegistro": "2026-11-15T12:30:00Z"
}
```

- `idUsuario` es el mismo `sub` del JWT y lo genera auth-service en el registro.
- `estado`: `ACTIVO` o `DESACTIVADO`.
- `fechaNacimiento` usa el formato `yyyy-MM-dd`.
- El perfil se crea al consumir el evento `UsuarioRegistrado`. No hay endpoint para crearlo.

## 2. Endpoints del usuario

### GET /api/usuarios/me — USUARIO o ADMINISTRADOR

Devuelve el perfil del usuario del token.

Response 200: el perfil de la sección 1.

Errores: 404 `PERFIL_NO_ENCONTRADO` (por ejemplo, si el evento de registro todavía no se procesó).

### PUT /api/usuarios/me — USUARIO o ADMINISTRADOR

```json
// Request
{
  "nombres": "Ana María",
  "apellidos": "Pérez",
  "fechaNacimiento": "2000-05-17",
  "telefono": "6111-1111"
}
// Response 200: el perfil actualizado
```

`telefono` es opcional; los demás campos son obligatorios. La cédula y el correo no se pueden cambiar.

Errores: 400 `VALIDACION`, 403 `USUARIO_DESACTIVADO`, 404 `PERFIL_NO_ENCONTRADO`.

## 3. Endpoints del administrador

### GET /api/usuarios — ADMINISTRADOR

Parámetros opcionales: `cedula`, `estado` (`ACTIVO` o `DESACTIVADO`), `pagina` (desde 0, por defecto 0) y `tamano` (1 a 100, por defecto 20). Ordenado del más reciente al más antiguo.

```json
// Response 200
{
  "contenido": [ { "idUsuario": "b3f1c9e2-…", "cedula": "8-123-456", "...": "..." } ],
  "pagina": 0,
  "tamano": 20,
  "totalElementos": 1,
  "totalPaginas": 1
}
```

Errores: 400 `VALIDACION` (estado, página o tamaño inválidos).

### GET /api/usuarios/{idUsuario} — ADMINISTRADOR

Response 200: el perfil de la sección 1.

Errores: 404 `USUARIO_NO_ENCONTRADO`.

### POST /api/usuarios/{idUsuario}/desactivar — ADMINISTRADOR

Sin cuerpo. Cambia el estado a `DESACTIVADO` y publica `UsuarioDesactivado`.

Response 200: el perfil con `estado: "DESACTIVADO"`.

Errores: 404 `USUARIO_NO_ENCONTRADO`, 409 `USUARIO_YA_DESACTIVADO`, 503 `SERVICIO_NO_DISPONIBLE` (RabbitMQ no disponible; el cambio se revierte).

## 4. Endpoints internos

La Gateway **no** expone `/internal/**`. Los llama familia-service dentro de la red de Docker, reenviando el token del usuario que hizo la petición.

### GET /internal/usuarios?ids={id1},{id2} — cualquier token válido

Lo usa familia-service para mostrar el nombre y la cédula de los miembros de una familia. `ids` también se puede repetir (`ids=a&ids=b`), hasta 100.

```json
// Response 200
[
  { "idUsuario": "b3f1c9e2-…", "cedula": "8-123-456", "nombres": "Ana", "apellidos": "Pérez", "estado": "ACTIVO" }
]
```

Los ids que no existen no vienen en la lista. Errores: 400 `VALIDACION` (más de 100 ids o un id inválido).

### GET /internal/usuarios/cedula/{cedula} — cualquier token válido

Lo usa familia-service para validar a un miembro por cédula.

```json
// Response 200
{
  "idUsuario": "b3f1c9e2-…",
  "cedula": "8-123-456",
  "nombres": "Ana",
  "apellidos": "Pérez",
  "estado": "ACTIVO"
}
```

Los dos endpoints internos solo devuelven estos campos; el correo, el teléfono y la fecha de nacimiento no salen del servicio.

Errores: 404 `USUARIO_NO_ENCONTRADO`.

### Errores comunes

Cualquier ruta protegida puede devolver 401 `NO_AUTENTICADO` (sin token, vencido, firma inválida o emisor distinto de `auth-service`) y 403 `ACCESO_DENEGADO` (sin el rol necesario).

## 5. Eventos

Exchange `transporte.eventos` (tipo `topic`) y sobre común definidos en el contrato de auth-service.

### UsuarioRegistrado — lo consume usuarios-service

Routing key `usuario.registrado`. Cola `usuarios.usuario-registrado`. Formato definido en el contrato de auth-service.

- Crea el perfil con estado `ACTIVO`.
- Es idempotente: si el `idUsuario` ya existe, el evento se ignora.
- Si la cédula o el correo ya pertenecen a otro usuario, el evento no se procesa y pasa a la cola `usuarios.usuario-registrado.dlq` para revisarlo a mano.

### UsuarioDesactivado — lo publica usuarios-service

Routing key `usuario.desactivado`. Consumen: auth-service (cola `auth.usuario-desactivado`) y tarjetas-service.

```json
"datos": { "idUsuario": "b3f1c9e2-…", "desactivadoEn": "2026-11-15T12:30:00Z" }
```
