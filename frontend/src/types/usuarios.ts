import type { Fecha, FechaHora, UUID } from './comun';

export type Rol = 'USUARIO' | 'ADMINISTRADOR';

export interface Usuario {
  idUsuario: UUID;
  correo: string;
  cedula: string;
  nombres: string;
  apellidos: string;
  fechaNacimiento: Fecha;
  telefono: string;
  roles: Rol[];
  activo: boolean;
  creadoEn: FechaHora;
}

/** POST /api/auth/login */
export interface LoginRequest {
  correo: string;
  password: string;
}

export interface TokenResponse {
  accessToken: string;
  refreshToken: string;
  tipo: 'Bearer';
  expiraEn: number;
}

/** POST /api/auth/registro */
export interface RegistroRequest {
  correo: string;
  password: string;
  cedula: string;
  nombres: string;
  apellidos: string;
  fechaNacimiento: Fecha;
  telefono: string;
}

/** PUT /api/usuarios/me — correo y cédula no se editan desde el perfil. */
export type ActualizarPerfilRequest = Pick<Usuario, 'nombres' | 'apellidos' | 'telefono' | 'fechaNacimiento'>;
