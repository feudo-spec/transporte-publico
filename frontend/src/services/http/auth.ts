import type { TokenResponse, UUID } from '../../types';
import type { AuthService } from '../contratos';
import { guardarTokens, leerTokens } from '../sesionGuardada';
import { post } from './cliente';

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
};
