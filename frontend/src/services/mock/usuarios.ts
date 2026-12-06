import type { UsuariosService } from '../contratos';
import { buscarUsuario, exigirAdmin, fallar, paginar, responder, sinPassword, usuarioActual } from './comun';
import { db } from './db';

export const usuarios: UsuariosService = {
  perfil: () => responder(() => {
    const u = usuarioActual();
    if (u.rol === 'ADMINISTRADOR') fallar('PERFIL_NO_ENCONTRADO', 'No existe un perfil para este usuario');
    return sinPassword(u);
  }),

  actualizarPerfil: ({ telefono, ...datos }) => responder(() => {
    const u = usuarioActual();
    Object.assign(u, datos, { telefono: telefono || null });
    return sinPassword(u);
  }),

  listar: ({ cedula, estado, pagina }) => responder(() => {
    exigirAdmin();
    const lista = db.usuarios
      .filter((u) => u.rol === 'USUARIO' && (!cedula || u.cedula === cedula.trim()) && (!estado || u.estado === estado))
      .map(sinPassword);
    return paginar(lista, pagina);
  }),

  obtener: (id) => responder(() => { exigirAdmin(); return sinPassword(buscarUsuario(id)); }),

  desactivar: (id) => responder(() => {
    exigirAdmin();
    const u = buscarUsuario(id);
    if (u.estado === 'DESACTIVADO') fallar('USUARIO_YA_DESACTIVADO', 'El usuario ya está desactivado');
    u.estado = 'DESACTIVADO';
    db.tarjetas.filter((t) => t.usuarioId === id).forEach((t) => { t.estado = 'BLOQUEADA'; });
    return sinPassword(u);
  }),
};
