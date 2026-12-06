import type { DetallePasaje, PagoPasaje, Pagina, Transaccion } from '../../types';
import { deDecimal } from '../../utils/dinero';
import type { TransaccionesService } from '../contratos';
import { get } from './cliente';

type Decimales<T, K extends keyof T> = Omit<T, K> & Record<K, number>;
type PasajeApi = Decimales<DetallePasaje, 'tarifaBase' | 'descuentoAplicado' | 'montoCobrado'>;
type TransaccionApi = Omit<Decimales<Transaccion, 'monto' | 'saldoResultante'>, 'pasaje'> & { pasaje: PasajeApi | null };
type PagoApi = Decimales<PagoPasaje, 'tarifaBase' | 'descuentoAplicado' | 'montoCobrado' | 'saldoResultante'>;

const dePasaje = <T extends PasajeApi>(p: T) => ({
  ...p, tarifaBase: deDecimal(p.tarifaBase), descuentoAplicado: deDecimal(p.descuentoAplicado), montoCobrado: deDecimal(p.montoCobrado),
});

const dePagina = <A, B>(pagina: Pagina<A>, convertir: (a: A) => B): Pagina<B> => ({ ...pagina, contenido: pagina.contenido.map(convertir) });

export const transacciones: TransaccionesService = {
  listar: async ({ tarjeta, tipo, desde, hasta, pagina = 0, tamano = 20 }) =>
    dePagina(await get<Pagina<TransaccionApi>>('/api/transacciones', { tarjeta, tipo, desde, hasta, pagina, tamano }), (t) => ({
      ...t, monto: deDecimal(t.monto), saldoResultante: deDecimal(t.saldoResultante), pasaje: t.pasaje && dePasaje(t.pasaje),
    })),

  pagos: async ({ tarjeta, sistema, desde, hasta, pagina = 0 }) =>
    dePagina(await get<Pagina<PagoApi>>('/api/transacciones/pagos', { tarjeta, sistema, desde, hasta, pagina, tamano: 20 }), (p) => ({
      ...dePasaje(p), saldoResultante: deDecimal(p.saldoResultante),
    })),
};
