/**
 * Importe en centavos (entero). Los servicios REST envían decimales (BigDecimal):
 * la conversión debe hacerse en la capa de servicios con `deDecimal` / `aDecimal`.
 */
export type Centavos = number;

/** Fecha y hora ISO-8601. */
export type FechaHora = string;

/** Fecha local `YYYY-MM-DD`. */
export type Fecha = string;

/** Identificador UUID, común a todos los servicios. */
export type UUID = string;

/** Formato de error del contrato de API. */
export interface ErrorApi {
  codigo: string;
  mensaje: string;
}
