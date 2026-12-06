import type { GrupoFamiliar, MiembroFamiliar } from '../../types';
import { aDecimal, deDecimal } from '../../utils/dinero';
import type { FamiliasService } from '../contratos';
import { esError } from '../errores';
import { borrar, get, patch, post } from './cliente';

type MiembroApi = Omit<MiembroFamiliar, 'limiteMensualRecarga' | 'recargadoEsteMes'> & {
  limiteMensualRecarga: number | null;
  recargadoEsteMes?: number | null;
};
type GrupoApi = Omit<GrupoFamiliar, 'miembros'> & { miembros: MiembroApi[] };

const deGrupo = (g: GrupoApi): GrupoFamiliar => ({
  id: g.id, nombre: g.nombre, fechaCreacion: g.fechaCreacion, titularId: g.titularId,
  miembros: g.miembros.map((m) => ({
    id: m.id, usuarioId: m.usuarioId, esTitular: m.esTitular, parentesco: m.parentesco, fechaAlta: m.fechaAlta,
    nombre: m.nombre ?? null, cedula: m.cedula ?? null,
    limiteMensualRecarga: m.limiteMensualRecarga == null ? null : deDecimal(m.limiteMensualRecarga),
    recargadoEsteMes: m.recargadoEsteMes == null ? null : deDecimal(m.recargadoEsteMes),
  })),
});

export const familias: FamiliasService = {
  async miGrupo() {
    try {
      return deGrupo(await get<GrupoApi>('/api/familias/mia'));
    } catch (e) {
      if (esError(e, 'NO_ES_TITULAR')) return null;
      throw e;
    }
  },
  crear: async (nombre) => deGrupo(await post<GrupoApi>('/api/familias', { nombre })),
  disolver: (id) => borrar(`/api/familias/${id}`),
  agregarMiembro: async (id, { cedula, parentesco, limiteMensualRecarga }) => {
    await post(`/api/familias/${id}/miembros`, { cedula, parentesco, limiteMensualRecarga: aDecimal(limiteMensualRecarga) });
  },
  cambiarLimite: async (id, usuarioId, limite) => {
    await patch(`/api/familias/${id}/miembros/${usuarioId}`, { limiteMensualRecarga: aDecimal(limite) });
  },
  eliminarMiembro: (id, usuarioId) => borrar(`/api/familias/${id}/miembros/${usuarioId}`),
};
