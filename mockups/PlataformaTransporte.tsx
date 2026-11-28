import { useEffect, useRef, useState } from 'react';
import {
  ArrowRight, ArrowUpRight, Bus, CheckCircle2, CreditCard, GraduationCap, History, Landmark,
  Loader2, Lock, PlusCircle, ShieldCheck, Smartphone, TrainFront, Wallet, type LucideIcon,
} from 'lucide-react';

/* Prototipo con datos de ejemplo. Los montos se manejan en centavos para evitar errores de redondeo. */

type Vista = 'panel' | 'recarga' | 'historial';
type Filtro = 'todos' | 'recargas' | 'pasajes';

interface Tarjeta {
  id: number;
  alias: string;
  numero: string;
  saldo: number;
  estado: 'ACTIVA' | 'BLOQUEADA';
  descuento: number; // porcentaje vigente
  beneficio?: string;
}

interface MetodoPago {
  id: number;
  nombre: string;
  referencia: string; // solo los últimos 4 dígitos del token
  icono: LucideIcon;
}

type Movimiento = {
  id: string;
  tarjetaId: number;
  fecha: Date;
  saldoResultante: number;
  monto: number;
} & (
  | { tipo: 'recarga'; metodo: string }
  | {
      tipo: 'pasaje';
      medio: 'Metro' | 'Metrobus';
      lugar: string;
      tarifaBase: number;
      descuento: number;
      beneficio?: string;
    }
);

const TARJETAS: Tarjeta[] = [
  { id: 1, alias: 'Mi tarjeta', numero: '3849 5612 9473 1028', saldo: 4550, estado: 'ACTIVA', descuento: 30, beneficio: 'Descuento estudiantil' },
  { id: 2, alias: 'Tarjeta de respaldo', numero: '2541 7890 1234 5678', saldo: 315, estado: 'ACTIVA', descuento: 0 },
  { id: 3, alias: 'Tarjeta anterior', numero: '1170 4432 8805 9921', saldo: 820, estado: 'BLOQUEADA', descuento: 0 },
];

const METODOS: MetodoPago[] = [
  { id: 1, nombre: 'Visa', referencia: '4821', icono: CreditCard },
  { id: 2, nombre: 'Yappy', referencia: '5567', icono: Smartphone },
  { id: 3, nombre: 'Cuenta ACH', referencia: '0394', icono: Landmark },
];

const MONTOS_RAPIDOS = [5, 10, 20, 50];
const MINIMO = 100;
const MAXIMO = 10000;

/* Historial inicial, del más reciente al más antiguo. El saldo resultante se calcula hacia atrás
   desde el saldo actual de cada tarjeta, así siempre cuadra. */
type Semilla =
  | [tarjetaId: number, fecha: string, recarga: number, metodo: string]
  | [tarjetaId: number, fecha: string, medio: 'Metro' | 'Metrobus', lugar: string, tarifaBase: number];

const SEMILLAS: Semilla[] = [
  [1, '2026-11-27T18:45', 'Metro', 'Estación Albrook', 35],
  [1, '2026-11-27T07:10', 'Metrobus', 'Ruta C640 · Vía España', 25],
  [1, '2026-11-26T12:02', 2000, 'Visa •••• 4821'],
  [2, '2026-11-25T17:30', 'Metro', 'Estación San Miguelito', 35],
  [1, '2026-11-25T17:15', 'Metro', 'Estación Iglesia del Carmen', 35],
  [1, '2026-11-24T06:55', 'Metrobus', 'Ruta M501 · Corredor Norte', 25],
  [2, '2026-11-22T09:12', 'Metrobus', 'Ruta T485 · Tumba Muerto', 25],
  [1, '2026-11-20T14:20', 1500, 'Yappy •••• 5567'],
  [2, '2026-11-18T08:00', 500, 'Yappy •••• 5567'],
  [3, '2026-10-03T19:05', 'Metro', 'Estación 5 de Mayo', 35],
];

