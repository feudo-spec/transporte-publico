import type { ErrorApi } from '../types';

export class ApiError extends Error implements ErrorApi {
  constructor(public codigo: string, public mensaje: string) {
    super(mensaje);
  }
}

export const mensajeError = (e: unknown) =>
  e instanceof ApiError ? e.mensaje : 'Ocurrió un error inesperado. Inténtalo de nuevo.';
