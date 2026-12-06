import type { Centavos, Fecha, UUID } from './comun';

export type EstadoTarjeta = 'ACTIVA' | 'BLOQUEADA';

/** Tarjeta de tarjetas-service (Figura 2). */
export interface Tarjeta {
  idTarjeta: number;
  numeroTarjeta: string;
  /** null si es anónima. */
  usuarioId: UUID | null;
  saldo: Centavos;
  estado: EstadoTarjeta;
  porcentajeDescuento: number;
  fechaEmision: Fecha;
  /** Solo las de estudiante y jubilado vencen. */
  fechaVencimiento: Fecha | null;
}

export type TipoTarjetaEspecial = 'ESTUDIANTE' | 'JUBILADO';
