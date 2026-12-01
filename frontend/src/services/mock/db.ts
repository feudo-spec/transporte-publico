/** Base de datos simulada en memoria. Todo es ficticio y se reinicia al recargar la página. */
import type {
  Beneficio, GrupoFamiliar, MedioTransporte, MetodoPago, SolicitudBeneficio, Tarjeta, Transaccion, Usuario, UUID,
} from '../../types';
import { calcularDescuento } from '../../utils/dinero';

export const CUENTAS_DEMO = [
  { etiqueta: 'Usuario titular', correo: 'ana@correo.pa', password: 'Demo2026*' },
  { etiqueta: 'Administrador', correo: 'admin@correo.pa', password: 'Demo2026*' },
];

/** UUID fijos para los datos de ejemplo; el primer dígito distingue la entidad. */
const ENTIDAD = { usuario: 0, tarjeta: 1, metodo: 2, transaccion: 3, beneficio: 4, solicitud: 5, grupo: 6 } as const;
const uid = (entidad: keyof typeof ENTIDAD, n: number) =>
  `${ENTIDAD[entidad]}0000000-0000-4000-8000-${String(n).padStart(12, '0')}`;

const ANA = uid('usuario', 1);
const LUIS = uid('usuario', 2);
const SOFIA = uid('usuario', 3);
const MARIO = uid('usuario', 4);

/** Fecha relativa a hoy, para que los datos de ejemplo siempre sean recientes. */
function hace(dias: number, hora = 12, minuto = 0) {
  const d = new Date();
  d.setDate(d.getDate() - dias);
  d.setHours(hora, minuto, 0, 0);
  if (d.getTime() > Date.now()) d.setTime(Date.now());
  return d.toISOString();
}

function usuario(
  idUsuario: UUID, nombres: string, apellidos: string, cedula: string, correo: string,
  fechaNacimiento: string, extra: Partial<Usuario> = {},
): Usuario & { password: string } {
  return {
    idUsuario, nombres, apellidos, cedula, correo, fechaNacimiento, telefono: '6000-0000',
    roles: ['USUARIO'], activo: true, creadoEn: hace(200), password: 'Demo2026*', ...extra,
  };
}

const usuarios = [
  usuario(ANA, 'Ana', 'Pérez', '8-123-456', 'ana@correo.pa', '2001-04-12', { telefono: '6123-4567' }),
  usuario(LUIS, 'Luis', 'Pérez', '8-1010-2020', 'luis@correo.pa', '2012-08-03'),
  usuario(SOFIA, 'Sofía', 'Pérez', '8-1111-2222', 'sofia@correo.pa', '2014-01-25'),
  usuario(MARIO, 'Mario', 'Gómez', '4-777-888', 'mario@correo.pa', '1958-11-09'),
  usuario(uid('usuario', 5), 'Rosa', 'Castillo', '2-345-678', 'rosa@correo.pa', '1990-06-30', { activo: false }),
  usuario(uid('usuario', 6), 'Admin', 'Demo', '8-000-001', 'admin@correo.pa', '1985-01-01', { roles: ['ADMINISTRADOR'] }),
];

const tarjeta = (
  id: UUID, usuarioId: UUID, numeroTarjeta: string, saldo: number,
  porcentajeDescuento = 0, alias?: string, estado: Tarjeta['estado'] = 'ACTIVA',
): Tarjeta => ({ id, usuarioId, numeroTarjeta, saldo, porcentajeDescuento, alias, estado });

const tarjetas: Tarjeta[] = [
  tarjeta(uid('tarjeta', 1), ANA, '3849561294731028', 4550, 30, 'Mi tarjeta'),
  tarjeta(uid('tarjeta', 2), ANA, '2541789012345678', 315, 30, 'Respaldo'),
  tarjeta(uid('tarjeta', 3), ANA, '1170443288059921', 820, 30, 'Anterior', 'BLOQUEADA'),
  tarjeta(uid('tarjeta', 4), LUIS, '5201334477889012', 1260, 0, 'Escolar'),
  tarjeta(uid('tarjeta', 5), SOFIA, '6102998877663344', 480),
  tarjeta(uid('tarjeta', 6), MARIO, '7733112200994455', 900),
];

const metodosPago: MetodoPago[] = (
  [[1, 'VISA', 'Visa personal', '4821'], [2, 'YAPPY', 'Mi Yappy', '5567'], [3, 'ACH', 'Cuenta de ahorros', '0394']] as const
).map(([id, tipo, alias, ultimos]) => ({
  id: uid('metodo', id), tipo, alias, usuarioId: ANA, referencia: `tok_demo_${ultimos}`, activo: true, fechaCreacion: hace(90),
}));

type Semilla =
  | [dias: number, hora: number, recarga: number, metodo: string]
  | [dias: number, hora: number, medio: MedioTransporte, lugar: string, tarifaBase: number];

let totalMovimientos = 0;

