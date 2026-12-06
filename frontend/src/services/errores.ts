import type { ErrorApi } from '../types';

export class ApiError extends Error implements ErrorApi {
  constructor(public codigo: string, public mensaje: string, public status = 0) {
    super(mensaje);
  }
}

export const mensajeError = (e: unknown) =>
  e instanceof ApiError ? e.mensaje : 'Ocurrió un error inesperado. Inténtalo de nuevo.';

export const esError = (e: unknown, codigo: string) => e instanceof ApiError && e.codigo === codigo;
