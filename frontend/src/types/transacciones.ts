import type { Centavos, Fecha, FechaHora, UUID } from './comun';

export type MedioTransporte = 'METRO' | 'METROBUS';
export type TipoTransaccion = 'RECARGA' | 'PAGO_PASAJE';

interface TransaccionBase {
  id: UUID;
  tarjetaId: UUID;
  fecha: FechaHora;
  /** Importe acreditado o cobrado, siempre positivo. */
  monto: Centavos;
  saldoResultante: Centavos;
}

export interface TransaccionRecarga extends TransaccionBase {
  tipo: 'RECARGA';
  referenciaPago: string;
  /** Etiqueta enmascarada, p. ej. "Visa •••• 4821". */
  metodoPago: string;
}

export interface TransaccionPasaje extends TransaccionBase {
  tipo: 'PAGO_PASAJE';
  medio: MedioTransporte;
  /** Estación (Metro) o ruta (Metrobus). */
  lugar: string;
  tarifaBase: Centavos;
  descuentoAplicado: Centavos;
}

export type Transaccion = TransaccionRecarga | TransaccionPasaje;

/** GET /api/transacciones */
export interface FiltroTransacciones {
  tarjetaId: UUID;
  tipo?: TipoTransaccion;
  desde?: Fecha;
  hasta?: Fecha;
}