/** Eventos del más reciente al más antiguo; el saldo resultante se calcula hacia atrás. */
function historial(tarjetaId: UUID, semillas: Semilla[]): Transaccion[] {
  const t = tarjetas.find((x) => x.id === tarjetaId)!;
  let saldo = t.saldo;
  return semillas.map((s, i) => {
    const n = ++totalMovimientos;
    const comun = { id: uid('transaccion', n), tarjetaId, fecha: hace(s[0], s[1], (i * 13) % 60), saldoResultante: saldo };
    if (s.length === 4) {
      saldo -= s[2];
      return { ...comun, tipo: 'RECARGA', monto: s[2], metodoPago: s[3], referenciaPago: `REC-DEMO-${n}` };
    }
    const [, , medio, lugar, tarifaBase] = s;
    const descuentoAplicado = calcularDescuento(tarifaBase, t.porcentajeDescuento);
    const monto = tarifaBase - descuentoAplicado;
    saldo += monto;
    return { ...comun, tipo: 'PAGO_PASAJE', medio, lugar, tarifaBase, descuentoAplicado, monto };
  });
}

const transacciones: Transaccion[] = [
  ...historial(uid('tarjeta', 1), [
    [1, 18, 'METRO', 'Albrook', 35],
    [1, 7, 'METROBUS', 'C640 · Vía España', 25],
    [2, 12, 2000, 'Visa •••• 4821'],
    [3, 17, 'METRO', 'Iglesia del Carmen', 35],
    [4, 6, 'METROBUS', 'M501 · Corredor Norte', 25],
    [8, 14, 1500, 'Yappy •••• 5567'],
    [19, 8, 'METRO', 'San Miguelito', 35],
    [33, 19, 'METRO', '5 de Mayo', 35],
    [41, 9, 1000, 'Visa •••• 4821'],
  ]),
  ...historial(uid('tarjeta', 2), [[3, 17, 'METRO', 'San Miguelito', 35], [10, 9, 'METROBUS', 'T485 · Tumba Muerto', 25], [12, 8, 500, 'Yappy •••• 5567']]),
  ...historial(uid('tarjeta', 3), [[55, 19, 'METRO', '5 de Mayo', 35]]),
  ...historial(uid('tarjeta', 4), [[0, 6, 'METRO', 'Los Andes', 35], [0, 5, 1000, 'Visa •••• 4821'], [2, 13, 'METROBUS', 'K470 · Transístmica', 25]]),
  ...historial(uid('tarjeta', 5), [[5, 7, 'METRO', 'Pan de Azúcar', 35]]),
  ...historial(uid('tarjeta', 6), [[2, 10, 'METROBUS', 'C640 · Vía España', 25]]),
];

const beneficios: Beneficio[] = [
  {
    id: uid('beneficio', 1), nombre: 'Descuento estudiantil', porcentajeDescuento: 30, vigenciaMeses: 12,
    descripcion: 'Para estudiantes de centros educativos públicos o particulares.',
    requisitos: ['Constancia de matrícula del periodo vigente', 'Cédula o carné juvenil'],
  },
  {
    id: uid('beneficio', 2), nombre: 'Jubilados y tercera edad', porcentajeDescuento: 50, vigenciaMeses: 24,
    descripcion: 'Para personas jubiladas, pensionadas o de la tercera edad.',
    requisitos: ['Cédula vigente', 'Carné de jubilado o resolución de pensión'],
  },
  {
    id: uid('beneficio', 3), nombre: 'Personas con discapacidad', porcentajeDescuento: 40, vigenciaMeses: 36,
    descripcion: 'Para personas con certificación de discapacidad.',
    requisitos: ['Certificación oficial de discapacidad', 'Cédula vigente'],
  },
];

const enUnAno = new Date(Date.now() + 300 * 86_400_000).toISOString();

const solicitudes: SolicitudBeneficio[] = [
  {
    id: uid('solicitud', 1), beneficioId: uid('beneficio', 1), usuarioId: ANA, estado: 'APROBADO', fechaSolicitud: hace(70), fechaResolucion: hace(65),
    vigenteHasta: enUnAno, documento: { nombre: 'matricula-ana.pdf', tamanoBytes: 245_000 },
  },
  {
    id: uid('solicitud', 2), beneficioId: uid('beneficio', 3), usuarioId: ANA, estado: 'RECHAZADO', fechaSolicitud: hace(120), fechaResolucion: hace(115),
    motivoRechazo: 'El documento adjunto no es legible.', documento: { nombre: 'certificacion.jpg', tamanoBytes: 812_000 },
  },
  {
    id: uid('solicitud', 3), beneficioId: uid('beneficio', 2), usuarioId: MARIO, estado: 'PENDIENTE', fechaSolicitud: hace(3),
    documento: { nombre: 'carne-jubilado.pdf', tamanoBytes: 390_000 },
  },
  {
    id: uid('solicitud', 4), beneficioId: uid('beneficio', 1), usuarioId: LUIS, estado: 'PENDIENTE', fechaSolicitud: hace(1),
    documento: { nombre: 'constancia-luis.pdf', tamanoBytes: 158_000 },
  },
];

/** `recargadoEsteMes` y los datos personales del miembro se calculan al consultar. */
export interface GrupoDb extends Omit<GrupoFamiliar, 'miembros'> {
  miembros: Pick<GrupoFamiliar['miembros'][number], 'usuarioId' | 'parentesco' | 'limiteMensualRecarga'>[];
}

const grupos: GrupoDb[] = [
  { id: uid('grupo', 1), nombre: 'Familia Pérez', titularId: ANA, miembros: [{ usuarioId: LUIS, parentesco: 'HIJO', limiteMensualRecarga: 3000 }] },
];

export const db = { usuarios, tarjetas, metodosPago, transacciones, beneficios, solicitudes, grupos, sesion: null as string | null };
