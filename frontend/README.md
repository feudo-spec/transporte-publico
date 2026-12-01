# Frontend · Plataforma de Transporte Público

React + TypeScript + Vite + Tailwind CSS + `lucide-react`. Funciona sin backend, con datos simulados en memoria
(se reinician al recargar la página, y también se cierra la sesión).

## Ejecutar

Requiere Node 20.19+ o 22.12+.

```bash
npm install
npm run dev        # desarrollo
npm run build      # tsc + build de producción en dist/
npm run preview    # sirve dist/
```

## Cuentas de prueba (contraseña `Demo2026*`)

| Correo | Para probar |
|---|---|
| `ana@correo.pa` | Titular con tarjetas, métodos de pago, beneficio y grupo familiar |
| `admin@correo.pa` | Administrador |
| `rosa@correo.pa` | Cuenta desactivada |

Para agregar un dependiente usa la cédula `8-1111-2222`. El selector **Usuario / Admin** cambia de vista sin
cerrar sesión (solo existe para el prototipo).

## Estructura (`src/`)

| Carpeta | Contenido |
|---|---|
| `types/` | Entidades y DTOs |
| `services/` | `contratos.ts` (interfaces y endpoint de cada operación), `mock/` (implementación simulada) |
| `context/`, `hooks/`, `utils/` | Sesión, avisos, consultas, formularios, dinero, fechas, validaciones |
| `components/` | Interfaz reutilizable, tarjetas, movimientos y layout |
| `features/` | Una carpeta por módulo |

## Conectar el backend

1. Implementa las interfaces de `services/contratos.ts` con `fetch` hacia `/api/**`, enviando `Authorization: Bearer`.
2. Cambia el objeto `api` en `services/index.ts` y reemplaza `CUENTAS_DEMO`.
3. Convierte los importes: el frontend usa **centavos enteros** y el backend decimales (`deDecimal` / `aDecimal`).
4. Traduce los errores al formato `{ codigo, mensaje }` (`ApiError`).

## Diferencias con el backend actual

| Tema | Estado |
|---|---|
| Identificadores | UUID en el frontend, `auth-service`, tarjetas y recargas. |
| Errores | `recargas-service` devuelve `{ timestamp, status, error }`, distinto del contrato de `auth-service`. |
| Tarjetas | No hay listado por usuario autenticado ni campo `alias`. |
| Métodos de pago | No existe `DELETE`. `referencia` debe guardar el token; el frontend envía solo los últimos 4 dígitos. |
| Registro | `fechaNacimiento` es obligatoria en `auth-service`, por eso el formulario la pide. |
| Usuarios, transacciones, beneficios, familias | Endpoints y tipos **propuestos**: sus contratos aún están vacíos. |
| Reactivar usuario | El contrato solo define el evento `UsuarioDesactivado`. |
| Roles | Se validan solo en la interfaz; el backend debe exigirlos con el token. |

## Reglas de ejemplo (por confirmar)

- Recargas de $1.00 a $100.00; límite familiar de $1.00 a $500.00 al mes (aplica a toda recarga a tarjetas del dependiente).
- Beneficios: estudiantil 30 %, jubilados 50 %, discapacidad 40 %. Al aprobar uno, su porcentaje reemplaza al anterior,
  como hace `tarjetas-service`.
- Tarifas del historial: Metro $0.35, Metrobus $0.25.
- Documentos de soporte: PDF, JPG o PNG de hasta 5 MB.
- El vencimiento de un beneficio no retira el descuento en la simulación (en el sistema lo haría `BeneficioVencido`).