const calcularDescuento = (base: number, porcentaje: number) => Math.round((base * porcentaje) / 100);

function crearHistorial(): Movimiento[] {
  const saldos = new Map(TARJETAS.map((t) => [t.id, t.saldo]));
  return SEMILLAS.map((s, i) => {
    const tarjeta = TARJETAS.find((t) => t.id === s[0])!;
    const saldoResultante = saldos.get(tarjeta.id)!;
    const comun = { id: `m${i}`, tarjetaId: tarjeta.id, fecha: new Date(s[1]), saldoResultante };
    if (typeof s[2] === 'number') {
      saldos.set(tarjeta.id, saldoResultante - s[2]);
      return { ...comun, tipo: 'recarga', monto: s[2], metodo: s[3] };
    }
    const [, , medio, lugar, tarifaBase] = s as Extract<Semilla, { length: 5 }>;
    const descuento = calcularDescuento(tarifaBase, tarjeta.descuento);
    saldos.set(tarjeta.id, saldoResultante + tarifaBase - descuento);
    return {
      ...comun, tipo: 'pasaje', medio, lugar, tarifaBase, descuento,
      beneficio: tarjeta.beneficio, monto: tarifaBase - descuento,
    };
  });
}

const dinero = (centavos: number) =>
  `$${(centavos / 100).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;
const fechaCorta = (f: Date) =>
  f.toLocaleString('es-PA', { day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' });
const ultimos4 = (t: Tarjeta) => t.numero.slice(-4);

const FOCO = 'focus:outline-none focus-visible:ring-2 focus-visible:ring-teal-500 focus-visible:ring-offset-2';
const PANEL = 'rounded-2xl bg-white p-4 shadow-sm ring-1 ring-slate-200 sm:p-5';

const NAV: { vista: Vista; texto: string; titulo: string; icono: LucideIcon }[] = [
  { vista: 'panel', texto: 'Mi tarjeta', titulo: 'Mi Tarjeta', icono: Wallet },
  { vista: 'recarga', texto: 'Recargar', titulo: 'Recarga en Línea', icono: PlusCircle },
  { vista: 'historial', texto: 'Historial', titulo: 'Historial de Transacciones', icono: History },
];

interface Comprobante {
  referencia: string;
  tarjeta: string;
  metodo: string;
  monto: number;
  saldoAnterior: number;
  saldoNuevo: number;
}

export default function PlataformaTransporte() {
  const [vista, setVista] = useState<Vista>('panel');
  const [tarjetas, setTarjetas] = useState(TARJETAS);
  const [movimientos, setMovimientos] = useState(crearHistorial);
  const [seleccionId, setSeleccionId] = useState(1);
  const [filtro, setFiltro] = useState<Filtro>('todos');
  const [montoTexto, setMontoTexto] = useState('10.00');
  const [metodoId, setMetodoId] = useState(1);
  const [procesando, setProcesando] = useState(false);
  const [comprobante, setComprobante] = useState<Comprobante | null>(null);
  const temporizador = useRef<number>();
  useEffect(() => () => window.clearTimeout(temporizador.current), []);

  const tarjeta = tarjetas.find((t) => t.id === seleccionId)!;
  const activa = tarjeta.estado === 'ACTIVA';
  const propios = movimientos.filter((m) => m.tarjetaId === tarjeta.id);

  const monto = Math.round(Number(montoTexto || 0) * 100);
  const montoValido = monto >= MINIMO && monto <= MAXIMO;

  const ir = (destino: Vista) => {
    if (destino !== vista) setComprobante(null);
    setVista(destino);
    window.scrollTo({ top: 0 });
  };

  const elegirTarjeta = (id: number) => {
    setSeleccionId(id);
    setComprobante(null);
  };

  const confirmarRecarga = () => {
    if (!activa || !montoValido || procesando) return;
    const metodo = METODOS.find((m) => m.id === metodoId)!;
    const etiqueta = `${metodo.nombre} •••• ${metodo.referencia}`;
    setProcesando(true);
    // Simula la respuesta de recargas-service.
    temporizador.current = window.setTimeout(() => {
      const referencia = `REC-${Date.now()}`;
      const saldoNuevo = tarjeta.saldo + monto;
      setTarjetas((lista) => lista.map((t) => (t.id === tarjeta.id ? { ...t, saldo: saldoNuevo } : t)));
      setMovimientos((lista) => [
        { id: referencia, tipo: 'recarga', tarjetaId: tarjeta.id, fecha: new Date(), monto, metodo: etiqueta, saldoResultante: saldoNuevo },
        ...lista,
      ]);
      setComprobante({
        referencia, monto, saldoNuevo, saldoAnterior: tarjeta.saldo, metodo: etiqueta,
        tarjeta: `${tarjeta.alias} •••• ${ultimos4(tarjeta)}`,
      });
      setProcesando(false);
    }, 1400);
  };

  const selector = (
    <fieldset disabled={procesando} className="min-w-0">
      <legend className="mb-2 text-sm font-semibold text-slate-700">Tarjeta</legend>
      <div className="flex gap-2 overflow-x-auto p-1 sm:grid sm:grid-cols-3">
        {tarjetas.map((t) => {
          // En la pantalla de recarga solo se pueden elegir tarjetas activas.
          const bloqueada = vista === 'recarga' && t.estado !== 'ACTIVA';
          return (
            <label key={t.id} className={`relative w-52 shrink-0 sm:w-auto ${bloqueada ? 'cursor-not-allowed' : 'cursor-pointer'}`}>
              <input
                type="radio" name="tarjeta" className="peer sr-only"
                checked={t.id === seleccionId} disabled={bloqueada} onChange={() => elegirTarjeta(t.id)}
              />
              <span className="flex h-full flex-col rounded-xl border-2 border-slate-200 bg-white p-3 peer-checked:border-teal-600 peer-checked:bg-teal-50 peer-focus-visible:ring-2 peer-focus-visible:ring-teal-500 peer-focus-visible:ring-offset-2 peer-disabled:bg-slate-100 peer-disabled:opacity-60">
                <span className="flex items-center justify-between gap-2 text-sm font-semibold">
                  {t.alias}
                  <Estado estado={t.estado} />
                </span>
                <span className="mt-1 text-xs text-slate-600">•••• {ultimos4(t)}</span>
                <span className="text-lg font-bold tabular-nums">{dinero(t.saldo)}</span>
                {bloqueada && <span className="text-xs text-rose-700">No admite recargas</span>}
              </span>
            </label>
          );
        })}
      </div>
    </fieldset>
  );

  return (
    <div className="min-h-screen bg-sky-50 text-slate-800 md:flex">
      <nav
        aria-label="Principal"
        className="fixed inset-x-0 bottom-0 z-10 border-t border-slate-200 bg-white md:sticky md:top-0 md:h-screen md:w-60 md:shrink-0 md:border-r md:border-t-0 md:bg-sky-950 md:p-4"
      >
        <div className="mb-8 hidden items-center gap-2 text-white md:flex">
          <TrainFront aria-hidden className="h-7 w-7 text-teal-300" />
          <span className="font-bold leading-tight">Transporte Público<br /><span className="text-xs font-normal text-sky-200">Metro y Metrobus · Panamá</span></span>
        </div>
        <ul className="flex md:flex-col md:gap-1">
          {NAV.map(({ vista: v, texto, icono: Icono }) => (
            <li key={v} className="flex-1 md:flex-none">
              <button
                type="button" onClick={() => ir(v)} aria-current={vista === v ? 'page' : undefined}
                className={`flex w-full flex-col items-center gap-1 py-2 text-xs font-medium md:flex-row md:gap-3 md:rounded-lg md:px-3 md:py-3 md:text-sm ${FOCO} ${
                  vista === v ? 'text-teal-700 md:bg-teal-600 md:text-white' : 'text-slate-500 md:text-sky-100 md:hover:bg-white/10'
                }`}
              >
                <Icono aria-hidden className="h-5 w-5" />
                {texto}
              </button>
            </li>
          ))}
        </ul>
      </nav>

      <main className="mx-auto w-full max-w-4xl space-y-6 px-4 pb-24 pt-5 md:px-8 md:pb-10 md:pt-8">
        <header className="flex items-center justify-between gap-3">
          <h1 className="text-2xl font-bold text-sky-950">{NAV.find((n) => n.vista === vista)!.titulo}</h1>
          <span className="rounded-full bg-amber-100 px-3 py-1 text-xs font-medium text-amber-900">Prototipo</span>
        </header>

        {vista === 'panel' && (
          <>
            {selector}
            <div className="grid gap-6 lg:grid-cols-2 lg:items-start">
              <div className="space-y-4">
                <section
                  aria-label={`Tarjeta ${tarjeta.alias}`}
                  className={`relative overflow-hidden rounded-2xl bg-gradient-to-br p-5 text-white shadow-lg ${
                    activa ? 'from-sky-800 to-teal-600' : 'from-slate-700 to-slate-500'
                  }`}
                >
                  <div aria-hidden className="absolute -right-12 -top-16 h-52 w-52 rounded-full bg-white/10" />
                  <div className="flex justify-between gap-2 border-b border-white/40 pb-2 text-[11px] font-semibold uppercase tracking-wide">
                    <span>Tarjeta de transporte público</span><span>Panamá</span>
                  </div>
                  <p className="mt-8 font-mono text-xl tracking-wider sm:text-2xl">{tarjeta.numero}</p>
                  <div className="mt-6 flex flex-wrap items-end justify-between gap-3">
                    <div aria-live="polite">
                      <p className="text-xs uppercase tracking-wide text-sky-100">Saldo disponible</p>
                      <p className="text-4xl font-bold tabular-nums">{dinero(tarjeta.saldo)} <span className="text-base font-medium">USD</span></p>
                    </div>
                    {activa ? (
                      tarjeta.beneficio && (
                        <p className="flex items-center gap-2 rounded-lg bg-teal-900/70 px-3 py-2 text-xs font-semibold uppercase">
                          <GraduationCap aria-hidden className="h-5 w-5" />
                          {tarjeta.beneficio} · {tarjeta.descuento}%
                        </p>
                      )
                    ) : (
                      <p className="flex items-center gap-2 rounded-lg bg-rose-700 px-3 py-2 text-xs font-semibold uppercase">
                        <Lock aria-hidden className="h-4 w-4" /> Bloqueada
                      </p>
                    )}
                  </div>
                </section>

                <p className="text-sm text-slate-600">
                  {!activa
                    ? 'Esta tarjeta está bloqueada: no puede recibir recargas ni pagar pasajes.'
                    : tarjeta.descuento
                      ? `${tarjeta.beneficio} vigente: pagas ${tarjeta.descuento}% menos en cada pasaje.`
                      : 'Sin descuento vigente: pagas la tarifa completa.'}
                </p>
              </div>

              <div className="space-y-6">
                <section>
                  <h2 className="mb-2 font-semibold">Acciones rápidas</h2>
                  <div className="grid grid-cols-2 gap-3">
                    <button type="button" disabled={!activa} onClick={() => ir('recarga')}
                      className={`flex items-center gap-3 rounded-xl bg-sky-700 p-4 text-left text-sm font-semibold text-white shadow hover:bg-sky-800 disabled:cursor-not-allowed disabled:bg-slate-300 disabled:text-slate-600 ${FOCO}`}>
                      <PlusCircle aria-hidden className="h-6 w-6 shrink-0" /> Recargar en línea
                    </button>
                    <button type="button" onClick={() => ir('historial')}
                      className={`flex items-center gap-3 rounded-xl bg-teal-700 p-4 text-left text-sm font-semibold text-white shadow hover:bg-teal-800 ${FOCO}`}>
                      <History aria-hidden className="h-6 w-6 shrink-0" /> Historial de transacciones
                    </button>
                  </div>
                </section>

                <section>
                  <div className="mb-2 flex items-center justify-between">
                    <h2 className="font-semibold">Movimientos recientes</h2>
                    <button type="button" onClick={() => { setFiltro('todos'); ir('historial'); }}
                      className={`flex items-center gap-1 rounded text-sm font-medium text-teal-700 hover:underline ${FOCO}`}>
                      Ver todos <ArrowRight aria-hidden className="h-4 w-4" />
                    </button>
                  </div>
                  <ListaMovimientos movimientos={propios.slice(0, 3)} />
                </section>
              </div>
            </div>
          </>
        )}

        {vista === 'recarga' &&
          (comprobante ? (
            <section role="status" className={`${PANEL} mx-auto max-w-md text-center`}>
              <CheckCircle2 aria-hidden className="mx-auto h-14 w-14 text-emerald-600" />
              <h2 className="mt-2 text-xl font-bold">Recarga aprobada</h2>
              <p className="text-3xl font-bold tabular-nums text-emerald-700">+{dinero(comprobante.monto)}</p>
              <dl className="mt-4 divide-y divide-slate-100 text-left text-sm">
                <Dato nombre="Referencia" valor={comprobante.referencia} />
                <Dato nombre="Tarjeta" valor={comprobante.tarjeta} />
                <Dato nombre="Método de pago" valor={comprobante.metodo} />
                <Dato nombre="Saldo anterior" valor={dinero(comprobante.saldoAnterior)} />
                <Dato nombre="Saldo nuevo" valor={dinero(comprobante.saldoNuevo)} />
              </dl>
              <div className="mt-5 grid gap-2 sm:grid-cols-2">
                <button type="button" onClick={() => { setFiltro('todos'); ir('historial'); }}
                  className={`rounded-xl bg-teal-700 py-3 font-semibold text-white hover:bg-teal-800 ${FOCO}`}>
                  Ver en historial
                </button>
                <button type="button" onClick={() => setComprobante(null)}
                  className={`rounded-xl border-2 border-teal-700 py-3 font-semibold text-teal-800 hover:bg-teal-50 ${FOCO}`}>
                  Nueva recarga
                </button>
              </div>
            </section>
          ) : (
            <form className="space-y-5" onSubmit={(e) => { e.preventDefault(); confirmarRecarga(); }}>
              {selector}
              {!activa && (
                <p role="alert" className="flex gap-2 rounded-xl bg-rose-50 p-3 text-sm text-rose-800">
                  <Lock aria-hidden className="h-5 w-5 shrink-0" />
                  La tarjeta •••• {ultimos4(tarjeta)} está bloqueada. Elige una tarjeta activa para continuar.
                </p>
              )}
              <div className="grid gap-5 lg:grid-cols-2 lg:items-start">
                <fieldset disabled={procesando} className="space-y-5">
                  <div className={PANEL}>
                    <h2 className="mb-3 font-semibold">Monto</h2>
                    <div className="grid grid-cols-4 gap-2">
                      {MONTOS_RAPIDOS.map((v) => (
                        <button key={v} type="button" aria-pressed={monto === v * 100} onClick={() => setMontoTexto(v.toFixed(2))}
                          className={`rounded-xl border-2 border-teal-700 py-2 font-semibold ${FOCO} ${
                            monto === v * 100 ? 'bg-teal-700 text-white' : 'text-teal-800 hover:bg-teal-50'
                          }`}>
                          ${v}
                        </button>
                      ))}
                    </div>
                    <label htmlFor="monto" className="mt-4 block text-sm font-medium">Otro monto (USD)</label>
                    <div className="flex items-center border-b-2 border-teal-700 focus-within:border-sky-600">
                      <span aria-hidden className="text-xl text-teal-700">$</span>
                      <input
                        id="monto" inputMode="decimal" autoComplete="off" placeholder="0.00" value={montoTexto}
                        aria-invalid={!montoValido} aria-describedby="ayuda-monto"
                        onChange={(e) => {
                          const v = e.target.value.replace(',', '.');
                          if (/^\d{0,3}(\.\d{0,2})?$/.test(v)) setMontoTexto(v);
                        }}
                        onBlur={() => monto && setMontoTexto((monto / 100).toFixed(2))}
                        className="w-full bg-transparent px-2 py-2 text-xl tabular-nums outline-none"
                      />
                    </div>
                    <p id="ayuda-monto" className={`mt-1 text-xs ${montoValido ? 'text-slate-500' : 'font-medium text-rose-700'}`}>
                      Entre {dinero(MINIMO)} y {dinero(MAXIMO)} por recarga.
                    </p>
                  </div>

                  <fieldset className={PANEL}>
                    <legend className="float-left mb-3 w-full font-semibold">Método de pago</legend>
                    <div className="clear-both space-y-2">
                      {METODOS.map(({ id, nombre, referencia, icono: Icono }) => (
                        <label key={id} className="block cursor-pointer">
                          <input type="radio" name="metodo" className="peer sr-only" checked={metodoId === id} onChange={() => setMetodoId(id)} />
                          <span className="flex items-center gap-3 rounded-xl border-2 border-slate-200 p-3 text-sm peer-checked:border-teal-600 peer-checked:bg-teal-50 peer-focus-visible:ring-2 peer-focus-visible:ring-teal-500 peer-focus-visible:ring-offset-2">
                            <Icono aria-hidden className="h-6 w-6 text-sky-800" />
                            <span className="font-medium">{nombre}</span>
                            <span className="ml-auto text-slate-600">terminada en {referencia}</span>
                          </span>
                        </label>
                      ))}
                    </div>
                    <p className="mt-3 flex items-center gap-2 text-xs text-slate-500">
                      <ShieldCheck aria-hidden className="h-4 w-4 shrink-0" />
                      Método guardado como token. No pedimos números completos ni códigos de seguridad.
                    </p>
                  </fieldset>
                </fieldset>

                <section className={PANEL}>
                  <h2 className="mb-2 font-semibold">Detalle de recarga</h2>
                  <dl className="divide-y divide-slate-100 text-sm">
                    <Dato nombre="Monto" valor={dinero(monto)} />
                    <Dato nombre="Comisión" valor={dinero(0)} />
                    <Dato nombre="Total a pagar" valor={dinero(monto)} />
                    <Dato nombre="Saldo después de recargar" valor={activa ? dinero(tarjeta.saldo + monto) : '—'} />
                  </dl>
                  <button type="submit" disabled={!activa || !montoValido || procesando}
                    className={`mt-4 flex w-full items-center justify-center gap-2 rounded-xl bg-teal-700 py-3.5 font-semibold text-white shadow hover:bg-teal-800 disabled:cursor-not-allowed disabled:bg-slate-300 disabled:text-slate-600 ${FOCO}`}>
                    {procesando ? (
                      <><Loader2 aria-hidden className="h-5 w-5 animate-spin" /> Procesando…</>
                    ) : (
                      `Confirmar recarga${montoValido ? ` de ${dinero(monto)}` : ''}`
                    )}
                  </button>
                </section>
              </div>
            </form>
          ))}

        {vista === 'historial' && (
          <>
            {selector}
            <div role="group" aria-label="Filtrar movimientos" className="flex rounded-full bg-white p-1 ring-1 ring-slate-200">
              {([['todos', 'Todos'], ['recargas', 'Recargas'], ['pasajes', 'Pagos de pasaje']] as const).map(([valor, texto]) => (
                <button key={valor} type="button" aria-pressed={filtro === valor} onClick={() => setFiltro(valor)}
                  className={`flex-1 rounded-full px-2 py-2 text-sm font-medium ${FOCO} ${
                    filtro === valor ? 'bg-teal-700 text-white' : 'text-slate-600 hover:bg-slate-100'
                  }`}>
                  {texto}
                </button>
              ))}
            </div>
            <ListaMovimientos
              detallado
              movimientos={propios.filter((m) => filtro === 'todos' || m.tipo === (filtro === 'recargas' ? 'recarga' : 'pasaje'))}
            />
          </>
        )}
      </main>
    </div>
  );
}

function Estado({ estado }: { estado: Tarjeta['estado'] }) {
  return (
    <span className={`rounded-full px-2 py-0.5 text-[10px] font-bold uppercase ${
      estado === 'ACTIVA' ? 'bg-emerald-100 text-emerald-800' : 'bg-rose-100 text-rose-800'
    }`}>
      {estado}
    </span>
  );
}

function Dato({ nombre, valor }: { nombre: string; valor: string }) {
  return (
    <div className="flex justify-between gap-4 py-2">
      <dt className="text-slate-500">{nombre}</dt>
      <dd className="break-all text-right font-semibold tabular-nums">{valor}</dd>
    </div>
  );
}

function ListaMovimientos({ movimientos, detallado = false }: { movimientos: Movimiento[]; detallado?: boolean }) {
  if (!movimientos.length) {
    return <p className={`${PANEL} text-center text-sm text-slate-500`}>No hay movimientos para mostrar.</p>;
  }
  return (
    <ul className="space-y-3">
      {movimientos.map((m) => {
        const recarga = m.tipo === 'recarga';
        const Icono = m.tipo === 'recarga' ? ArrowUpRight : m.medio === 'Metro' ? TrainFront : Bus;
        return (
          <li key={m.id} className={`flex gap-3 rounded-2xl border-l-4 bg-white p-4 shadow-sm ${recarga ? 'border-emerald-500' : 'border-rose-400'}`}>
            <span className={`flex h-10 w-10 shrink-0 items-center justify-center rounded-full ${recarga ? 'bg-emerald-100 text-emerald-700' : 'bg-sky-100 text-sky-800'}`}>
              <Icono aria-hidden className="h-5 w-5" />
            </span>
            <div className="min-w-0 flex-1">
              <div className="flex items-start justify-between gap-2">
                <div>
                  <p className="text-sm font-semibold">{m.tipo === 'recarga' ? 'Recarga en línea' : `Pasaje · ${m.medio}`}</p>
                  <p className="text-xs text-slate-500">{fechaCorta(m.fecha)}</p>
                </div>
                <div className="text-right">
                  <p className={`font-bold tabular-nums ${recarga ? 'text-emerald-700' : 'text-rose-700'}`}>
                    {recarga ? '+' : '−'}{dinero(m.monto)}
                  </p>
                  <p className="text-[11px] font-medium uppercase text-slate-500">{recarga ? 'Acreditación' : 'Débito'}</p>
                </div>
              </div>
              {detallado && (
                <dl className="mt-2 border-t border-slate-100 pt-1 text-xs">
                  {m.tipo === 'recarga' ? (
                    <Dato nombre="Método" valor={m.metodo} />
                  ) : (
                    <>
                      <Dato nombre={m.medio === 'Metro' ? 'Estación' : 'Ruta'} valor={m.lugar.replace(/^(Estación|Ruta) /, '')} />
                      <Dato nombre="Tarifa base" valor={dinero(m.tarifaBase)} />
                      <Dato nombre={m.descuento ? m.beneficio ?? 'Descuento' : 'Descuento'} valor={m.descuento ? `−${dinero(m.descuento)}` : dinero(0)} />
                      <Dato nombre="Monto cobrado" valor={dinero(m.monto)} />
                    </>
                  )}
                  <Dato nombre="Saldo resultante" valor={dinero(m.saldoResultante)} />
                </dl>
              )}
              {!detallado && m.tipo === 'pasaje' && <p className="mt-1 text-xs text-slate-600">{m.lugar}</p>}
            </div>
          </li>
        );
      })}
    </ul>
  );
}
