import type { Centavos, UUID } from './comun';

export type EstadoTarjeta = 'ACTIVA' | 'BLOQUEADA';

/** TarjetaResponse de tarjetas-service. */
export interface Tarjeta {
  id: UUID;
  numeroTarjeta: string;
  usuarioId: UUID;
  saldo: Centavos;
  estado: EstadoTarjeta;
  porcentajeDescuento: number;
  /** Solo frontend: tarjetas-service aún no guarda alias. */
  alias?: string;
}

/** POST /api/tarjetas */
export interface AsociarTarjetaRequest {
  numeroTarjeta: string;
  alias?: string;
}
