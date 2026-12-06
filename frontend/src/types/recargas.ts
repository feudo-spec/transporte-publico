import type { Centavos, FechaHora, UUID } from './comun';
import type { Tarjeta } from './tarjetas';

/** La cuenta PayPal con la que el usuario pagó una recarga. */
export interface MetodoPago {
  id: number;
  usuarioId: UUID;
  tipo: string;
  /** Correo de la cuenta PayPal. */
  alias: string | null;
  ultimos4: string | null;
  activo: boolean;
  fechaCreacion: FechaHora;
}

export type EstadoRecarga = 'PENDIENTE' | 'APROBADA' | 'RECHAZADA';

export interface Recarga {
  id: UUID;
  tarjetaId: number;
  usuarioId: UUID;
  metodoPagoId: number | null;
  monto: Centavos;
  estado: EstadoRecarga;
  referenciaPasarela: string | null;
  /** Link de PayPal para aprobar el pago; solo viene al crear la recarga. */
  urlAprobacion?: string | null;
  motivoRechazo: string | null;
  fechaSolicitud: FechaHora;
  fechaConfirmacion: FechaHora | null;
}

export interface RecargaRequest {
  tarjetaId: number;
  monto: Centavos;
}

/** Tarjeta que el usuario puede recargar: propia o de un dependiente. */
export interface DestinoRecarga {
  tarjeta: Tarjeta;
  /** Nombre del dependiente; ausente si la tarjeta es propia. */
  dependiente?: string;
  /** Lo que le queda del límite familiar este mes; ausente si no tiene límite. */
  disponibleMensual?: Centavos;
}
