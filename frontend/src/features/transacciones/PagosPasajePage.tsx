import { Bus, TrainFront } from 'lucide-react';
import { useState } from 'react';
import { useSearchParams } from 'react-router';
import { SelectorTarjeta } from '../../components/tarjetas/SelectorTarjeta';
import { SISTEMAS } from '../../components/transacciones/ListaMovimientos';
import { Alerta, Cargando, Cargar, Vacio } from '../../components/ui/Estados';
import { Paginador, Pagina, Panel, Segmentos } from '../../components/ui/Presentacion';
import { useConsulta } from '../../hooks/useConsulta';
import { api } from '../../services';
import type { FiltroPagos, Sistema } from '../../types';
import { formatoDinero } from '../../utils/dinero';
import { formatoFechaHora } from '../../utils/fechas';
import { FiltroFechas, rangoInvalido } from './FiltroFechas';

type OpcionSistema = 'TODOS' | Sistema;

export function PagosPasajePage() {
  const tarjetas = useConsulta(() => api.tarjetas.listar());
  const [parametros, setParametros] = useSearchParams();
  const [sistema, setSistema] = useState<OpcionSistema>('TODOS');
  const [desde, setDesde] = useState('');
  const [hasta, setHasta] = useState('');

  return (
    <Pagina titulo="Pagos de pasaje" descripcion="Cada viaje en Metro y Metrobus con su tarifa, el descuento aplicado y lo cobrado.">
      <Cargar consulta={tarjetas}>
        {(lista) => {
          const actual = lista.find((t) => String(t.idTarjeta) === parametros.get('tarjeta')) ?? lista[0];
          if (!actual) return <Vacio>Vincula una tarjeta para ver sus pagos de pasaje.</Vacio>;
          return (
            <>
              <SelectorTarjeta
                opciones={lista.map((tarjeta) => ({ tarjeta }))} seleccion={actual.idTarjeta}
                alElegir={(id) => setParametros({ tarjeta: String(id) }, { replace: true })}
              />
              <Panel className="space-y-4">
                <Segmentos
                  etiqueta="Sistema" valor={sistema} alCambiar={setSistema}
                  opciones={[['TODOS', 'Todos'], ['METRO', 'Metro'], ['METROBUS', 'Metrobus']]}
                />
                <FiltroFechas desde={desde} hasta={hasta} alCambiar={(d, h) => { setDesde(d); setHasta(h); }} />
              </Panel>
              {rangoInvalido(desde, hasta) ? (
                <Alerta>La fecha “Desde” no puede ser posterior a “Hasta”.</Alerta>
              ) : (
                <Pagos
                  key={`${actual.idTarjeta}-${sistema}-${desde}-${hasta}`}
                  filtro={{ tarjeta: actual.idTarjeta, sistema: sistema === 'TODOS' ? undefined : sistema, desde: desde || undefined, hasta: hasta || undefined }}
                />
              )}
            </>
          );
        }}
      </Cargar>
    </Pagina>
  );
}

function Pagos({ filtro }: { filtro: FiltroPagos }) {
  const [pagina, setPagina] = useState(0);
  const consulta = useConsulta(() => api.transacciones.pagos({ ...filtro, pagina }), [pagina]);
  if (consulta.cargando) return <Cargando />;
  return (
    <Cargar consulta={consulta}>
      {(resultado) => resultado.contenido.length === 0 ? <Vacio>No hay pagos de pasaje con esos filtros.</Vacio> : (
        <>
          <p role="status" className="text-sm text-slate-600">{resultado.totalElementos} {resultado.totalElementos === 1 ? 'viaje' : 'viajes'}</p>
          <div className="overflow-x-auto rounded-2xl bg-white shadow-sm ring-1 ring-slate-200">
            <table className="w-full min-w-[640px] text-sm">
              <thead className="bg-slate-50 text-left text-xs text-slate-500 uppercase">
                <tr>
                  <th className="px-4 py-3">Fecha</th>
                  <th className="px-4 py-3">Sistema</th>
                  <th className="px-4 py-3">Estación o ruta</th>
                  <th className="px-4 py-3 text-right">Tarifa</th>
                  <th className="px-4 py-3 text-right">Descuento</th>
                  <th className="px-4 py-3 text-right">Cobrado</th>
                  <th className="px-4 py-3 text-right">Saldo</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {resultado.contenido.map((p) => {
                  const Icono = p.sistema === 'METROBUS' ? Bus : TrainFront;
                  return (
                    <tr key={p.idPago}>
                      <td className="px-4 py-3 whitespace-nowrap">{formatoFechaHora(p.fechaHora)}</td>
                      <td className="px-4 py-3">
                        {p.sistema ? <span className="flex items-center gap-1"><Icono aria-hidden className="h-4 w-4 text-sky-800" />{SISTEMAS[p.sistema]}</span> : '—'}
                      </td>
                      <td className="px-4 py-3">{p.estacionRuta ?? '—'}</td>
                      <td className="px-4 py-3 text-right tabular-nums">{formatoDinero(p.tarifaBase)}</td>
                      <td className="px-4 py-3 text-right tabular-nums">{p.descuentoAplicado ? `−${formatoDinero(p.descuentoAplicado)}` : '—'}</td>
                      <td className="px-4 py-3 text-right font-semibold text-rose-700 tabular-nums">{formatoDinero(p.montoCobrado)}</td>
                      <td className="px-4 py-3 text-right tabular-nums">{formatoDinero(p.saldoResultante)}</td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
          <Paginador pagina={resultado.pagina} totalPaginas={resultado.totalPaginas} alCambiar={setPagina} />
        </>
      )}
    </Cargar>
  );
}
