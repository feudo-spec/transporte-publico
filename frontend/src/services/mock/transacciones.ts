import { aFechaLocal } from '../../utils/fechas';
import type { TransaccionesService } from '../contratos';
import { fallar, responder, usuarioActual } from './comun';
import { db } from './db';

export const transacciones: TransaccionesService = {
  listar: ({ tarjetaId, tipo, desde, hasta }) =>
    responder(() => {
      const { idUsuario } = usuarioActual();
      if (!db.tarjetas.some((t) => t.id === tarjetaId && t.usuarioId === idUsuario)) {
        fallar('NO_ENCONTRADO', 'Tarjeta no encontrada');
      }
      return db.transacciones
        .filter((m) => {
          const dia = aFechaLocal(new Date(m.fecha));
          return m.tarjetaId === tarjetaId && (!tipo || m.tipo === tipo)
            && (!desde || dia >= desde) && (!hasta || dia <= hasta);
        })
        .sort((a, b) => b.fecha.localeCompare(a.fecha));
    }),
};
