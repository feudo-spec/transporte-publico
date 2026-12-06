/**
 * Lo que la interfaz le pide al backend. Hay dos implementaciones: `http/` (la Gateway)
 * y `mock/` (datos simulados), y `services/index.ts` elige una con VITE_USAR_MOCK.
 * El usuario sale siempre del token, por eso no viaja como parámetro.
 */
import type {
  ActualizarPerfilRequest, AgregarMiembroRequest, Centavos, FiltroPagos, FiltroTransacciones, FiltroUsuarios,
  GrupoFamiliar, LoginRequest, MetodoPago, PagoPasaje, Pagina, Recarga, RecargaRequest, RegistroRequest,
  ResolucionRequest, Rol, RolInfo, Solicitud, Tarjeta, TipoBeneficio, TipoTarjetaEspecial, TokenResponse, Transaccion,
  Usuario, UUID,
} from '../types';

export interface AuthService {
  login(datos: LoginRequest): Promise<TokenResponse>;
  registro(datos: RegistroRequest): Promise<{ idUsuario: UUID }>;
  logout(): Promise<void>;
  /** Catálogo de roles con sus permisos (solo administrador). */
  roles(): Promise<RolInfo[]>;
  /** Rol de cada usuario; los que no aparecen no tienen credencial. */
  rolesDe(ids: UUID[]): Promise<Record<UUID, Rol>>;
  asignarRol(idUsuario: UUID, rol: Rol): Promise<void>;
}

export interface UsuariosService {
  perfil(): Promise<Usuario>;
  actualizarPerfil(datos: ActualizarPerfilRequest): Promise<Usuario>;
  listar(filtro: FiltroUsuarios): Promise<Pagina<Usuario>>;
  obtener(id: UUID): Promise<Usuario>;
  desactivar(id: UUID): Promise<Usuario>;
}

export interface TarjetasService {
  /** Las del usuario; el administrador recibe todas. */
  listar(): Promise<Tarjeta[]>;
  /** Las de los dependientes del titular. */
  familia(): Promise<Tarjeta[]>;
  obtener(id: number): Promise<Tarjeta>;
  vincular(numeroTarjeta: string): Promise<Tarjeta>;
  desvincular(id: number): Promise<Tarjeta>;
  saldo(id: number): Promise<Centavos>;
  emitirLote(cantidad: number): Promise<Tarjeta[]>;
  emitirEspecial(idUsuario: UUID, tipo: TipoTarjetaEspecial): Promise<Tarjeta>;
}

export interface RecargasService {
  /** Crea la recarga PENDIENTE con el link de PayPal. */
  recargar(datos: RecargaRequest): Promise<Recarga>;
  /** Cobra en PayPal lo que el usuario aprobó y acredita el saldo. */
  confirmar(id: UUID): Promise<Recarga>;
  cancelar(id: UUID): Promise<Recarga>;
  obtener(id: UUID): Promise<Recarga>;
  listar(): Promise<Recarga[]>;
  /** Para el titular: las recargas de un dependiente y las hechas a sus tarjetas. */
  delUsuario(usuarioId: UUID): Promise<Recarga[]>;
  metodosPago(): Promise<MetodoPago[]>;
  eliminarMetodo(id: number): Promise<void>;
}

export interface TransaccionesService {
  listar(filtro: FiltroTransacciones): Promise<Pagina<Transaccion>>;
  pagos(filtro: FiltroPagos): Promise<Pagina<PagoPasaje>>;
}

export interface BeneficiosService {
  tipos(): Promise<TipoBeneficio[]>;
  misSolicitudes(): Promise<Solicitud[]>;
  solicitar(idTipoBeneficio: number, idTarjeta: number, documento: File): Promise<Solicitud>;
  /** Las pendientes, de la más antigua a la más reciente (administrador). */
  pendientes(pagina: number): Promise<Pagina<Solicitud>>;
  resolver(idSolicitud: number, resolucion: ResolucionRequest): Promise<Solicitud>;
  documento(solicitud: Solicitud): Promise<Blob>;
}

export interface FamiliasService {
  /** null si el usuario no es titular de un grupo. */
  miGrupo(): Promise<GrupoFamiliar | null>;
  crear(nombre: string): Promise<GrupoFamiliar>;
  disolver(id: number): Promise<void>;
  agregarMiembro(id: number, datos: AgregarMiembroRequest): Promise<void>;
  cambiarLimite(id: number, usuarioId: UUID, limite: Centavos): Promise<void>;
  eliminarMiembro(id: number, usuarioId: UUID): Promise<void>;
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

