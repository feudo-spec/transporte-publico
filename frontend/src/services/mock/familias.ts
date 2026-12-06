import type { GrupoFamiliar } from '../../types';
import type { FamiliasService } from '../contratos';
import { buscarUsuario, fallar, grupoDeTitular, nombreCompleto, recargadoEsteMes, responder, usuarioActual } from './comun';
import { db, siguiente, type GrupoDb } from './db';

function aGrupo(g: GrupoDb): GrupoFamiliar {
  const titular = buscarUsuario(g.titularId);
  return {
    id: g.id, nombre: g.nombre, fechaCreacion: g.fechaCreacion, titularId: g.titularId,
    miembros: [
      { id: 0, usuarioId: titular.idUsuario, esTitular: true, parentesco: null, limiteMensualRecarga: null, fechaAlta: g.fechaCreacion.slice(0, 10),
        nombre: nombreCompleto(titular), cedula: titular.cedula, recargadoEsteMes: null },
      ...g.miembros.map((m, i) => {
        const u = buscarUsuario(m.usuarioId);
        return { ...m, id: i + 1, esTitular: false, nombre: nombreCompleto(u), cedula: u.cedula, recargadoEsteMes: recargadoEsteMes(u.idUsuario) };
      }),
    ],
  };
}

const propio = (id: number) => {
  const g = db.grupos.find((x) => x.id === id) ?? fallar('FAMILIA_NO_ENCONTRADA', 'La familia no existe');
  if (g.titularId !== usuarioActual().idUsuario) fallar('ACCESO_DENEGADO', 'No es el titular de esta familia');
  return g;
};

const enAlgunaFamilia = (usuarioId: string) =>
  db.grupos.some((g) => g.titularId === usuarioId || g.miembros.some((m) => m.usuarioId === usuarioId));

export const familias: FamiliasService = {
  miGrupo: () => responder(() => {
    const g = grupoDeTitular(usuarioActual().idUsuario);
    return g ? aGrupo(g) : null;
  }),

  crear: (nombre) => responder(() => {
    const u = usuarioActual();
    if (enAlgunaFamilia(u.idUsuario)) fallar('USUARIO_YA_EN_FAMILIA', 'Ya perteneces a una familia');
    const g: GrupoDb = { id: ++siguiente.grupo, nombre, titularId: u.idUsuario, fechaCreacion: new Date().toISOString(), miembros: [] };
    db.grupos.push(g);
    return aGrupo(g);
  }),

  disolver: (id) => responder(() => {
    propio(id);
    db.grupos.splice(db.grupos.findIndex((g) => g.id === id), 1);
  }),

  agregarMiembro: (id, { cedula, parentesco, limiteMensualRecarga }) => responder(() => {
    const g = propio(id);
    const u = db.usuarios.find((x) => x.cedula === cedula.trim()) ?? fallar('USUARIO_NO_ENCONTRADO', 'No hay un usuario con esa cédula');
    if (u.estado !== 'ACTIVO') fallar('USUARIO_INACTIVO', 'El usuario no está activo');
    if (enAlgunaFamilia(u.idUsuario)) fallar('USUARIO_YA_EN_FAMILIA', 'El usuario ya pertenece a una familia');
    g.miembros.push({ usuarioId: u.idUsuario, parentesco, limiteMensualRecarga, fechaAlta: new Date().toISOString().slice(0, 10) });
  }),

  cambiarLimite: (id, usuarioId, limite) => responder(() => {
    const m = propio(id).miembros.find((x) => x.usuarioId === usuarioId) ?? fallar('MIEMBRO_NO_ENCONTRADO', 'Miembro no encontrado');
    m.limiteMensualRecarga = limite;
  }),

  eliminarMiembro: (id, usuarioId) => responder(() => {
    const g = propio(id);
    g.miembros = g.miembros.filter((m) => m.usuarioId !== usuarioId);
  }),
};
