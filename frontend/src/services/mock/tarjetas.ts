import type { Tarjeta } from '../../types';
import type { TarjetasService } from '../contratos';
import { exigirAdmin, fallar, grupoDeTitular, responder, usuarioActual } from './comun';
import { db, siguiente } from './db';

const hoy = () => new Date().toISOString().slice(0, 10);
const vencida = (t: Tarjeta) => !!t.fechaVencimiento && t.fechaVencimiento < hoy();

function visible(id: number) {
  const t = db.tarjetas.find((x) => x.idTarjeta === id) ?? fallar('TARJETA_NO_ENCONTRADA', 'Tarjeta no encontrada');
  const u = usuarioActual();
  const dependientes = grupoDeTitular(u.idUsuario)?.miembros.map((m) => m.usuarioId) ?? [];
  if (u.rol !== 'ADMINISTRADOR' && t.usuarioId !== u.idUsuario && !dependientes.includes(t.usuarioId!)) {
    fallar('ACCESO_DENEGADO', 'No puede consultar esta tarjeta');
  }
  return t;
}

function emitir(usuarioId: string | null, fechaVencimiento: string | null): Tarjeta {
  const t: Tarjeta = {
    idTarjeta: ++siguiente.tarjeta, numeroTarjeta: String(++siguiente.numero), usuarioId, saldo: 0, estado: 'ACTIVA',
    porcentajeDescuento: 0, fechaEmision: hoy(), fechaVencimiento,
  };
  db.tarjetas.push(t);
  return t;
}

export const tarjetas: TarjetasService = {
  listar: () => responder(() => {
    const u = usuarioActual();
    return u.rol === 'ADMINISTRADOR' ? db.tarjetas : db.tarjetas.filter((t) => t.usuarioId === u.idUsuario);
  }),

  familia: () => responder(() => {
    const dependientes = grupoDeTitular(usuarioActual().idUsuario)?.miembros.map((m) => m.usuarioId) ?? [];
    return db.tarjetas.filter((t) => t.usuarioId && dependientes.includes(t.usuarioId));
  }),

  obtener: (id) => responder(() => visible(id)),

  vincular: (numeroTarjeta) => responder(() => {
    const t = db.tarjetas.find((x) => x.numeroTarjeta === numeroTarjeta) ?? fallar('TARJETA_NO_ENCONTRADA', 'No existe una tarjeta con ese número');
    if (t.usuarioId) fallar('TARJETA_YA_VINCULADA', 'La tarjeta ya está vinculada a una cuenta');
    if (t.estado !== 'ACTIVA' || vencida(t)) fallar('OPERACION_INVALIDA', 'La tarjeta está bloqueada o vencida');
    t.usuarioId = usuarioActual().idUsuario;
    return t;
  }, 500),

  desvincular: (id) => responder(() => {
    const t = visible(id);
    if (t.usuarioId !== usuarioActual().idUsuario) fallar('ACCESO_DENEGADO', 'Solo el dueño puede desvincular la tarjeta');
    if (t.fechaVencimiento) fallar('OPERACION_INVALIDA', 'Las tarjetas de estudiante o jubilado no se desvinculan');
    t.usuarioId = null;
    t.porcentajeDescuento = 0;
    return t;
  }),

  saldo: (id) => responder(() => visible(id).saldo, 500),

  emitirLote: (cantidad) => responder(() => {
    exigirAdmin();
    return Array.from({ length: cantidad }, () => emitir(null, null));
  }),

  emitirEspecial: (idUsuario, tipo) => responder(() => {
    exigirAdmin();
    const vence = new Date();
    vence.setFullYear(vence.getFullYear() + (tipo === 'ESTUDIANTE' ? 1 : 5));
    return emitir(idUsuario, vence.toISOString().slice(0, 10));
  }),
};
