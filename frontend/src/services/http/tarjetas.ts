import type { Tarjeta } from '../../types';
import { deDecimal } from '../../utils/dinero';
import type { TarjetasService } from '../contratos';
import { get, post } from './cliente';

type TarjetaApi = Omit<Tarjeta, 'saldo'> & { saldo: number };

export const deTarjeta = ({ idTarjeta, numeroTarjeta, usuarioId, saldo, estado, porcentajeDescuento, fechaEmision, fechaVencimiento }: TarjetaApi): Tarjeta => ({
  idTarjeta, numeroTarjeta, usuarioId, estado, porcentajeDescuento: Number(porcentajeDescuento), fechaEmision,
  fechaVencimiento, saldo: deDecimal(saldo),
});

export const tarjetas: TarjetasService = {
  listar: async () => (await get<TarjetaApi[]>('/api/tarjetas')).map(deTarjeta),
  familia: async () => (await get<TarjetaApi[]>('/api/tarjetas/familia')).map(deTarjeta),
  obtener: async (id) => deTarjeta(await get<TarjetaApi>(`/api/tarjetas/${id}`)),
  vincular: async (numeroTarjeta) => deTarjeta(await post<TarjetaApi>('/api/tarjetas', { numeroTarjeta })),
  desvincular: async (id) => deTarjeta(await post<TarjetaApi>(`/api/tarjetas/${id}/desvincular`)),
  saldo: async (id) => deDecimal((await get<{ saldo: number }>(`/api/tarjetas/${id}/saldo`)).saldo),
  emitirLote: async (cantidad) => (await post<TarjetaApi[]>('/api/tarjetas/lotes', { cantidad })).map(deTarjeta),
  emitirEspecial: async (idUsuario, tipo) => deTarjeta(await post<TarjetaApi>('/api/tarjetas/especiales', { idUsuario, tipo })),
};
