import type { Centavos, Fecha, FechaHora, UUID } from './comun';

export type TipoTransaccion = 'RECARGA' | 'PASAJE';

export type Sistema = 'METRO' | 'METROBUS';

export interface DetallePasaje {
  idPago: number;
  sistema: Sistema | null;
  estacionRuta: string | null;
  tarifaBase: Centavos;
  descuentoAplicado: Centavos;
  montoCobrado: Centavos;
}

/** Movimiento del historial (transacciones-service). */
export interface Transaccion {
  idTransaccion: number;
  idOperacion: UUID;
  idTarjeta: number;
  tipo: TipoTransaccion;
  naturaleza: 'CREDITO' | 'DEBITO';
  monto: Centavos;
  saldoResultante: Centavos;
  /** En una recarga, el id de la recarga. */
  idReferencia: string;
  fechaHora: FechaHora;
  pasaje: DetallePasaje | null;
}

/** GET /api/transacciones/pagos */
export interface PagoPasaje extends DetallePasaje {
  idTransaccion: number;
  idTarjeta: number;
  saldoResultante: Centavos;
  fechaHora: FechaHora;
}

export interface FiltroTransacciones {
  tarjeta: number;
  tipo?: TipoTransaccion;
  desde?: Fecha;
  hasta?: Fecha;
  pagina?: number;
  tamano?: number;
}

export interface FiltroPagos {
  tarjeta: number;
  sistema?: Sistema;
  desde?: Fecha;
  hasta?: Fecha;
  pagina?: number;
}
