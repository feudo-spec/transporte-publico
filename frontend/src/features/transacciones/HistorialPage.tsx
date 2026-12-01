import { useState } from 'react';
import { useSearchParams } from 'react-router';
import { SelectorTarjeta } from '../../components/tarjetas/SelectorTarjeta';
import { ListaMovimientos } from '../../components/transacciones/ListaMovimientos';
import { Boton } from '../../components/ui/Boton';
import { Campo } from '../../components/ui/Campo';
import { Alerta, Cargando, Cargar, Vacio } from '../../components/ui/Estados';
import { Pagina, Panel, Segmentos } from '../../components/ui/Presentacion';
import { useConsulta } from '../../hooks/useConsulta';
import { api } from '../../services';
import type { FiltroTransacciones, TipoTransaccion } from '../../types';
import { formatoDinero } from '../../utils/dinero';
import { aFechaLocal } from '../../utils/fechas';

type OpcionTipo = 'TODOS' | TipoTransaccion;

export function HistorialPage() {
  const tarjetas = useConsulta(() => api.tarjetas.listar());
  const [parametros, setParametros] = useSearchParams();
  const [tipo, setTipo] = useState<OpcionTipo>('TODOS');
  const [desde, setDesde] = useState('');
  const [hasta, setHasta] = useState('');
  const rangoInvalido = !!desde && !!hasta && desde > hasta;
  const hoy = aFechaLocal(new Date());

  return (
    <Pagina titulo="Historial de transacciones" descripcion="Recargas y pagos de pasaje en Metro y Metrobus. Toca un movimiento para ver el detalle.">
      <Cargar consulta={tarjetas}>
        {(lista) => {
          const actual = lista.find((t) => t.id === parametros.get('tarjeta')) ?? lista[0];
          if (!actual) return <Vacio>Asocia una tarjeta para ver su historial.</Vacio>;
          return (
            <>
              <SelectorTarjeta
                opciones={lista.map((tarjeta) => ({ tarjeta }))} seleccion={actual.id}
                alElegir={(id) => setParametros({ tarjeta: id }, { replace: true })}
              />
              <Panel className="space-y-4">
                <Segmentos
                  etiqueta="Tipo de movimiento" valor={tipo} alCambiar={setTipo}
                  opciones={[['TODOS', 'Todos'], ['RECARGA', 'Recargas'], ['PAGO_PASAJE', 'Pagos de pasaje']]}
                />
                <div className="grid gap-3 sm:grid-cols-[1fr_1fr_auto] sm:items-end">
                  <Campo etiqueta="Desde" type="date" max={hasta || hoy} value={desde} onChange={(e) => setDesde(e.target.value)} />
                  <Campo etiqueta="Hasta" type="date" min={desde} max={hoy} value={hasta} onChange={(e) => setHasta(e.target.value)} />
                  <Boton variante="secundario" disabled={!desde && !hasta} onClick={() => { setDesde(''); setHasta(''); }}>
                    Limpiar fechas
                  </Boton>
                </div>
              </Panel>
              {rangoInvalido ? (
                <Alerta>La fecha “Desde” no puede ser posterior a “Hasta”.</Alerta>
              ) : (
                <Resultados
                  filtro={{ tarjetaId: actual.id, tipo: tipo === 'TODOS' ? undefined : tipo, desde: desde || undefined, hasta: hasta || undefined }}
                />
              )}
            </>
          );
        }}
      </Cargar>
    </Pagina>
  );
}

function Resultados({ filtro }: { filtro: FiltroTransacciones }) {
  const consulta = useConsulta(
    () => api.transacciones.listar(filtro),
    [filtro.tarjetaId, filtro.tipo, filtro.desde, filtro.hasta],
  );
  if (consulta.cargando) return <Cargando />;
  return (
    <Cargar consulta={consulta}>
      {(movimientos) => {
        const total = (t: TipoTransaccion) => movimientos.filter((m) => m.tipo === t).reduce((s, m) => s + m.monto, 0);
        return (
          <>
            <p role="status" className="flex flex-wrap gap-x-4 gap-y-1 text-sm text-slate-600">
              <span>{movimientos.length} {movimientos.length === 1 ? 'movimiento' : 'movimientos'}</span>
              <span className="text-emerald-700">Acreditado: +{formatoDinero(total('RECARGA'))}</span>
              <span className="text-rose-700">Cobrado: −{formatoDinero(total('PAGO_PASAJE'))}</span>
            </p>
            <ListaMovimientos movimientos={movimientos} vacio="No hay movimientos con esos filtros." />
          </>
        );
      }}
    </Cargar>
  );
}
