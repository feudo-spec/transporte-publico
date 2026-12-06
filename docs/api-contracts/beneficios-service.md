# beneficios-service — Contrato de API

Servicio responsable de los tipos de beneficio, las solicitudes de los usuarios y los beneficios asignados a las tarjetas. Base de datos: `beneficios_db`. Entidades: `TIPO_BENEFICIO`, `SOLICITUD_BENEFICIO`, `BENEFICIO_ASIGNADO`.

Las convenciones generales (formato JSON, formato de error, JWT y cabecera `Authorization`) son las mismas del [contrato de auth-service](auth-service.md). Este servicio valida los tokens de auth-service con el mismo `JWT_SECRET` y exige `iss = auth-service`.

## 1. Reglas

- El beneficio se solicita y se asigna a **una tarjeta concreta** (RN-07). Una tarjeta tiene como máximo un beneficio vigente.
- Toda solicitud lleva un documento de soporte (RN-12): PDF, JPG o PNG de hasta 5 MB.
- Solo el administrador aprueba o rechaza (RN-05). Al aprobar se crea el beneficio asignado con su vigencia y se publica `BeneficioAprobado`.
- No se puede pedir un beneficio para una tarjeta que ya tiene una solicitud pendiente o un beneficio vigente.
- Antes de registrar la solicitud se consulta a tarjetas-service que la tarjeta exista y sea del usuario (sección 6).
- Las fechas de inicio y fin usan la zona horaria de Panamá. El beneficio es válido hasta el día `fechaFin` inclusive; al día siguiente pasa a `VENCIDO` y se publica `BeneficioVencido`.

Estados de la solicitud: `PENDIENTE`, `APROBADA`, `RECHAZADA`.
Estados del beneficio asignado: `VIGENTE`, `VENCIDO`, `REVOCADO`.

## 2. Tipos de beneficio

```json
{
  "idTipoBeneficio": 1,
  "nombre": "Descuento estudiantil",
  "porcentajeDescuento": 30.00,
  "requisitos": "Constancia de matrícula del periodo vigente y cédula o carné juvenil.",
  "vigenciaMeses": 12,
  "activo": true
}
```

Se cargan tres tipos iniciales: estudiantil (30 %, 12 meses), jubilados y tercera edad (50 %, 24 meses) y personas con discapacidad (40 %, 36 meses).

### GET /api/beneficios/tipos — USUARIO o ADMINISTRADOR

Response 200: lista de tipos. El usuario solo ve los activos; el administrador los ve todos.

### POST /api/beneficios/tipos — ADMINISTRADOR

```json
// Request
{
  "nombre": "Descuento estudiantil",
  "porcentajeDescuento": 30.00,
  "requisitos": "Constancia de matrícula...",
  "vigenciaMeses": 12
}
// Response 201: el tipo creado (activo)
```

`porcentajeDescuento` entre 0.01 y 100 con dos decimales; `vigenciaMeses` entre 1 y 120.

Errores: 400 `VALIDACION`, 409 `TIPO_YA_EXISTE`.

### PUT /api/beneficios/tipos/{idTipoBeneficio} — ADMINISTRADOR

Mismo cuerpo que el POST más `"activo": true|false`. Response 200: el tipo actualizado. Los cambios no afectan a los beneficios ya asignados.

Errores: 400 `VALIDACION`, 404 `TIPO_NO_ENCONTRADO`, 409 `TIPO_YA_EXISTE`.

## 3. Solicitudes

```json
{
  "idSolicitud": 15,
  "idUsuario": "b3f1c9e2-…",
  "idTarjeta": 42,
  "tipoBeneficio": { "idTipoBeneficio": 1, "nombre": "Descuento estudiantil", "porcentajeDescuento": 30.00 },
  "estado": "APROBADA",
  "documentoUrl": "/api/beneficios/solicitudes/15/documento",
  "idRevisor": "9a8b…",
  "motivoRechazo": null,
  "fechaSolicitud": "2026-11-15T12:30:00Z",
  "fechaResolucion": "2026-11-16T09:00:00Z",
  "asignacion": { "idAsignacion": 7, "fechaInicio": "2026-11-16", "fechaFin": "2027-11-16", "estado": "VIGENTE" }
}
```

`asignacion` solo aparece cuando la solicitud fue aprobada.

### POST /api/beneficios/solicitudes — USUARIO

Formulario `multipart/form-data` con los campos `idTipoBeneficio`, `idTarjeta` y `documento` (el archivo).

Response 201: la solicitud con estado `PENDIENTE`.

Errores: 400 `VALIDACION`, 400 `DOCUMENTO_INVALIDO` (falta, está vacío, supera 5 MB o no es PDF/JPG/PNG), 403 `TARJETA_AJENA`, 404 `TIPO_NO_ENCONTRADO`, 404 `TARJETA_NO_ENCONTRADA`, 409 `TIPO_INACTIVO`, 409 `SOLICITUD_PENDIENTE`, 409 `BENEFICIO_VIGENTE`, 503 `SERVICIO_NO_DISPONIBLE` (tarjetas-service no responde).

### GET /api/beneficios/solicitudes/mias — USUARIO o ADMINISTRADOR

Response 200: las solicitudes del usuario del token, de la más reciente a la más antigua.

### GET /api/beneficios/solicitudes/{idSolicitud} — dueño o ADMINISTRADOR

Response 200: la solicitud. Errores: 404 `SOLICITUD_NO_ENCONTRADA` (también si es de otro usuario).

### GET /api/beneficios/solicitudes/{idSolicitud}/documento — dueño o ADMINISTRADOR

Devuelve el archivo con su `Content-Type` (`application/pdf`, `image/jpeg` o `image/png`). Errores: 404 `SOLICITUD_NO_ENCONTRADA`.

