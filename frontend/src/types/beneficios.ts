import type { Fecha, FechaHora, UUID } from './comun';

export interface TipoBeneficio {
  idTipoBeneficio: number;
  nombre: string;
  porcentajeDescuento: number;
  requisitos: string;
  vigenciaMeses: number;
  activo: boolean;
}

export type EstadoSolicitud = 'PENDIENTE' | 'APROBADA' | 'RECHAZADA';

export type EstadoAsignacion = 'VIGENTE' | 'VENCIDO' | 'REVOCADO';

export interface Solicitud {
  idSolicitud: number;
  idUsuario: UUID;
  idTarjeta: number;
  tipoBeneficio: Pick<TipoBeneficio, 'idTipoBeneficio' | 'nombre' | 'porcentajeDescuento'>;
  estado: EstadoSolicitud;
  documentoUrl: string;
  motivoRechazo: string | null;
  fechaSolicitud: FechaHora;
  fechaResolucion: FechaHora | null;
  asignacion?: { idAsignacion: number; fechaInicio: Fecha; fechaFin: Fecha; estado: EstadoAsignacion } | null;
}

export type ResolucionRequest = { estado: 'APROBADA' } | { estado: 'RECHAZADA'; motivoRechazo: string };
