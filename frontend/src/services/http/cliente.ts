import { ApiError } from '../errores';
import { avisarOtrasPestanas, guardarTokens, leerTokens, SESION_EXPIRADA, type Tokens } from '../sesionGuardada';

type Consulta = Record<string, string | number | undefined>;

interface Opciones {
  cuerpo?: unknown;
  formulario?: FormData;
  consulta?: Consulta;
  /** Para login, registro y refresh: no manda el token ni intenta renovarlo. */
  publico?: boolean;
  /** Si la sesión ya no sirve no avisa a la app (para el logout). */
  sinAviso?: boolean;
  respuesta?: 'json' | 'blob';
}

// el front habla siempre con la Gateway por /api (Vite o Nginx la reenvían)
function url(ruta: string, consulta?: Consulta) {
  const parametros = new URLSearchParams();
  for (const [clave, valor] of Object.entries(consulta ?? {})) {
    if (valor !== undefined && valor !== '') parametros.set(clave, String(valor));
  }
  const texto = parametros.toString();
  return texto ? `${ruta}?${texto}` : ruta;
}

async function enviar(metodo: string, ruta: string, opciones: Opciones, token?: string) {
  const cabeceras: Record<string, string> = {};
  if (token) cabeceras.Authorization = `Bearer ${token}`;
  let cuerpo: BodyInit | undefined;
  if (opciones.formulario) {
    cuerpo = opciones.formulario;
  } else if (opciones.cuerpo !== undefined) {
    cabeceras['Content-Type'] = 'application/json';
    cuerpo = JSON.stringify(opciones.cuerpo);
  }
  try {
    return await fetch(url(ruta, opciones.consulta), { method: metodo, headers: cabeceras, body: cuerpo });
  } catch {
    throw new ApiError('SIN_CONEXION', 'No se pudo conectar con el servidor. Revisa tu conexión.');
  }
}

async function aError(respuesta: Response): Promise<ApiError> {
  try {
    const cuerpo = (await respuesta.json()) as { codigo?: string; mensaje?: string };
    if (cuerpo.mensaje) return new ApiError(cuerpo.codigo ?? 'ERROR', cuerpo.mensaje, respuesta.status);
  } catch {
    // sin cuerpo JSON
  }
  if (respuesta.status === 429) return new ApiError('LIMITE_EXCEDIDO', 'Demasiadas solicitudes, espera un momento.', 429);
  // sin cuerpo JSON: el proxy (Vite o Nginx) no llegó a la Gateway
  if (respuesta.status === 502 || respuesta.status === 503 || respuesta.status === 504) {
    return new ApiError('SIN_CONEXION', 'No se pudo conectar con el servidor. Intenta de nuevo en unos segundos.', respuesta.status);
  }
  return new ApiError('ERROR', `El servidor respondió con un error (${respuesta.status}).`, respuesta.status);
}

// si varias peticiones reciben 401 a la vez, se renueva el token una sola vez.
// null: el refresh token ya no sirve; con otros errores (429, servidor caido) se lanza el error y la sesion sigue
let renovando: Promise<Tokens | null> | null = null;

function renovar(tokens: Tokens): Promise<Tokens | null> {
  renovando ??= (async () => {
    const respuesta = await enviar('POST', '/api/auth/refresh', { cuerpo: { refreshToken: tokens.refreshToken } });
    if (respuesta.status === 400 || respuesta.status === 401) return null;
    if (!respuesta.ok) throw await aError(respuesta);
    const nuevos = (await respuesta.json()) as Tokens;
    const guardados = { accessToken: nuevos.accessToken, refreshToken: nuevos.refreshToken };
    guardarTokens(guardados);
    avisarOtrasPestanas(tokens.refreshToken, guardados);
    return guardados;
  })().finally(() => { renovando = null; });
  return renovando;
}

export async function pedir<T>(metodo: string, ruta: string, opciones: Opciones = {}): Promise<T> {
  const tokens = opciones.publico ? null : leerTokens();
  let respuesta = await enviar(metodo, ruta, opciones, tokens?.accessToken);

  if (respuesta.status === 401 && tokens) {
    // si otra peticion ya renovo el token mientras esta esperaba, se reintenta con el nuevo
    const actuales = leerTokens();
    const nuevos = actuales && actuales.accessToken !== tokens.accessToken ? actuales : await renovar(actuales ?? tokens);
    if (!nuevos) {
      guardarTokens(null);
      if (!opciones.sinAviso) window.dispatchEvent(new Event(SESION_EXPIRADA));
      throw new ApiError('NO_AUTENTICADO', 'Tu sesión terminó. Inicia sesión de nuevo.', 401);
    }
    respuesta = await enviar(metodo, ruta, opciones, nuevos.accessToken);
  }

  if (!respuesta.ok) throw await aError(respuesta);
  if (respuesta.status === 204) return undefined as T;
  if (opciones.respuesta === 'blob') return (await respuesta.blob()) as T;
  const texto = await respuesta.text();
  return (texto ? JSON.parse(texto) : undefined) as T;
}

export const get = <T>(ruta: string, consulta?: Consulta) => pedir<T>('GET', ruta, { consulta });
export const post = <T>(ruta: string, cuerpo?: unknown, opciones: Omit<Opciones, 'cuerpo'> = {}) =>
  pedir<T>('POST', ruta, { ...opciones, cuerpo });
export const put = <T>(ruta: string, cuerpo: unknown) => pedir<T>('PUT', ruta, { cuerpo });
export const patch = <T>(ruta: string, cuerpo: unknown) => pedir<T>('PATCH', ruta, { cuerpo });
export const borrar = (ruta: string) => pedir<void>('DELETE', ruta);
