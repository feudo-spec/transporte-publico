import type { Fecha, FechaHora, UUID } from './comun';

export type Rol = 'USUARIO' | 'ADMINISTRADOR';

export type EstadoUsuario = 'ACTIVO' | 'DESACTIVADO';

/** Perfil de usuarios-service. */
export interface Usuario {
  idUsuario: UUID;
  cedula: string;
  nombres: string;
  apellidos: string;
  fechaNacimiento: Fecha;
  correo: string;
  telefono: string | null;
  estado: EstadoUsuario;
  fechaRegistro: FechaHora;
}

/** Quien inició sesión. El administrador inicial no tiene perfil en usuarios-service. */
/** Un rol del sistema con los permisos que da. */
export interface RolInfo {
  nombre: string;
  descripcion: string;
  permisos: string[];
}

export interface UsuarioSesion {
  idUsuario: UUID;
  correo: string;
  rol: Rol;
  perfil: Usuario | null;
}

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

export interface RegistroRequest {
  correo: string;
  password: string;
  cedula: string;
  nombres: string;
  apellidos: string;
  fechaNacimiento: Fecha;
  telefono?: string;
}

/** La cédula y el correo no se editan. */
export interface ActualizarPerfilRequest {
  nombres: string;
  apellidos: string;
  fechaNacimiento: Fecha;
  telefono?: string;
}

export interface FiltroUsuarios {
  cedula?: string;
  estado?: EstadoUsuario;
  pagina: number;
}
