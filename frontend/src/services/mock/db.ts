/** Base de datos simulada en memoria. Todo es ficticio y se reinicia al recargar la página. */
import type {
  MetodoPago, Parentesco, Recarga, Rol, Sistema, Solicitud, Tarjeta, TipoBeneficio, Transaccion, Usuario, UUID,
} from '../../types';
import { calcularDescuento } from '../../utils/dinero';

export const CUENTAS_DEMO = [
  { etiqueta: 'Usuario titular', correo: 'ana@correo.pa', password: 'Demo2026*' },
  { etiqueta: 'Administrador', correo: 'admin@correo.pa', password: 'Demo2026*' },
];

const uid = (entidad: number, n: number) => `${entidad}0000000-0000-4000-8000-${String(n).padStart(12, '0')}`;

export const ANA = uid(0, 1);
const LUIS = uid(0, 2);
const SOFIA = uid(0, 3);
const MARIO = uid(0, 4);
const ADMIN = uid(0, 6);

/** Fecha relativa a hoy, para que los datos de ejemplo siempre sean recientes. */
export function hace(dias: number, hora = 12) {
  const d = new Date();
  d.setDate(d.getDate() - dias);
  d.setHours(hora, 0, 0, 0);
  if (d.getTime() > Date.now()) d.setTime(Date.now());
  return d.toISOString();
}

export type UsuarioDb = Usuario & { password: string; rol: Rol };

function usuario(idUsuario: UUID, nombres: string, apellidos: string, cedula: string, correo: string, extra: Partial<UsuarioDb> = {}): UsuarioDb {
  return {
    idUsuario, nombres, apellidos, cedula, correo, fechaNacimiento: '2000-01-01', telefono: '6000-0000',
    estado: 'ACTIVO', fechaRegistro: hace(200), password: 'Demo2026*', rol: 'USUARIO', ...extra,
  };
}

const usuarios: UsuarioDb[] = [
  usuario(ANA, 'Ana', 'Pérez', '8-123-456', 'ana@correo.pa', { telefono: '6123-4567' }),
  usuario(LUIS, 'Luis', 'Pérez', '8-1010-2020', 'luis@correo.pa'),
  usuario(SOFIA, 'Sofía', 'Pérez', '8-1111-2222', 'sofia@correo.pa'),
  usuario(MARIO, 'Mario', 'Gómez', '4-777-888', 'mario@correo.pa'),
  usuario(uid(0, 5), 'Rosa', 'Castillo', '2-345-678', 'rosa@correo.pa', { estado: 'DESACTIVADO' }),
  usuario(ADMIN, 'Admin', 'Demo', '8-000-001', 'admin@correo.pa', { rol: 'ADMINISTRADOR' }),
];

const tarjeta = (idTarjeta: number, usuarioId: UUID | null, numeroTarjeta: string, saldo: number,
  porcentajeDescuento = 0, estado: Tarjeta['estado'] = 'ACTIVA', fechaVencimiento: string | null = null): Tarjeta =>
  ({ idTarjeta, usuarioId, numeroTarjeta, saldo, porcentajeDescuento, estado, fechaEmision: '2026-01-15', fechaVencimiento });

const tarjetas: Tarjeta[] = [
  tarjeta(1, ANA, '38495612', 4550, 30),
  tarjeta(2, ANA, '25417890', 315, 0, 'ACTIVA', '2027-03-01'),
  tarjeta(3, ANA, '11704432', 820, 0, 'BLOQUEADA'),
  tarjeta(4, LUIS, '52013344', 1260),
  tarjeta(5, SOFIA, '61029988', 480),
  tarjeta(6, MARIO, '77331122', 900),
  tarjeta(7, null, '90817263', 0),
  tarjeta(8, null, '43218765', 0),
];

type Semilla = [dias: number, hora: number, recarga: number] | [dias: number, hora: number, sistema: Sistema, lugar: string, tarifa: number];

let ultimaTransaccion = 0;

/** Del más reciente al más antiguo; el saldo resultante se calcula hacia atrás. */
function historial(idTarjeta: number, semillas: Semilla[]): Transaccion[] {
  const t = tarjetas.find((x) => x.idTarjeta === idTarjeta)!;
  let saldo = t.saldo;
  return semillas.map((s) => {
    const n = ++ultimaTransaccion;
    const comun = { idTransaccion: n, idOperacion: uid(3, n), idReferencia: uid(3, n), idTarjeta, fechaHora: hace(s[0], s[1]), saldoResultante: saldo };
    if (s.length === 3) {
      saldo -= s[2];
      return { ...comun, tipo: 'RECARGA', naturaleza: 'CREDITO', monto: s[2], pasaje: null };
    }
    const [, , sistema, estacionRuta, tarifaBase] = s;
    const descuentoAplicado = calcularDescuento(tarifaBase, t.porcentajeDescuento);
    const montoCobrado = tarifaBase - descuentoAplicado;
    saldo += montoCobrado;
    return {
      ...comun, tipo: 'PASAJE', naturaleza: 'DEBITO', monto: montoCobrado,
      pasaje: { idPago: n, sistema, estacionRuta, tarifaBase, descuentoAplicado, montoCobrado },
    };
  });
}

