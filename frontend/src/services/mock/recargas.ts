import type { Recarga } from '../../types';
import { SALDO_MAXIMO } from '../../utils/dinero';
import { nuevoId } from '../../utils/id';
import type { RecargasService } from '../contratos';
import { fallar, grupoDeTitular, recargadoEsteMes, responder, usuarioActual } from './comun';
import { db, siguiente } from './db';

const buscar = (id: string) => {
  const r = db.recargas.find((x) => x.id === id) ?? fallar('RECURSO_NO_ENCONTRADO', 'Recarga no encontrada');
  if (r.usuarioId !== usuarioActual().idUsuario) fallar('ACCESO_DENEGADO', 'La recarga no pertenece al usuario');
  return r;
};

export const recargas: RecargasService = {
  // sin PayPal, el link de aprobación lleva directo a la página de retorno
  recargar: ({ tarjetaId, monto }) => responder(() => {
    const u = usuarioActual();
    const t = db.tarjetas.find((x) => x.idTarjeta === tarjetaId) ?? fallar('TARJETA_NO_ENCONTRADA', 'Tarjeta no encontrada');
    const dependiente = grupoDeTitular(u.idUsuario)?.miembros.find((m) => m.usuarioId === t.usuarioId);
    if (t.usuarioId !== u.idUsuario && !dependiente) fallar('TARJETA_AJENA', 'La tarjeta no es tuya ni de un dependiente');
    if (t.saldo + monto > SALDO_MAXIMO) fallar('SALDO_MAXIMO_EXCEDIDO', 'La tarjeta no puede tener más de $50.00 de saldo');
    if (dependiente && recargadoEsteMes(dependiente.usuarioId) + monto > dependiente.limiteMensualRecarga) {
      fallar('LIMITE_MENSUAL', 'La recarga supera el límite mensual familiar');
    }
    const recarga: Recarga = {
      id: nuevoId(), tarjetaId, usuarioId: u.idUsuario, metodoPagoId: null, monto, estado: 'PENDIENTE',
      referenciaPasarela: null, motivoRechazo: null, fechaSolicitud: new Date().toISOString(), fechaConfirmacion: null,
    };
    db.recargas.unshift(recarga);
    return { ...recarga, urlAprobacion: `/recargas/paypal/retorno?recarga=${recarga.id}&token=SIMULADO` };
  }, 500),

  confirmar: (id) => responder(() => {
    const r = buscar(id);
    if (r.estado !== 'PENDIENTE') return r;
    const t = db.tarjetas.find((x) => x.idTarjeta === r.tarjetaId)!;
    t.saldo += r.monto;
    const n = ++siguiente.transaccion;
    db.transacciones.unshift({
      idTransaccion: n, idOperacion: nuevoId(), idTarjeta: t.idTarjeta, tipo: 'RECARGA', naturaleza: 'CREDITO',
      monto: r.monto, saldoResultante: t.saldo, idReferencia: r.id, fechaHora: new Date().toISOString(), pasaje: null,
    });
    let metodo = db.metodosPago.find((m) => m.usuarioId === r.usuarioId);
    if (!metodo) {
      metodo = { id: ++siguiente.metodo, usuarioId: r.usuarioId, tipo: 'PAYPAL', alias: usuarioActual().correo, ultimos4: null, activo: true, fechaCreacion: new Date().toISOString() };
      db.metodosPago.push(metodo);
    }
    metodo.activo = true;
    Object.assign(r, { estado: 'APROBADA', metodoPagoId: metodo.id, referenciaPasarela: `SIM${n}`, fechaConfirmacion: new Date().toISOString() });
    return r;
  }, 700),

  cancelar: (id) => responder(() => {
    const r = buscar(id);
    if (r.estado === 'APROBADA') fallar('OPERACION_INVALIDA', 'La recarga ya se cobró y no se puede cancelar');
    Object.assign(r, { estado: 'RECHAZADA', motivoRechazo: 'Cancelada por el usuario en PayPal', fechaConfirmacion: new Date().toISOString() });
    return r;
  }),

  obtener: (id) => responder(() => buscar(id)),

  listar: () => responder(() => db.recargas.filter((r) => r.usuarioId === usuarioActual().idUsuario)),

  delUsuario: (usuarioId) => responder(() => {
    const suyas = new Set(db.tarjetas.filter((t) => t.usuarioId === usuarioId).map((t) => t.idTarjeta));
    return db.recargas.filter((r) => r.usuarioId === usuarioId || suyas.has(r.tarjetaId));
  }),

  metodosPago: () => responder(() => db.metodosPago.filter((m) => m.usuarioId === usuarioActual().idUsuario && m.activo)),

  eliminarMetodo: (id) => responder(() => {
    const m = db.metodosPago.find((x) => x.id === id && x.usuarioId === usuarioActual().idUsuario)
      ?? fallar('RECURSO_NO_ENCONTRADO', 'Método de pago no encontrado');
    m.activo = false;
  }),
};
