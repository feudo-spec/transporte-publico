import type { MetodoPago, Recarga } from '../../types';
import { aDecimal, deDecimal } from '../../utils/dinero';
import type { RecargasService } from '../contratos';
import { borrar, get, post } from './cliente';

type RecargaApi = Omit<Recarga, 'monto'> & { monto: number };

const deRecarga = (r: RecargaApi): Recarga => ({ ...r, monto: deDecimal(r.monto) });

export const recargas: RecargasService = {
  recargar: async ({ tarjetaId, monto }) => deRecarga(await post<RecargaApi>('/api/recargas', { tarjetaId, monto: aDecimal(monto) })),
  confirmar: async (id) => deRecarga(await post<RecargaApi>(`/api/recargas/${id}/confirmar`)),
  cancelar: async (id) => deRecarga(await post<RecargaApi>(`/api/recargas/${id}/cancelar`)),
  obtener: async (id) => deRecarga(await get<RecargaApi>(`/api/recargas/${id}`)),
  listar: async () => (await get<RecargaApi[]>('/api/recargas')).map(deRecarga),
  delUsuario: async (usuarioId) => (await get<RecargaApi[]>(`/api/recargas/usuario/${usuarioId}`)).map(deRecarga),
  metodosPago: () => get<MetodoPago[]>('/api/recargas/metodos-pago'),
  eliminarMetodo: (id) => borrar(`/api/recargas/metodos-pago/${id}`),
};
