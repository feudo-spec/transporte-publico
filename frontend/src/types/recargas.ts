import type { Centavos, FechaHora, UUID } from './comun';

export type TipoMetodoPago = 'VISA' | 'MASTERCARD' | 'YAPPY' | 'ACH';

export interface MetodoPago {
  id: UUID;
  usuarioId: UUID;
  tipo: TipoMetodoPago;
  alias: string;
  /** Token del proveedor. Solo sus últimos 4 caracteres se muestran. */
  referencia: string;
  activo: boolean;
  fechaCreacion: FechaHora;
}

/**
 * POST /api/metodos-pago. El prototipo recibe únicamente los últimos 4 dígitos; en producción
 * el proveedor de pagos capturaría los datos y devolvería el token.
 */
export interface CrearMetodoPagoRequest {
  tipo: TipoMetodoPago;
  alias: string;
  ultimos4: string;
}

/** POST /api/recargas (el usuario se toma de la sesión). */
export interface RecargaRequest {
  tarjetaId: UUID;
  metodoPagoId: UUID;
  monto: Centavos;
}

export interface Recarga extends RecargaRequest {
  id: UUID;
  usuarioId: UUID;
  estado: 'APROBADA' | 'RECHAZADA';
  referenciaPago: string;
  fechaRecarga: FechaHora;
}

/** Tarjeta que el usuario puede recargar: propia o de un dependiente. */
export interface DestinoRecarga {
  tarjetaId: UUID;
  /** Nombre del dependiente; ausente si la tarjeta es propia. */
  dependiente?: string;
  /** Disponible del límite mensual familiar; ausente si no tiene límite. */
  disponibleMensual?: Centavos;
}
