import type { FechaHora, UUID } from './comun';

export interface Beneficio {
  id: UUID;
  nombre: string;
  descripcion: string;
  porcentajeDescuento: number;
  requisitos: string[];
  vigenciaMeses: number;
}

export type EstadoSolicitud = 'PENDIENTE' | 'APROBADO' | 'RECHAZADO';

export interface DocumentoSoporte {
  nombre: string;
  tamanoBytes: number;
  /** Disponible solo para archivos adjuntados durante la sesión. */
  url?: string;
}

export interface SolicitudBeneficio {
  id: UUID;
  beneficioId: UUID;
  usuarioId: UUID;
  estado: EstadoSolicitud;
  documento: DocumentoSoporte;
  fechaSolicitud: FechaHora;
  fechaResolucion?: FechaHora;
  vigenteHasta?: FechaHora;
  motivoRechazo?: string;
}

export interface SolicitudDetallada extends SolicitudBeneficio {
  beneficio: Beneficio;
  solicitante: { nombre: string; cedula: string };
}

/** PUT /api/beneficios/solicitudes/{id}/resolucion */
export type ResolucionRequest = { estado: 'APROBADO' } | { estado: 'RECHAZADO'; motivoRechazo: string };
