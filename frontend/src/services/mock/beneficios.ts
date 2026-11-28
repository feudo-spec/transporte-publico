import type { SolicitudBeneficio, SolicitudDetallada, UUID } from '../../types';
import { nuevoId } from '../../utils/id';
import type { BeneficiosService } from '../contratos';
import {
  buscarUsuario, exigirSesion, fallar, nombreCompleto, responder, usuarioActual,
} from './comun';
import { db } from './db';

const buscarBeneficio = (id: UUID) =>
  db.beneficios.find((b) => b.id === id) ?? fallar('NO_ENCONTRADO', 'Beneficio no encontrado');

function detallar(s: SolicitudBeneficio): SolicitudDetallada {
  const u = buscarUsuario(s.usuarioId);
  return { ...s, beneficio: buscarBeneficio(s.beneficioId), solicitante: { nombre: nombreCompleto(u), cedula: u.cedula } };
}

export const beneficios: BeneficiosService = {
  catalogo: () => responder(() => db.beneficios),

  misSolicitudes: () =>
    responder(() => {
      const { idUsuario } = usuarioActual();
      return db.solicitudes
        .filter((s) => s.usuarioId === idUsuario)
        .sort((a, b) => b.fechaSolicitud.localeCompare(a.fechaSolicitud))
        .map(detallar);
    }),

  solicitar: (beneficioId, archivo) =>
    responder(() => {
      const { idUsuario } = usuarioActual();
      buscarBeneficio(beneficioId);
      const ahora = new Date().toISOString();
      const repetida = db.solicitudes.some(
        (s) => s.usuarioId === idUsuario && s.beneficioId === beneficioId
          && (s.estado === 'PENDIENTE' || (s.estado === 'APROBADO' && s.vigenteHasta! > ahora)),
      );
      if (repetida) fallar('SOLICITUD_DUPLICADA', 'Ya tienes una solicitud pendiente o vigente para este beneficio');
      db.solicitudes.push({
        id: nuevoId(), beneficioId, usuarioId: idUsuario, estado: 'PENDIENTE', fechaSolicitud: ahora,
        documento: { nombre: archivo.name, tamanoBytes: archivo.size, url: URL.createObjectURL(archivo) },
      });
    }, 900),

  pendientes: () =>
    responder(() => {
      exigirSesion('ADMINISTRADOR');
      return db.solicitudes
        .filter((s) => s.estado === 'PENDIENTE')
        .sort((a, b) => a.fechaSolicitud.localeCompare(b.fechaSolicitud))
        .map(detallar);
    }),

  resolver: (solicitudId, resolucion) =>
    responder(() => {
      exigirSesion('ADMINISTRADOR');
      const s = db.solicitudes.find((x) => x.id === solicitudId) ?? fallar('NO_ENCONTRADO', 'Solicitud no encontrada');
      if (s.estado !== 'PENDIENTE') fallar('SOLICITUD_RESUELTA', 'La solicitud ya fue resuelta');
      s.fechaResolucion = new Date().toISOString();
      if (resolucion.estado === 'RECHAZADO') {
        Object.assign(s, resolucion);
        return;
      }
      const beneficio = buscarBeneficio(s.beneficioId);
      const vence = new Date();
      vence.setMonth(vence.getMonth() + beneficio.vigenciaMeses);
      Object.assign(s, { estado: 'APROBADO', vigenteHasta: vence.toISOString() });
      // Equivale al evento BeneficioAprobado que consume tarjetas-service.
      db.tarjetas
        .filter((t) => t.usuarioId === s.usuarioId)
        .forEach((t) => { t.porcentajeDescuento = beneficio.porcentajeDescuento; });
    }, 700),
};
