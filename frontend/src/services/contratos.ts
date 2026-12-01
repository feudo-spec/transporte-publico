/**
 * Contratos que consume la interfaz. Para conectar el backend, implementa estas interfaces
 * con fetch y cambia la exportación en `services/index.ts`.
 * El usuario autenticado se deduce del token, por eso no viaja como parámetro.
 */
import type {
  ActividadMiembro, ActualizarPerfilRequest, AgregarMiembroRequest, AsociarTarjetaRequest, Beneficio, Centavos,
  CrearMetodoPagoRequest, DestinoRecarga, FiltroTransacciones, GrupoFamiliar, LoginRequest, MetodoPago, Recarga,
  RecargaRequest, RegistroRequest, ResolucionRequest, SolicitudDetallada, Tarjeta, TokenResponse, Transaccion,
  Usuario, UUID,
} from '../types';

export interface AuthService {
  /** POST /api/auth/login */
  login(datos: LoginRequest): Promise<TokenResponse>;
  /** POST /api/auth/registro */
  registro(datos: RegistroRequest): Promise<{ idUsuario: UUID }>;
  /** POST /api/auth/logout */
  logout(): Promise<void>;
}

export interface UsuariosService {
  /** GET /api/usuarios/me */
  perfil(): Promise<Usuario>;
  /** PUT /api/usuarios/me */
  actualizarPerfil(datos: ActualizarPerfilRequest): Promise<Usuario>;
  /** GET /api/usuarios (administrador) */
  listar(): Promise<Usuario[]>;
  /** PATCH /api/usuarios/{id}/estado (administrador) */
  cambiarEstado(id: UUID, activo: boolean): Promise<Usuario>;
}

export interface TarjetasService {
  /** GET /api/tarjetas (del usuario autenticado) */
  listar(): Promise<Tarjeta[]>;
  /** POST /api/tarjetas */
  asociar(datos: AsociarTarjetaRequest): Promise<Tarjeta>;
  /** GET /api/tarjetas/{id}/saldo */
  saldo(id: UUID): Promise<Centavos>;
}

export interface RecargasService {
  /** GET /api/recargas/destinos */
  destinos(): Promise<(DestinoRecarga & { tarjeta: Tarjeta })[]>;
  /** POST /api/recargas */
  recargar(datos: RecargaRequest): Promise<{ recarga: Recarga; saldoAnterior: Centavos; saldoNuevo: Centavos }>;
  /** GET /api/metodos-pago/usuario/{usuarioId} */
  metodosPago(): Promise<MetodoPago[]>;
  /** POST /api/metodos-pago */
  agregarMetodo(datos: CrearMetodoPagoRequest): Promise<MetodoPago>;
  /** DELETE /api/metodos-pago/{id} */
  eliminarMetodo(id: UUID): Promise<void>;
}

export interface TransaccionesService {
  /** GET /api/transacciones?tarjetaId&tipo&desde&hasta (más recientes primero) */
  listar(filtro: FiltroTransacciones): Promise<Transaccion[]>;
}

export interface BeneficiosService {
  /** GET /api/beneficios */
  catalogo(): Promise<Beneficio[]>;
  /** GET /api/beneficios/solicitudes/mias */
  misSolicitudes(): Promise<SolicitudDetallada[]>;
  /** POST /api/beneficios/solicitudes (multipart) */
  solicitar(beneficioId: UUID, documento: File): Promise<void>;
  /** GET /api/beneficios/solicitudes?estado=PENDIENTE (administrador) */
  pendientes(): Promise<SolicitudDetallada[]>;
  /** PUT /api/beneficios/solicitudes/{id}/resolucion (administrador) */
  resolver(solicitudId: UUID, resolucion: ResolucionRequest): Promise<void>;
}

export interface FamiliasService {
  /** GET /api/familias/mia — null si el usuario no es titular de un grupo. */
  miGrupo(): Promise<GrupoFamiliar | null>;
  /** POST /api/familias */
  crear(nombre: string): Promise<GrupoFamiliar>;
  /** DELETE /api/familias/{id} */
  disolver(grupoId: UUID): Promise<void>;
  /** POST /api/familias/{id}/miembros */
  agregarMiembro(grupoId: UUID, datos: AgregarMiembroRequest): Promise<void>;
  /** PATCH /api/familias/{id}/miembros/{usuarioId} */
  cambiarLimite(grupoId: UUID, usuarioId: UUID, limite: Centavos): Promise<void>;
  /** DELETE /api/familias/{id}/miembros/{usuarioId} */
  eliminarMiembro(grupoId: UUID, usuarioId: UUID): Promise<void>;
  /** GET /api/familias/{id}/miembros/{usuarioId}/actividad */
  actividad(grupoId: UUID, usuarioId: UUID): Promise<ActividadMiembro>;
}

export interface Api {
  auth: AuthService;
  usuarios: UsuariosService;
  tarjetas: TarjetasService;
  recargas: RecargasService;
  transacciones: TransaccionesService;
  beneficios: BeneficiosService;
  familias: FamiliasService;
}