### GET /api/beneficios/solicitudes — ADMINISTRADOR

Parámetros opcionales: `estado`, `pagina` (desde 0) y `tamano` (1 a 100, por defecto 20). Ordenadas de la más antigua a la más reciente, para atender primero las que llevan más tiempo esperando.

```json
// Response 200
{ "contenido": [ { "idSolicitud": 15, "...": "..." } ], "pagina": 0, "tamano": 20, "totalElementos": 1, "totalPaginas": 1 }
```

### PUT /api/beneficios/solicitudes/{idSolicitud}/resolucion — ADMINISTRADOR

```json
// Aprobar
{ "estado": "APROBADA" }
// Rechazar
{ "estado": "RECHAZADA", "motivoRechazo": "El documento adjunto no es legible." }
// Response 200: la solicitud resuelta
```

Al aprobar se crea el beneficio asignado (`fechaInicio` = hoy, `fechaFin` = hoy + `vigenciaMeses`) y se publica `BeneficioAprobado`. `motivoRechazo` es obligatorio al rechazar (máximo 200 caracteres).

Antes de aprobar se consulta la tarjeta en tarjetas-service: si ya no es de quien hizo la solicitud (la desvinculó mientras esperaba) responde 409 `TARJETA_DESVINCULADA` y la solicitud sigue pendiente para rechazarla. Así el descuento no le queda al siguiente dueño (RN-07).

Errores: 400 `VALIDACION`, 404 `SOLICITUD_NO_ENCONTRADA`, 409 `SOLICITUD_YA_RESUELTA`, 409 `TARJETA_DESVINCULADA`, 409 `BENEFICIO_VIGENTE`, 503 `SERVICIO_NO_DISPONIBLE` (RabbitMQ o tarjetas-service no disponible; la aprobación se revierte).

**Cambio de dueño:** al desvincular, tarjetas-service pone el descuento de la tarjeta en 0. El beneficio que seguía `VIGENTE` del dueño anterior se marca `REVOCADO` cuando el nuevo dueño pide un beneficio para esa tarjeta o cuando se aprueba una solicitud suya, para que no lo bloquee con `BENEFICIO_VIGENTE`.

## 4. Beneficios asignados

```json
{
  "idAsignacion": 7,
  "idSolicitud": 15,
  "idUsuario": "b3f1c9e2-…",
  "idTarjeta": 42,
  "tipoBeneficio": { "idTipoBeneficio": 1, "nombre": "Descuento estudiantil", "porcentajeDescuento": 30.00 },
  "fechaInicio": "2026-11-16",
  "fechaFin": "2027-11-16",
  "estado": "VIGENTE"
}
```

### GET /api/beneficios/asignados/mios — USUARIO o ADMINISTRADOR

Response 200: los beneficios asignados a las tarjetas del usuario del token.

### GET /api/beneficios/asignados — ADMINISTRADOR

Parámetros opcionales: `estado`, `idTarjeta`, `pagina`, `tamano`. Response 200: página con el mismo formato que las solicitudes.

### POST /api/beneficios/asignados/{idAsignacion}/revocar — ADMINISTRADOR

Sin cuerpo. Cambia el estado a `REVOCADO` y publica `BeneficioVencido`. Response 200: el beneficio asignado.

Errores: 404 `ASIGNACION_NO_ENCONTRADA`, 409 `BENEFICIO_NO_VIGENTE`, 503 `SERVICIO_NO_DISPONIBLE`.

### Errores comunes

Cualquier ruta protegida puede devolver 401 `NO_AUTENTICADO` y 403 `ACCESO_DENEGADO`.

## 5. Eventos

Exchange `transporte.eventos` (tipo `topic`) y sobre común definidos en el contrato de auth-service.

### BeneficioAprobado — lo publica beneficios-service

Routing key `beneficio.aprobado`. Consume: tarjetas-service, que guarda el porcentaje como réplica en la tarjeta.

```json
"datos": {
  "idAsignacion": 7,
  "idSolicitud": 15,
  "idUsuario": "b3f1c9e2-…",
  "idTarjeta": 42,
  "idTipoBeneficio": 1,
  "nombreBeneficio": "Descuento estudiantil",
  "porcentajeDescuento": 30.00,
  "fechaInicio": "2026-11-16",
  "fechaFin": "2027-11-16"
}
```

### BeneficioVencido — lo publica beneficios-service

Routing key `beneficio.vencido`. Consume: tarjetas-service, que pone el descuento de la tarjeta en 0.

```json
"datos": {
  "idAsignacion": 7,
  "idUsuario": "b3f1c9e2-…",
  "idTarjeta": 42,
  "motivo": "VENCIDO",
  "fecha": "2027-11-17"
}
```

`motivo` es `VENCIDO` (lo marca la tarea programada que corre todos los días) o `REVOCADO` (lo hizo un administrador).

## 6. Lo que se necesita de tarjetas-service

Para validar la tarjeta, beneficios-service llama dentro de la red de Docker a:

```
GET /api/tarjetas/{idTarjeta}
Authorization: Bearer <token del usuario que hace la solicitud>
```

y espera, como mínimo:

```json
{ "idTarjeta": 42, "idUsuario": "b3f1c9e2-…", "estado": "ACTIVA" }
```

tarjetas-service responde con la tarjeta completa, donde el dueño viene como `usuarioId`; beneficios-service acepta los dos nombres. Si la tarjeta es anónima (`usuarioId: null`), la solicitud se rechaza con 403 `TARJETA_AJENA`.

- 404 si la tarjeta no existe.
- Si `idUsuario` no coincide con el `sub` del token, la solicitud se rechaza con 403 `TARJETA_AJENA`.

La validación se puede apagar con `TARJETAS_VALIDAR=false` (solo para desarrollo).
