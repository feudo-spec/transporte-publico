import type { UsuariosService } from '../contratos';
import { buscarUsuario, exigirSesion, fallar, responder, sinPassword, usuarioActual } from './comun';
import { db } from './db';

export const usuarios: UsuariosService = {
  perfil: () => responder(() => sinPassword(usuarioActual())),

  actualizarPerfil: (datos) => responder(() => sinPassword(Object.assign(usuarioActual(), datos))),

  listar: () =>
    responder(() => {
      exigirSesion('ADMINISTRADOR');
      return db.usuarios.map(sinPassword);
    }),

  cambiarEstado: (id, activo) =>
    responder(() => {
      const actual = exigirSesion('ADMINISTRADOR');
      if (id === actual.idUsuario) fallar('OPERACION_INVALIDA', 'No puedes cambiar el estado de tu propia cuenta');
      return sinPassword(Object.assign(buscarUsuario(id), { activo }));
    }),
};
