# Frontend · Plataforma de Transporte Público

React 19 + TypeScript + Vite + Tailwind CSS + `lucide-react`. Habla con el backend solo a través de la API Gateway
(`/api/**`). También puede funcionar sin backend, con datos simulados en el navegador.

## Ejecutar

Con `docker compose up -d --build` en la raíz el frontend queda en `http://localhost`: el contenedor compila la app y
la sirve con Nginx, que manda `/api` a la Gateway (`Dockerfile` y `nginx.conf`).

Para desarrollar sin reconstruir la imagen (requiere Node 20.19+ o 22.12+):

```bash
npm install
npm run dev        # http://localhost:5173, reenvía /api a la Gateway
npm run build      # tsc + build de producción en dist/
npm run preview    # sirve dist/
```

Variables (opcionales, en `frontend/.env`; ver `.env.example`):

| Variable | Valor por defecto | Para qué |
|---|---|---|
| `VITE_USAR_MOCK` | `false` | `true` usa los datos simulados en vez de la Gateway |
| `VITE_GATEWAY_URL` | `http://localhost:8080` | A dónde manda `/api` el servidor de desarrollo |

Con el backend levantado (`docker compose up` en la raíz) entra con el administrador de `ADMIN_CORREO` /
`ADMIN_PASSWORD` o regístrate como usuario. La recarga redirige a PayPal sandbox y vuelve a
`/recargas/paypal/retorno`, por eso `FRONTEND_URL` del backend debe apuntar a donde corre el front.

## Datos simulados (`VITE_USAR_MOCK=true`)

En la pantalla de inicio aparecen botones de acceso rápido. Los datos viven en memoria y se reinician al recargar
la página. Contraseña de las cuentas: `Demo2026*`.

| Correo | Para probar |
|---|---|
| `ana@correo.pa` | Titular con tarjetas, métodos de pago, beneficio y grupo familiar |
| `admin@correo.pa` | Administrador |
| `rosa@correo.pa` | Cuenta desactivada |

Para agregar un dependiente usa la cédula `8-1111-2222`.

## Estructura (`src/`)

| Carpeta | Contenido |
|---|---|
| `types/` | Los DTOs tal como los devuelve el backend (montos en centavos) |
| `services/` | `contratos.ts` (interfaces), `http/` (Gateway), `mock/` (datos simulados), sesión y errores |
| `context/`, `hooks/`, `utils/` | Sesión, avisos, consultas, formularios, dinero, fechas, validaciones |
| `components/` | Interfaz reutilizable, tarjetas, movimientos y layout |
| `features/` | Una carpeta por módulo |

## Notas

- El token va en `sessionStorage`: sobrevive a recargar la página y a la vuelta de PayPal. Si el access token
  vence se renueva con el refresh token; si eso falla se vuelve al login.
- El rol sale del token. Las pantallas de administrador solo ocultan opciones: el backend valida el rol.
- El nombre que se le pone a una tarjeta se guarda solo en el navegador.
- Montos: el front trabaja en centavos enteros y convierte a decimales al hablar con la Gateway.
- Recargas de $1.00 a $100.00, sin que la tarjeta pase de $50.00 de saldo; límite familiar de $1.00 a $500.00 al mes.
- Documentos de soporte: PDF, JPG o PNG de hasta 5 MB.
