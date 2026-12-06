import type { Centavos, Fecha, FechaHora, UUID } from './comun';
import type { Recarga } from './recargas';
import type { Tarjeta } from './tarjetas';
import type { Transaccion } from './transacciones';

export type Parentesco = 'HIJO' | 'CONYUGE' | 'PADRE_MADRE' | 'HERMANO' | 'OTRO';

export interface MiembroFamiliar {
  id: number;
  usuarioId: UUID;
  esTitular: boolean;
  parentesco: Parentesco | null;
  /** El titular no tiene límite. */
  limiteMensualRecarga: Centavos | null;
  fechaAlta: Fecha;
  /** null si usuarios-service no respondió. */
  nombre: string | null;
  cedula: string | null;
  /** Solo dependientes; null si recargas-service no respondió. */
  recargadoEsteMes: Centavos | null;
}

export interface GrupoFamiliar {
  id: number;
  nombre: string;
  fechaCreacion: FechaHora;
  titularId: UUID;
  miembros: MiembroFamiliar[];
}

export interface AgregarMiembroRequest {
  cedula: string;
  parentesco: Parentesco;
  limiteMensualRecarga: Centavos;
}

/** Lo que el titular ve de un dependiente (RF-14): tarjetas, movimientos y recargas. */
export interface ActividadMiembro {
  tarjetas: Tarjeta[];
  movimientos: Transaccion[];
  recargas: Recarga[];
}
