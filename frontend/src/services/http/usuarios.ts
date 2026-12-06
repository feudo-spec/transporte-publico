import type { Pagina, Usuario } from '../../types';
import type { UsuariosService } from '../contratos';
import { get, post, put } from './cliente';

export const usuarios: UsuariosService = {
  perfil: () => get<Usuario>('/api/usuarios/me'),
  actualizarPerfil: (datos) => put<Usuario>('/api/usuarios/me', datos),
  listar: ({ cedula, estado, pagina }) =>
    get<Pagina<Usuario>>('/api/usuarios', { cedula: cedula?.trim(), estado, pagina, tamano: 20 }),
  obtener: (id) => get<Usuario>(`/api/usuarios/${id}`),
  desactivar: (id) => post<Usuario>(`/api/usuarios/${id}/desactivar`),
};
