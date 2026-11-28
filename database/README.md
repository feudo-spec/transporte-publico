# Modelo de datos

PostgreSQL, **una base de datos por microservicio**. El modelo parte de los datos simulados del frontend
(`frontend/src/services/mock/db.ts` y `frontend/src/types/`) y de las tablas que ya existen en el backend.

## Diagrama

Línea continua: llave foránea. Línea punteada: referencia lógica entre bases de datos (sin llave foránea;
la valida el servicio).

```mermaid
erDiagram
    credencial ||--o{ credencial_rol : tiene
    rol ||--o{ credencial_rol : asignado
    rol ||--o{ rol_permiso : incluye
    permiso ||--o{ rol_permiso : otorgado
    credencial ||--o{ refresh_token : emite

    usuario ||..|| credencial : "id_usuario"
    usuario ||..o{ tarjetas : posee
    usuario ||..o{ metodos_pago : registra
    usuario ||..o{ solicitud_beneficio : solicita
    usuario ||..o| grupo_familiar : "es titular"
    usuario ||..o| miembro_familiar : "es dependiente"

    metodos_pago ||--o{ recargas : paga
    tarjetas ||..o{ recargas : recibe
    tarjetas ||..o{ transaccion : genera

    beneficio ||--o{ beneficio_requisito : exige
    beneficio ||--o{ solicitud_beneficio : "se pide en"
    grupo_familiar ||--o{ miembro_familiar : agrupa

    credencial {
        bigserial id_credencial PK
        uuid id_usuario UK
        varchar correo UK
        varchar password_hash
        varchar estado
        smallint intentos_fallidos
        timestamptz ultimo_acceso
        timestamptz fecha_creacion
    }
    rol {
        serial id_rol PK
        varchar nombre UK
        varchar descripcion
    }
    permiso {
        serial id_permiso PK
        varchar codigo UK
        varchar descripcion
    }
    credencial_rol {
        bigint id_credencial PK, FK
        int id_rol PK, FK
        timestamptz fecha_asignacion
    }
    rol_permiso {
        int id_rol PK, FK
        int id_permiso PK, FK
    }
    refresh_token {
        bigserial id_token PK
        bigint id_credencial FK
        varchar token_hash UK
        timestamptz expira_en
        boolean revocado
    }
    usuario {
        uuid id_usuario PK
        varchar cedula UK
        varchar nombres
        varchar apellidos
        varchar correo UK
        date fecha_nacimiento
        varchar telefono
        boolean activo
        timestamptz creado_en
    }
    tarjetas {
        uuid id PK
        varchar numero_tarjeta UK
        uuid usuario_id
        numeric saldo
        varchar estado
        numeric porcentaje_descuento
        int version
        varchar alias
    }
    metodos_pago {
        uuid id PK
        uuid usuario_id
        varchar tipo
        varchar alias
        varchar referencia
        boolean activo
        timestamp fecha_creacion
    }
    recargas {
        uuid id PK
        uuid tarjeta_id
        uuid usuario_id
        uuid metodo_pago_id FK
        numeric monto
        varchar estado
        varchar referencia_pago UK
        timestamp fecha_recarga
    }
    transaccion {
        uuid id PK
        uuid evento_id UK
        uuid tarjeta_id
        uuid usuario_id
        varchar tipo
        timestamptz fecha
        numeric monto
        numeric saldo_resultante
        varchar referencia_pago UK
        varchar metodo_pago
        varchar medio
        varchar lugar
        numeric tarifa_base
        numeric descuento_aplicado
    }
    beneficio {
        uuid id PK
        varchar nombre UK
        varchar descripcion
        numeric porcentaje_descuento
        smallint vigencia_meses
    }
    beneficio_requisito {
        uuid beneficio_id PK, FK
        smallint orden PK
        varchar descripcion
    }
    solicitud_beneficio {
        uuid id PK
        uuid beneficio_id FK
        uuid usuario_id
        varchar estado
        varchar documento_nombre
        int documento_tamano_bytes
        varchar documento_ruta
        timestamptz fecha_solicitud
        timestamptz fecha_resolucion
        timestamptz vigente_hasta
        varchar motivo_rechazo
    }
    grupo_familiar {
        uuid id PK
        varchar nombre
        uuid titular_id UK
        timestamptz creado_en
    }
    miembro_familiar {
        uuid grupo_id PK, FK
        uuid usuario_id PK, UK
        varchar parentesco
        numeric limite_mensual_recarga
        timestamptz agregado_en
    }
```

