import type { MetodoPago, Recarga, Tarjeta } from '../../types';
import { formatoDinero, LIMITE_RECARGA } from '../../utils/dinero';
import { nuevoId } from '../../utils/id';
import type { RecargasService } from '../contratos';
import {
  buscarUsuario, fallar, limiteDe, nombreCompleto, recargadoEsteMes, responder, usuarioActual,
} from './comun';
import { db } from './db';

const NOMBRES = { VISA: 'Visa', MASTERCARD: 'Mastercard', YAPPY: 'Yappy', ACH: 'ACH' } as const;

/** Tarjetas propias y de los dependientes del usuario. */
function destinosDe(titularId: string) {
  const dependientes = db.grupos.find((g) => g.titularId === titularId)?.miembros.map((m) => m.usuarioId) ?? [];
  return [titularId, ...dependientes].flatMap((usuarioId) => {
    const limite = limiteDe(usuarioId);
    return db.tarjetas
      .filter((t) => t.usuarioId === usuarioId)
      .map((tarjeta: Tarjeta) => ({
        tarjeta,
        tarjetaId: tarjeta.id,
        dependiente: usuarioId === titularId ? undefined : nombreCompleto(buscarUsuario(usuarioId)),
        disponibleMensual: limite === undefined ? undefined : Math.max(0, limite - recargadoEsteMes(usuarioId)),
      }));
  });
}

const metodosDe = (usuarioId: string) => db.metodosPago.filter((m) => m.usuarioId === usuarioId && m.activo);

export const recargas: RecargasService = {
  destinos: () => responder(() => destinosDe(usuarioActual().idUsuario)),

  recargar: ({ tarjetaId, metodoPagoId, monto }) =>
    responder(() => {
      const { idUsuario } = usuarioActual();
      const destino = destinosDe(idUsuario).find((d) => d.tarjetaId === tarjetaId)
        ?? fallar('NO_ENCONTRADO', 'Tarjeta no encontrada');
      const metodo = metodosDe(idUsuario).find((m) => m.id === metodoPagoId)
        ?? fallar('METODO_INVALIDO', 'El método de pago ya no está disponible');
      if (destino.tarjeta.estado !== 'ACTIVA') fallar('TARJETA_INACTIVA', 'La tarjeta no está activa');
      if (!Number.isInteger(monto) || monto < LIMITE_RECARGA.minimo || monto > LIMITE_RECARGA.maximo) {
        fallar('VALIDACION', 'El monto está fuera de los límites permitidos');
      }
      if (destino.disponibleMensual !== undefined && monto > destino.disponibleMensual) {
        fallar('LIMITE_MENSUAL', `Supera el límite familiar: quedan ${formatoDinero(destino.disponibleMensual)} este mes`);
      }

      const saldoAnterior = destino.tarjeta.saldo;
      const saldoNuevo = saldoAnterior + monto;
      destino.tarjeta.saldo = saldoNuevo;
      const recarga: Recarga = {
        id: nuevoId(), tarjetaId, metodoPagoId, monto, usuarioId: idUsuario, estado: 'APROBADA',
        referenciaPago: `REC-${Date.now()}`, fechaRecarga: new Date().toISOString(),
      };
      db.transacciones.push({
        id: nuevoId(), tipo: 'RECARGA', tarjetaId, monto, saldoResultante: saldoNuevo,
        fecha: recarga.fechaRecarga, referenciaPago: recarga.referenciaPago,
        metodoPago: `${NOMBRES[metodo.tipo]} •••• ${metodo.referencia.slice(-4)}`,
      });
      return { recarga, saldoAnterior, saldoNuevo };
    }, 1200),

  metodosPago: () => responder(() => metodosDe(usuarioActual().idUsuario)),

  agregarMetodo: ({ tipo, alias, ultimos4 }) =>
    responder(() => {
      const { idUsuario } = usuarioActual();
      if (metodosDe(idUsuario).some((m) => m.tipo === tipo && m.referencia.endsWith(ultimos4))) {
        fallar('METODO_DUPLICADO', 'Ya tienes ese método de pago');
      }
      const metodo: MetodoPago = {
        id: nuevoId(), usuarioId: idUsuario, tipo, alias, activo: true,
        referencia: `tok_${nuevoId().slice(0, 8)}_${ultimos4}`, fechaCreacion: new Date().toISOString(),
      };
      db.metodosPago.push(metodo);
      return metodo;
    }, 900),

  eliminarMetodo: (id) =>
    responder(() => {
      const metodo = metodosDe(usuarioActual().idUsuario).find((m) => m.id === id)
        ?? fallar('NO_ENCONTRADO', 'Método de pago no encontrado');
      // Baja lógica: las recargas anteriores conservan la referencia.
      metodo.activo = false;
    }),
};
