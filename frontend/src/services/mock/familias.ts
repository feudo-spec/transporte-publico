import type { Centavos, GrupoFamiliar, UUID } from '../../types';
import { nuevoId } from '../../utils/id';
import type { FamiliasService } from '../contratos';
import {
  buscarUsuario, fallar, nombreCompleto, recargadoEsteMes, responder, usuarioActual,
} from './comun';
import { db, type GrupoDb } from './db';

function detallar(g: GrupoDb): GrupoFamiliar {
  return {
    ...g,
    miembros: g.miembros.map((m) => {
      const u = buscarUsuario(m.usuarioId);
      return { ...m, cedula: u.cedula, nombre: nombreCompleto(u), recargadoEsteMes: recargadoEsteMes(m.usuarioId) };
    }),
  };
}

/** Solo el titular puede gestionar su grupo. */
function grupoPropio(grupoId: UUID) {
  const { idUsuario } = usuarioActual();
  return db.grupos.find((g) => g.id === grupoId && g.titularId === idUsuario)
    ?? fallar('NO_AUTORIZADO', 'No administras este grupo familiar');
}

function miembroDe(grupoId: UUID, usuarioId: UUID) {
  return grupoPropio(grupoId).miembros.find((m) => m.usuarioId === usuarioId)
    ?? fallar('NO_ENCONTRADO', 'Esa persona no pertenece al grupo');
}

function validarLimite(limite: Centavos) {
  if (!Number.isInteger(limite) || limite < 100 || limite > 50000) {
    fallar('VALIDACION', 'El límite mensual debe estar entre $1.00 y $500.00');
  }
}

export const familias: FamiliasService = {
  miGrupo: () =>
    responder(() => {
      const { idUsuario } = usuarioActual();
      const grupo = db.grupos.find((g) => g.titularId === idUsuario);
      return grupo ? detallar(grupo) : null;
    }),

  crear: (nombre) =>
    responder(() => {
      const { idUsuario } = usuarioActual();
      if (db.grupos.some((g) => g.titularId === idUsuario || g.miembros.some((m) => m.usuarioId === idUsuario))) {
        fallar('YA_EN_GRUPO', 'Ya perteneces a un grupo familiar');
      }
      const grupo: GrupoDb = { id: nuevoId(), nombre, titularId: idUsuario, miembros: [] };
      db.grupos.push(grupo);
      return detallar(grupo);
    }),

  disolver: (grupoId) =>
    responder(() => {
      db.grupos.splice(db.grupos.indexOf(grupoPropio(grupoId)), 1);
    }),

  agregarMiembro: (grupoId, { cedula, parentesco, limiteMensualRecarga }) =>
    responder(() => {
      const grupo = grupoPropio(grupoId);
      validarLimite(limiteMensualRecarga);
      const u = db.usuarios.find((x) => x.cedula.toUpperCase() === cedula.trim().toUpperCase())
        ?? fallar('NO_ENCONTRADO', 'No hay un usuario registrado con esa cédula');
      if (u.idUsuario === grupo.titularId) fallar('OPERACION_INVALIDA', 'El titular no puede ser su propio dependiente');
      if (!u.activo) fallar('USUARIO_DESACTIVADO', 'Esa cuenta está desactivada');
      if (db.grupos.some((g) => g.titularId === u.idUsuario || g.miembros.some((m) => m.usuarioId === u.idUsuario))) {
        fallar('YA_EN_GRUPO', 'Esa persona ya pertenece a un grupo familiar');
      }
      grupo.miembros.push({ usuarioId: u.idUsuario, parentesco, limiteMensualRecarga });
    }, 700),

  cambiarLimite: (grupoId, usuarioId, limite) =>
    responder(() => {
      validarLimite(limite);
      miembroDe(grupoId, usuarioId).limiteMensualRecarga = limite;
    }),

  eliminarMiembro: (grupoId, usuarioId) =>
    responder(() => {
      const miembro = miembroDe(grupoId, usuarioId);
      const { miembros } = grupoPropio(grupoId);
      miembros.splice(miembros.indexOf(miembro), 1);
    }),

  actividad: (grupoId, usuarioId) =>
    responder(() => {
      miembroDe(grupoId, usuarioId);
      const tarjetas = db.tarjetas.filter((t) => t.usuarioId === usuarioId);
      const ids = new Set(tarjetas.map((t) => t.id));
      const movimientos = db.transacciones
        .filter((m) => ids.has(m.tarjetaId))
        .sort((a, b) => b.fecha.localeCompare(a.fecha))
        .slice(0, 10);
      return { tarjetas, movimientos };
    }),
};