## Bases de datos

| Base | Servicio | Tablas | Esquema | Datos de ejemplo |
|---|---|---|---|---|
| `auth_db` | auth | `credencial`, `rol`, `permiso`, `credencial_rol`, `rol_permiso`, `refresh_token` | Flyway de `auth-service` (rama `develop`) | `datos/auth_db.sql` |
| `usuarios_db` | usuarios | `usuario` | `esquema/usuarios_db.sql` | `datos/usuarios_db.sql` |
| `tarjetas_db` | tarjetas | `tarjetas` | `esquema/tarjetas_db.sql` | `datos/tarjetas_db.sql` |
| `recargas_db` | recargas | `metodos_pago`, `recargas` | `esquema/recargas_db.sql` | `datos/recargas_db.sql` |
| `transacciones_db` | transacciones | `transaccion` | `esquema/transacciones_db.sql` | `datos/transacciones_db.sql` |
| `beneficios_db` | beneficios | `beneficio`, `beneficio_requisito`, `solicitud_beneficio` | `esquema/beneficios_db.sql` | `datos/beneficios_db.sql` |
| `familias_db` | familia | `grupo_familiar`, `miembro_familiar` | `esquema/familias_db.sql` | `datos/familias_db.sql` |

## Crear las bases

Desde la carpeta `database/`, para cada base (ejemplo con `tarjetas_db`):

```bash
createdb -U postgres tarjetas_db
psql -U postgres -d tarjetas_db -v ON_ERROR_STOP=1 -f esquema/tarjetas_db.sql
psql -U postgres -d tarjetas_db -v ON_ERROR_STOP=1 -f datos/tarjetas_db.sql   # opcional
```

En Supabase o Neon, pega los mismos archivos en el editor SQL de cada base. Los scripts son para bases vacías.
Los datos de ejemplo son ficticios, usan la contraseña `Demo2026*` y **no deben cargarse en producción**.

## Identificadores

Todas las entidades de negocio usan **UUID**, generado por la base (`gen_random_uuid()`, PostgreSQL 13 o superior)
o por Hibernate (`GenerationType.UUID`). `usuario.id_usuario` no se genera aquí: lo asigna `auth-service`.

Las llaves internas de `auth_db` (`id_credencial`, `id_rol`, `id_permiso`, `id_token`) siguen siendo numéricas,
porque las define la migración de `auth-service` y no salen del servicio.

`tarjetas-service` y `recargas-service` ya usan UUID. Una base creada antes con identificadores enteros **no es
compatible**: hay que recrear sus tablas (o migrar los datos) antes de arrancar los servicios.

## Pendiente en el backend

- `tarjetas.alias` es nuevo; la entidad `Tarjeta` todavía no lo tiene.
- Para llenar `transaccion` con un pago de pasaje hacen falta estación o ruta, medio, tarifa base y descuento.
  `UsoRequest` solo recibe `monto` y `SaldoActualizadoEvent` no envía esos datos ni un identificador de evento.
  La recarga tampoco envía referencia ni método de pago.

## Qué no se guarda (se calcula)

| Dato del frontend | Origen |
|---|---|
| Importes en centavos | La base usa `NUMERIC(10,2)` |
| `recargadoEsteMes` y disponible mensual | Suma de las recargas del mes a las tarjetas del dependiente (`recargas`) |
| Nombre y cédula de un miembro o solicitante | `usuarios-service` |
| Estado "Vencido" de un beneficio | `estado = 'APROBADO'` y `vigente_hasta` ya pasó |
| Roles y estado activo en el perfil | `auth_db`; `usuario.activo` se sincroniza con el evento `UsuarioDesactivado` |

## Reglas que debe validar cada servicio

La base no puede garantizarlas por sí sola:

- Solo las tarjetas `ACTIVA` reciben recargas y pagan pasajes.
- Recargas entre $1.00 y $100.00, sin superar el límite familiar del mes.
- El método de pago pertenece a quien paga y está activo.
- No se admite una nueva solicitud de un beneficio que sigue vigente.
- El titular de un grupo no puede ser dependiente, ni un dependiente crear otro grupo.
