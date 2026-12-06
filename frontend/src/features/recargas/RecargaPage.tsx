import { ExternalLink, ShieldCheck } from 'lucide-react';
import { useEffect, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router';
import { SelectorTarjeta } from '../../components/tarjetas/SelectorTarjeta';
import { aliasDe, etiquetaTarjeta, vencida } from '../../components/tarjetas/utilidades';
import { Boton } from '../../components/ui/Boton';
import { Alerta, Cargar, Vacio } from '../../components/ui/Estados';
import { Confirmacion } from '../../components/ui/Modal';
import { Dato, Pagina, Panel } from '../../components/ui/Presentacion';
import { useConsulta } from '../../hooks/useConsulta';
import { useEnvio } from '../../hooks/useEnvio';
import { api } from '../../services';
import { centavosATexto, formatoDinero, LIMITE_RECARGA, SALDO_MAXIMO, textoACentavos } from '../../utils/dinero';
import { cargarDestinos, recargable } from './destinos';
import { cancelarAbandonada, recordarEnPaypal } from './enPaypal';

const MONTOS_RAPIDOS = [500, 1000, 2000, 5000];

export function RecargaPage() {
  const consulta = useConsulta(async () => {
    await cancelarAbandonada();
    return cargarDestinos();
  });

  // al volver con "Atrás" el navegador puede mostrar la página guardada sin montarla de nuevo
  useEffect(() => {
    const alMostrar = (e: PageTransitionEvent) => { if (e.persisted) consulta.recargar(); };
    window.addEventListener('pageshow', alMostrar);
    return () => window.removeEventListener('pageshow', alMostrar);
  }, [consulta.recargar]);
  const [parametros] = useSearchParams();
  const [tarjetaId, setTarjetaId] = useState(Number(parametros.get('tarjeta')) || undefined);
  const [monto, setMonto] = useState('10.00');
  const [confirmando, setConfirmando] = useState(false);
  const envio = useEnvio();
  const navegar = useNavigate();

  return (
    <Pagina titulo="Recarga en línea" descripcion="Pagas con tu cuenta PayPal. Solo las tarjetas activas y vigentes pueden recibir recargas.">
      <Cargar consulta={consulta}>
        {(destinos) => {
          const activos = destinos.filter(recargable);
          const pedido = destinos.find((d) => d.tarjeta.idTarjeta === tarjetaId);
          const destino = pedido && recargable(pedido) ? pedido : activos[0];
          if (!destino) {
            return <Vacio><p>No tienes tarjetas que puedan recibir recargas.</p><Link to="/" className="font-semibold text-teal-800 underline">Ir a mis tarjetas</Link></Vacio>;
          }
          const centavos = textoACentavos(monto) ?? 0;
          const disponible = destino.disponibleMensual;
          const cabe = Math.max(0, SALDO_MAXIMO - destino.tarjeta.saldo);
          const maximo = Math.min(LIMITE_RECARGA.maximo, cabe);
          const errorMonto =
            cabe < LIMITE_RECARGA.minimo
              ? `La tarjeta ya tiene ${formatoDinero(destino.tarjeta.saldo)}; el saldo máximo es ${formatoDinero(SALDO_MAXIMO)}.`
              : centavos > cabe
                ? `La tarjeta no puede pasar de ${formatoDinero(SALDO_MAXIMO)}: puedes recargar hasta ${formatoDinero(cabe)}.`
                : centavos < LIMITE_RECARGA.minimo || centavos > LIMITE_RECARGA.maximo
                  ? `El monto debe estar entre ${formatoDinero(LIMITE_RECARGA.minimo)} y ${formatoDinero(maximo)}.`
                  : disponible !== undefined && centavos > disponible
                    ? `Supera el límite familiar: quedan ${formatoDinero(disponible)} este mes.`
                    : '';
          // sin nombre ni dependiente, etiquetaTarjeta ya incluye el número
          const nombre = destino.dependiente ?? aliasDe(destino.tarjeta);
          const etiqueta = nombre ? `${nombre} · ${destino.tarjeta.numeroTarjeta}` : etiquetaTarjeta(destino.tarjeta);

          return (
            <>
              {pedido && !recargable(pedido) && (
                <Alerta>La tarjeta {pedido.tarjeta.numeroTarjeta} está {vencida(pedido.tarjeta) ? 'vencida' : 'bloqueada'}. Seleccionamos otra.</Alerta>
              )}
              <form
                noValidate
                className="space-y-5"
                onSubmit={(e) => { e.preventDefault(); if (!errorMonto) { envio.limpiar(); setConfirmando(true); } }}
              >
                <SelectorTarjeta
                  seleccion={destino.tarjeta.idTarjeta} alElegir={setTarjetaId}
                  opciones={destinos.map((d) => ({
                    tarjeta: d.tarjeta,
                    deshabilitada: !recargable(d),
                    nota: !recargable(d) ? 'No admite recargas' : d.dependiente && `Dependiente: ${d.dependiente}`,
                  }))}
                />
                <div className="grid gap-5 xl:grid-cols-2 xl:items-start">
                  <Panel>
                    <h2 className="mb-3 font-semibold">Monto</h2>
                    <div className="grid grid-cols-4 gap-2">
                      {MONTOS_RAPIDOS.map((v) => (
                        <Boton
                          key={v} variante={centavos === v ? 'primario' : 'secundario'} aria-pressed={centavos === v}
                          disabled={v > cabe} onClick={() => setMonto(centavosATexto(v))}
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
                        : `Entre ${formatoDinero(LIMITE_RECARGA.minimo)} y ${formatoDinero(maximo)}; la tarjeta puede tener hasta ${formatoDinero(SALDO_MAXIMO)}.`)}
                    </p>
                  </Panel>

                  <Panel>
                    <h2 className="mb-2 font-semibold">Detalle de recarga</h2>
                    <dl className="divide-y divide-slate-100 text-sm">
                      <Dato nombre="Tarjeta" valor={etiqueta} />
                      <Dato nombre="Monto" valor={formatoDinero(centavos)} />
                      <Dato nombre="Saldo después de recargar" valor={formatoDinero(destino.tarjeta.saldo + centavos)} />
                      <Dato nombre="Pago" valor="PayPal" />
                    </dl>
                    <Boton type="submit" className="mt-4 w-full" disabled={!!errorMonto}>Pagar con PayPal</Boton>
                    <p className="mt-2 flex items-center gap-2 text-xs text-slate-500">
                      <ShieldCheck aria-hidden className="h-4 w-4 shrink-0" /> Apruebas el pago en la página de PayPal; aquí nunca escribes tus datos.
                    </p>
                  </Panel>
                </div>
              </form>

              {confirmando && !errorMonto && (
                <Confirmacion
                  titulo="Ir a PayPal" accion="Continuar a PayPal" enviando={envio.enviando} error={envio.error}
                  alCerrar={() => setConfirmando(false)}
                  alConfirmar={() => envio.ejecutar(async () => {
                    const recarga = await api.recargas.recargar({ tarjetaId: destino.tarjeta.idTarjeta, monto: centavos });
                    // PayPal devuelve al usuario a /recargas/paypal/retorno, donde se confirma el pago;
                    // con datos simulados el link ya es esa ruta
                    const url = recarga.urlAprobacion!;
                    recordarEnPaypal(recarga.id);
                    if (url.startsWith('/')) navegar(url);
                    else window.location.assign(url);
                  })}
                >
                  <p>Vas a recargar <strong>{formatoDinero(centavos)}</strong> a <strong>{etiqueta}</strong>.</p>
                  <p className="flex items-center gap-1 text-slate-600"><ExternalLink aria-hidden className="h-4 w-4" /> Te llevaremos a PayPal para aprobar el pago.</p>
                </Confirmacion>
              )}
            </>
          );
        }}
      </Cargar>
    </Pagina>
  );
}
