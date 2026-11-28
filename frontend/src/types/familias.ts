import type { Centavos, UUID } from './comun';
import type { Tarjeta } from './tarjetas';
import type { Transaccion } from './transacciones';

export type Parentesco = 'HIJO' | 'CONYUGE' | 'PADRE' | 'OTRO';

export interface MiembroFamiliar {
  usuarioId: UUID;
  cedula: string;
  nombre: string;
  parentesco: Parentesco;
  limiteMensualRecarga: Centavos;
  recargadoEsteMes: Centavos;
}

export interface GrupoFamiliar {
  id: UUID;
  nombre: string;
  titularId: UUID;
  miembros: MiembroFamiliar[];
}

/** POST /api/familias/{id}/miembros */
export interface AgregarMiembroRequest {
  cedula: string;
  parentesco: Parentesco;
  limiteMensualRecarga: Centavos;
}

/** GET /api/familias/{id}/miembros/{usuarioId}/actividad */
export interface ActividadMiembro {
  tarjetas: Tarjeta[];
  movimientos: Transaccion[];
}
