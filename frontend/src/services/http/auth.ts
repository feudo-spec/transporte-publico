import type { Rol, RolInfo, TokenResponse, UUID } from '../../types';
import type { AuthService } from '../contratos';
import { guardarTokens, leerTokens } from '../sesionGuardada';
import { get, post, put } from './cliente';

export const auth: AuthService = {
  async login(datos) {
    const tokens = await post<TokenResponse>('/api/auth/login', datos, { publico: true });
    guardarTokens({ accessToken: tokens.accessToken, refreshToken: tokens.refreshToken });
    return tokens;
  },

  registro: (datos) => post<{ idUsuario: UUID }>('/api/auth/registro', datos, { publico: true }),

  async logout() {
    const tokens = leerTokens();
    try {
      if (tokens) await post<void>('/api/auth/logout', { refreshToken: tokens.refreshToken }, { sinAviso: true });
    } finally {
      guardarTokens(null);
    }
  },

  roles: () => get<RolInfo[]>('/api/auth/roles'),

  async rolesDe(ids) {
    if (ids.length === 0) return {};
    const lista = await get<{ idUsuario: UUID; roles: Rol[] }[]>('/api/auth/credenciales/roles', { ids: ids.join(',') });
    return Object.fromEntries(lista.map((r) => [r.idUsuario, r.roles.includes('ADMINISTRADOR') ? 'ADMINISTRADOR' : 'USUARIO']));
  },

  asignarRol: (idUsuario, rol) => put<void>(`/api/auth/credenciales/${idUsuario}/roles`, { roles: [rol] }),
};
