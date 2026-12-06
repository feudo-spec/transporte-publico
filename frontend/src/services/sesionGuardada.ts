import type { Rol, UUID } from '../types';

/** Tokens de la sesión. Van en sessionStorage: sobreviven a F5 y a la vuelta de PayPal, no a cerrar la pestaña. */
export interface Tokens {
  accessToken: string;
  refreshToken: string;
}

const CLAVE = 'sesion';

export function leerTokens(): Tokens | null {
  try {
    const texto = sessionStorage.getItem(CLAVE);
    return texto ? (JSON.parse(texto) as Tokens) : null;
  } catch {
    return null;
  }
}

export function guardarTokens(tokens: Tokens | null) {
  try {
    if (tokens) sessionStorage.setItem(CLAVE, JSON.stringify(tokens));
    else sessionStorage.removeItem(CLAVE);
  } catch {
    // sin almacenamiento la sesión dura lo que la página
  }
}

// una pestaña duplicada copia el sessionStorage y comparte el refresh token; cuando una lo renueva,
// el viejo queda revocado, asi que se le pasan los nuevos a las que todavia tienen el viejo
const canal = typeof BroadcastChannel === 'undefined' ? null : new BroadcastChannel('sesion');

export function avisarOtrasPestanas(refreshAnterior: string, nuevos: Tokens) {
  canal?.postMessage({ refreshAnterior, nuevos });
}

canal?.addEventListener('message', (e: MessageEvent<{ refreshAnterior: string; nuevos: Tokens }>) => {
  if (leerTokens()?.refreshToken === e.data.refreshAnterior) guardarTokens(e.data.nuevos);
});

export interface DatosToken {
  idUsuario: UUID;
  correo: string;
  rol: Rol;
}

/** Lee el payload del JWT; la firma la revisan la Gateway y los servicios. */
export function datosDelToken(accessToken: string): DatosToken {
  const base64 = accessToken.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
  const json = decodeURIComponent(
    atob(base64).split('').map((c) => `%${c.charCodeAt(0).toString(16).padStart(2, '0')}`).join(''),
  );
  const payload = JSON.parse(json) as { sub: UUID; correo?: string; roles?: string[] };
  return {
    idUsuario: payload.sub,
    correo: payload.correo ?? '',
    rol: payload.roles?.includes('ADMINISTRADOR') ? 'ADMINISTRADOR' : 'USUARIO',
  };
}

/** Avisa a la interfaz que la sesión venció y no se pudo renovar. */
export const SESION_EXPIRADA = 'sesion-expirada';
