import { CheckCircle2, Plus, ShieldCheck } from 'lucide-react';
import { useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import { SelectorTarjeta } from '../../components/tarjetas/SelectorTarjeta';
import { etiquetaTarjeta } from '../../components/tarjetas/utilidades';
import { Boton } from '../../components/ui/Boton';
import { Alerta, Cargar, Vacio } from '../../components/ui/Estados';
import { Confirmacion } from '../../components/ui/Modal';
import { Dato, Pagina, Panel } from '../../components/ui/Presentacion';
import { useConsulta } from '../../hooks/useConsulta';
import { useEnvio } from '../../hooks/useEnvio';
import { api } from '../../services';
import { centavosATexto, formatoDinero, LIMITE_RECARGA, textoACentavos } from '../../utils/dinero';
import { AgregarMetodoModal } from './AgregarMetodoModal';
import { TIPOS_METODO } from './metodos';

const MONTOS_RAPIDOS = [500, 1000, 2000, 5000];

type Resultado = Awaited<ReturnType<typeof api.recargas.recargar>> & { tarjeta: string; metodo: string; propia: boolean };

export function RecargaPage() {
  const consulta = useConsulta(async () => {
    const [destinos, metodos] = await Promise.all([api.recargas.destinos(), api.recargas.metodosPago()]);
    return { destinos, metodos };
  });
  const [parametros] = useSearchParams();
  const [tarjetaId, setTarjetaId] = useState(parametros.get('tarjeta') ?? undefined);
  const [metodoElegido, setMetodoElegido] = useState<string>();
  const [monto, setMonto] = useState('10.00');
  const [confirmando, setConfirmando] = useState(false);
  const [agregando, setAgregando] = useState(false);
  const [resultado, setResultado] = useState<Resultado | null>(null);
  const envio = useEnvio();

  if (resultado) {
    return (
      <Pagina titulo="Recarga en línea">
        <Panel className="mx-auto max-w-md text-center">
          <div role="status">
            <CheckCircle2 aria-hidden className="mx-auto h-14 w-14 text-emerald-600" />
            <h2 className="mt-2 text-xl font-bold">Recarga aprobada</h2>
            <p className="text-3xl font-bold text-emerald-700 tabular-nums">+{formatoDinero(resultado.recarga.monto)}</p>
          </div>
          <dl className="mt-4 divide-y divide-slate-100 text-left text-sm">
            <Dato nombre="Referencia" valor={resultado.recarga.referenciaPago} />
            <Dato nombre="Tarjeta" valor={resultado.tarjeta} />
            <Dato nombre="Método de pago" valor={resultado.metodo} />
            <Dato nombre="Saldo anterior" valor={formatoDinero(resultado.saldoAnterior)} />
            <Dato nombre="Saldo nuevo" valor={formatoDinero(resultado.saldoNuevo)} />
          </dl>
          <div className="mt-5 flex flex-col gap-2">
            <Link
              to={resultado.propia ? `/historial?tarjeta=${resultado.recarga.tarjetaId}` : '/familia'}
              className="rounded-xl bg-teal-700 py-3 text-sm font-semibold text-white hover:bg-teal-800"
            >
              {resultado.propia ? 'Ver en historial' : 'Ver cuenta familiar'}
            </Link>
            <Boton variante="secundario" onClick={() => { setResultado(null); consulta.recargar(); }}>Nueva recarga</Boton>
          </div>
        </Panel>
      </Pagina>
    );
  }

  return (
    <Pagina titulo="Recarga en línea" descripcion="Solo las tarjetas activas pueden recibir recargas.">
      <Cargar consulta={consulta}>
        {({ destinos, metodos }) => {
          const activas = destinos.filter((d) => d.tarjeta.estado === 'ACTIVA');
          const pedida = destinos.find((d) => d.tarjetaId === tarjetaId);
          const destino = pedida?.tarjeta.estado === 'ACTIVA' ? pedida : activas[0];
          if (!destino) {
            return <Vacio><p>No tienes tarjetas activas.</p><Link to="/" className="font-semibold text-teal-800 underline">Ir a mis tarjetas</Link></Vacio>;
          }
          const metodo = metodos.find((m) => m.id === metodoElegido) ?? metodos[0];
          const centavos = textoACentavos(monto) ?? 0;
          const disponible = destino.disponibleMensual;
          const errorMonto =
            centavos < LIMITE_RECARGA.minimo || centavos > LIMITE_RECARGA.maximo
              ? `El monto debe estar entre ${formatoDinero(LIMITE_RECARGA.minimo)} y ${formatoDinero(LIMITE_RECARGA.maximo)}.`
              : disponible !== undefined && centavos > disponible
                ? `Supera el límite familiar: quedan ${formatoDinero(disponible)} este mes.`
                : '';
          const etiquetaMetodo = metodo && `${TIPOS_METODO[metodo.tipo].nombre} •••• ${metodo.referencia.slice(-4)}`;
          const etiqueta = `${destino.dependiente ?? etiquetaTarjeta(destino.tarjeta)} •••• ${destino.tarjeta.numeroTarjeta.slice(-4)}`;
          const puedeRecargar = !!metodo && !errorMonto;

          return (
            <>
              {pedida && pedida.tarjeta.estado !== 'ACTIVA' && (
                <Alerta>La tarjeta •••• {pedida.tarjeta.numeroTarjeta.slice(-4)} está bloqueada. Seleccionamos otra activa.</Alerta>
              )}
              <form
                noValidate
                className="space-y-5"
                onSubmit={(e) => { e.preventDefault(); if (puedeRecargar) { envio.limpiar(); setConfirmando(true); } }}
              >
                <SelectorTarjeta
                  seleccion={destino.tarjetaId} alElegir={setTarjetaId}
                  opciones={destinos.map((d) => ({
                    tarjeta: d.tarjeta,
                    deshabilitada: d.tarjeta.estado !== 'ACTIVA',
                    nota: d.tarjeta.estado !== 'ACTIVA' ? 'No admite recargas' : d.dependiente && `Dependiente: ${d.dependiente}`,
                  }))}
                />
                <div className="grid gap-5 xl:grid-cols-2 xl:items-start">
                  <div className="space-y-5">
                    <Panel>
                      <h2 className="mb-3 font-semibold">Monto</h2>
                      <div className="grid grid-cols-4 gap-2">
                        {MONTOS_RAPIDOS.map((v) => (
                          <Boton
                            key={v} variante={centavos === v ? 'primario' : 'secundario'} aria-pressed={centavos === v}
                            onClick={() => setMonto(centavosATexto(v))}
                          >
                            ${v / 100}
                          </Boton>
                        ))}
                      </div>
                      <label htmlFor="monto" className="mt-4 block text-sm font-medium">Otro monto (USD)</label>
                      <div className="flex items-center border-b-2 border-teal-700">
                        <span aria-hidden className="text-xl text-teal-700">$</span>
                        <input
                          id="monto" inputMode="decimal" autoComplete="off" placeholder="0.00" value={monto}
                          aria-invalid={!!errorMonto} aria-describedby="nota-monto"
                          onChange={(e) => {
                            const v = e.target.value.replace(',', '.');
                            if (/^\d{0,3}(\.\d{0,2})?$/.test(v)) setMonto(v);
                          }}
                          onBlur={() => centavos && setMonto(centavosATexto(centavos))}
                          className="w-full min-w-0 bg-transparent px-2 py-2 text-xl tabular-nums"
                        />
                      </div>
                      <p id="nota-monto" aria-live="polite" className={`mt-1 text-xs ${errorMonto ? 'font-medium text-rose-700' : 'text-slate-500'}`}>
                        {errorMonto || (disponible !== undefined
                          ? `Límite familiar: quedan ${formatoDinero(disponible)} este mes.`
                          : `Entre ${formatoDinero(LIMITE_RECARGA.minimo)} y ${formatoDinero(LIMITE_RECARGA.maximo)} por recarga.`)}
                      </p>
                    </Panel>

                    <Panel>
                      <fieldset>
                        <legend className="mb-3 font-semibold">Método de pago</legend>
                        <div className="space-y-2">
                          {metodos.map((m) => {
                            const { nombre, icono: Icono } = TIPOS_METODO[m.tipo];
                            return (
                              <label key={m.id} className="relative block cursor-pointer">
                                <input type="radio" name="metodo" className="peer sr-only" checked={metodo?.id === m.id} onChange={() => setMetodoElegido(m.id)} />
                                <span className="flex items-center gap-3 rounded-xl border-2 border-slate-200 p-3 text-sm peer-checked:border-teal-600 peer-checked:bg-teal-50 peer-focus-visible:outline-2 peer-focus-visible:outline-teal-500">
                                  <Icono aria-hidden className="h-6 w-6 shrink-0 text-sky-800" />
                                  <span className="min-w-0 flex-1">
                                    <span className="block truncate font-medium">{m.alias}</span>
                                    <span className="block text-xs text-slate-600">{nombre} •••• {m.referencia.slice(-4)}</span>
                                  </span>
                                </span>
                              </label>
                            );
                          })}
                          {metodos.length === 0 && <Alerta>Agrega un método de pago para continuar.</Alerta>}
                        </div>
                      </fieldset>
                      <Boton variante="texto" className="mt-2" onClick={() => setAgregando(true)}>
                        <Plus aria-hidden className="h-4 w-4" /> Agregar método
                      </Boton>
                      <p className="mt-1 flex items-center gap-2 text-xs text-slate-500">
                        <ShieldCheck aria-hidden className="h-4 w-4 shrink-0" /> Pago con método tokenizado.
                      </p>
                    </Panel>
                  </div>

                  <Panel>
                    <h2 className="mb-2 font-semibold">Detalle de recarga</h2>
                    <dl className="divide-y divide-slate-100 text-sm">
                      <Dato nombre="Tarjeta" valor={etiqueta} />
                      <Dato nombre="Monto" valor={formatoDinero(centavos)} />
                      <Dato nombre="Comisión" valor={formatoDinero(0)} />
                      <Dato nombre="Total a pagar" valor={formatoDinero(centavos)} />
                      <Dato nombre="Saldo después de recargar" valor={formatoDinero(destino.tarjeta.saldo + centavos)} />
                    </dl>
                    <Boton type="submit" className="mt-4 w-full" disabled={!puedeRecargar}>Continuar</Boton>
                  </Panel>
                </div>
              </form>

              {confirmando && puedeRecargar && (
                <Confirmacion
                  titulo="Confirmar recarga" accion={`Pagar ${formatoDinero(centavos)}`} enviando={envio.enviando} error={envio.error}
                  alCerrar={() => setConfirmando(false)}
                  alConfirmar={() => envio.ejecutar(async () => {
                    const respuesta = await api.recargas.recargar({ tarjetaId: destino.tarjetaId, metodoPagoId: metodo.id, monto: centavos });
                    setConfirmando(false);
                    setResultado({ ...respuesta, tarjeta: etiqueta, metodo: etiquetaMetodo!, propia: !destino.dependiente });
                  })}
                >
                  <p>Vas a recargar <strong>{formatoDinero(centavos)}</strong> a <strong>{etiqueta}</strong> con <strong>{etiquetaMetodo}</strong>.</p>
                </Confirmacion>
              )}
              {agregando && (
                <AgregarMetodoModal
                  alCerrar={() => setAgregando(false)}
                  alAgregar={(m) => { setAgregando(false); setMetodoElegido(m.id); consulta.recargar(); }}
                />
              )}
            </>
          );
        }}
      </Cargar>
    </Pagina>
  );
}
