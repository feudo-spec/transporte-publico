import type { PagoPasaje, Transaccion } from '../../types';
import type { TransaccionesService } from '../contratos';
import { paginar, responder } from './comun';
import { db } from './db';
import { tarjetas } from './tarjetas';

const dia = (t: Transaccion) => t.fechaHora.slice(0, 10);

const filtrar = (tarjeta: number, desde?: string, hasta?: string) =>
  db.transacciones
    .filter((t) => t.idTarjeta === tarjeta && (!desde || dia(t) >= desde) && (!hasta || dia(t) <= hasta))
    .sort((a, b) => b.fechaHora.localeCompare(a.fechaHora));

export const transacciones: TransaccionesService = {
  async listar({ tarjeta, tipo, desde, hasta, pagina, tamano }) {
    await tarjetas.obtener(tarjeta);
    return responder(() => paginar(filtrar(tarjeta, desde, hasta).filter((t) => !tipo || t.tipo === tipo), pagina, tamano));
  },

  async pagos({ tarjeta, sistema, desde, hasta, pagina }) {
    await tarjetas.obtener(tarjeta);
    return responder(() => paginar(
      filtrar(tarjeta, desde, hasta)
        .filter((t) => t.pasaje && (!sistema || t.pasaje.sistema === sistema))
        .map((t): PagoPasaje => ({ ...t.pasaje!, idTransaccion: t.idTransaccion, idTarjeta: t.idTarjeta, saldoResultante: t.saldoResultante, fechaHora: t.fechaHora })),
      pagina,
    ));
  },
};