const transacciones: Transaccion[] = [
  ...historial(1, [[1, 18, 'METRO', 'Albrook', 35], [1, 7, 'METROBUS', 'C640 Vía España', 25], [2, 12, 2000], [3, 17, 'METRO', 'Iglesia del Carmen', 35], [8, 14, 1500]]),
  ...historial(2, [[3, 17, 'METRO', 'San Miguelito', 35], [12, 8, 500]]),
  ...historial(4, [[0, 6, 'METRO', 'Los Andes', 35], [0, 5, 1000], [2, 13, 'METROBUS', 'K470 Transístmica', 25]]),
  ...historial(5, [[5, 7, 'METRO', 'Pan de Azúcar', 35]]),
];

const metodosPago: MetodoPago[] = [
  { id: 1, usuarioId: ANA, tipo: 'PAYPAL', alias: 'ana.perez@personal.example.com', ultimos4: null, activo: true, fechaCreacion: hace(30) },
];

const recargas: Recarga[] = [
  {
    id: uid(7, 1), tarjetaId: 1, usuarioId: ANA, metodoPagoId: 1, monto: 2000, estado: 'APROBADA', referenciaPasarela: '7RD72741RK539581S',
    motivoRechazo: null, fechaSolicitud: hace(2, 12), fechaConfirmacion: hace(2, 12),
  },
  {
    id: uid(7, 2), tarjetaId: 4, usuarioId: ANA, metodoPagoId: 1, monto: 1000, estado: 'APROBADA', referenciaPasarela: '2GG27451X0012345A',
    motivoRechazo: null, fechaSolicitud: hace(0, 5), fechaConfirmacion: hace(0, 5),
  },
];

const tiposBeneficio: TipoBeneficio[] = [
  { idTipoBeneficio: 1, nombre: 'Descuento estudiantil', porcentajeDescuento: 30, vigenciaMeses: 12, activo: true,
    requisitos: 'Constancia de matrícula del periodo vigente y cédula o carné juvenil.' },
  { idTipoBeneficio: 2, nombre: 'Jubilados y tercera edad', porcentajeDescuento: 50, vigenciaMeses: 24, activo: true,
    requisitos: 'Cédula vigente y carné de jubilado o resolución de pensión.' },
  { idTipoBeneficio: 3, nombre: 'Personas con discapacidad', porcentajeDescuento: 40, vigenciaMeses: 36, activo: true,
    requisitos: 'Certificación oficial de discapacidad y cédula vigente.' },
];

const tipo = (id: number) => {
  const { idTipoBeneficio, nombre, porcentajeDescuento } = tiposBeneficio.find((t) => t.idTipoBeneficio === id)!;
  return { idTipoBeneficio, nombre, porcentajeDescuento };
};

const solicitudes: Solicitud[] = [
  { idSolicitud: 1, idUsuario: ANA, idTarjeta: 1, tipoBeneficio: tipo(1), estado: 'APROBADA', documentoUrl: '/api/beneficios/solicitudes/1/documento',
    motivoRechazo: null, fechaSolicitud: hace(70), fechaResolucion: hace(65),
    asignacion: { idAsignacion: 1, fechaInicio: hace(65).slice(0, 10), fechaFin: hace(-300).slice(0, 10), estado: 'VIGENTE' } },
  { idSolicitud: 2, idUsuario: ANA, idTarjeta: 2, tipoBeneficio: tipo(3), estado: 'RECHAZADA', documentoUrl: '/api/beneficios/solicitudes/2/documento',
    motivoRechazo: 'El documento adjunto no es legible.', fechaSolicitud: hace(120), fechaResolucion: hace(115) },
  { idSolicitud: 3, idUsuario: MARIO, idTarjeta: 6, tipoBeneficio: tipo(2), estado: 'PENDIENTE', documentoUrl: '/api/beneficios/solicitudes/3/documento',
    motivoRechazo: null, fechaSolicitud: hace(3), fechaResolucion: null },
  { idSolicitud: 4, idUsuario: LUIS, idTarjeta: 4, tipoBeneficio: tipo(1), estado: 'PENDIENTE', documentoUrl: '/api/beneficios/solicitudes/4/documento',
    motivoRechazo: null, fechaSolicitud: hace(1), fechaResolucion: null },
];

export interface MiembroDb { usuarioId: UUID; parentesco: Parentesco; limiteMensualRecarga: number; fechaAlta: string }

export interface GrupoDb { id: number; nombre: string; titularId: UUID; fechaCreacion: string; miembros: MiembroDb[] }

const grupos: GrupoDb[] = [
  { id: 1, nombre: 'Familia Pérez', titularId: ANA, fechaCreacion: hace(60), miembros: [
    { usuarioId: LUIS, parentesco: 'HIJO', limiteMensualRecarga: 3000, fechaAlta: hace(60).slice(0, 10) },
  ] },
];

export const db = { usuarios, tarjetas, transacciones, metodosPago, recargas, tiposBeneficio, solicitudes, grupos };

export const siguiente = { tarjeta: 100, transaccion: 100, solicitud: 10, grupo: 10, metodo: 10, numero: 10000000 };
