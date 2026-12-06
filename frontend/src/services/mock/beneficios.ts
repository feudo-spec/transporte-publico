import type { Solicitud } from '../../types';
import type { BeneficiosService } from '../contratos';
import { exigirAdmin, fallar, paginar, responder, usuarioActual } from './comun';
import { db, siguiente } from './db';

const documentos = new Map<number, Blob>();

export const beneficios: BeneficiosService = {
  tipos: () => responder(() => db.tiposBeneficio.filter((t) => t.activo || usuarioActual().rol === 'ADMINISTRADOR')),

  misSolicitudes: () => responder(() =>
    db.solicitudes.filter((s) => s.idUsuario === usuarioActual().idUsuario).sort((a, b) => b.fechaSolicitud.localeCompare(a.fechaSolicitud))),

  solicitar: (idTipoBeneficio, idTarjeta, documento) => responder(() => {
    const u = usuarioActual();
    const t = db.tarjetas.find((x) => x.idTarjeta === idTarjeta);
    if (!t || t.usuarioId !== u.idUsuario) fallar('TARJETA_AJENA', 'La tarjeta no pertenece al usuario');
    const abiertas = db.solicitudes.filter((s) => s.idTarjeta === idTarjeta);
    if (abiertas.some((s) => s.estado === 'PENDIENTE')) fallar('SOLICITUD_PENDIENTE', 'La tarjeta ya tiene una solicitud pendiente');
    if (abiertas.some((s) => s.asignacion?.estado === 'VIGENTE')) fallar('BENEFICIO_VIGENTE', 'La tarjeta ya tiene un beneficio vigente');
    const tipo = db.tiposBeneficio.find((x) => x.idTipoBeneficio === idTipoBeneficio)!;
    const idSolicitud = ++siguiente.solicitud;
    documentos.set(idSolicitud, documento);
    const solicitud: Solicitud = {
      idSolicitud, idUsuario: u.idUsuario, idTarjeta, estado: 'PENDIENTE', documentoUrl: `/api/beneficios/solicitudes/${idSolicitud}/documento`,
      tipoBeneficio: { idTipoBeneficio, nombre: tipo.nombre, porcentajeDescuento: tipo.porcentajeDescuento },
      motivoRechazo: null, fechaSolicitud: new Date().toISOString(), fechaResolucion: null,
    };
    db.solicitudes.push(solicitud);
    return solicitud;
  }, 700),

  pendientes: (pagina) => responder(() => {
    exigirAdmin();
    return paginar(db.solicitudes.filter((s) => s.estado === 'PENDIENTE').sort((a, b) => a.fechaSolicitud.localeCompare(b.fechaSolicitud)), pagina);
  }),

  resolver: (idSolicitud, resolucion) => responder(() => {
    exigirAdmin();
    const s = db.solicitudes.find((x) => x.idSolicitud === idSolicitud) ?? fallar('SOLICITUD_NO_ENCONTRADA', 'Solicitud no encontrada');
    if (s.estado !== 'PENDIENTE') fallar('SOLICITUD_YA_RESUELTA', 'La solicitud ya fue resuelta');
    s.estado = resolucion.estado;
    s.fechaResolucion = new Date().toISOString();
    if (resolucion.estado === 'RECHAZADA') {
      s.motivoRechazo = resolucion.motivoRechazo;
      return s;
    }
    const tipo = db.tiposBeneficio.find((t) => t.idTipoBeneficio === s.tipoBeneficio.idTipoBeneficio)!;
    const fin = new Date();
    fin.setMonth(fin.getMonth() + tipo.vigenciaMeses);
    s.asignacion = { idAsignacion: idSolicitud, fechaInicio: new Date().toISOString().slice(0, 10), fechaFin: fin.toISOString().slice(0, 10), estado: 'VIGENTE' };
    const tarjeta = db.tarjetas.find((t) => t.idTarjeta === s.idTarjeta);
    if (tarjeta) tarjeta.porcentajeDescuento = tipo.porcentajeDescuento;
    return s;
  }),

  documento: (solicitud) => responder(() =>
    documentos.get(solicitud.idSolicitud) ?? new Blob(['Documento de ejemplo (datos simulados)'], { type: 'text/plain' })),
};
