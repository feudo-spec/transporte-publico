/**
 * Importe en centavos (entero). El backend manda y recibe decimales en dólares:
 * la conversión se hace en la capa de servicios con `deDecimal` / `aDecimal`.
 */
export type Centavos = number;

/** Fecha y hora ISO-8601. */
export type FechaHora = string;

/** Fecha local `YYYY-MM-DD`. */
export type Fecha = string;

export type UUID = string;

/** Formato de error de todos los servicios. */
export interface ErrorApi {
  codigo: string;
  mensaje: string;
}

/** Listas paginadas del backend. */
export interface Pagina<T> {
  contenido: T[];
  pagina: number;
  tamano: number;
  totalElementos: number;
  totalPaginas: number;
}
