import { useState } from 'react';
import { useSearchParams } from 'react-router';
import { SelectorTarjeta } from '../../components/tarjetas/SelectorTarjeta';
import { ListaMovimientos } from '../../components/transacciones/ListaMovimientos';
import { Alerta, Cargando, Cargar, Vacio } from '../../components/ui/Estados';
import { Paginador, Pagina, Panel, Segmentos } from '../../components/ui/Presentacion';
import { useConsulta } from '../../hooks/useConsulta';
import { api } from '../../services';
import type { FiltroTransacciones, TipoTransaccion } from '../../types';
import { FiltroFechas, rangoInvalido } from './FiltroFechas';

type OpcionTipo = 'TODOS' | TipoTransaccion;

export function HistorialPage() {
  const tarjetas = useConsulta(() => api.tarjetas.listar());
  const [parametros, setParametros] = useSearchParams();
  const [tipo, setTipo] = useState<OpcionTipo>('TODOS');
  const [desde, setDesde] = useState('');
  const [hasta, setHasta] = useState('');

  return (
    <Pagina titulo="Historial de transacciones" descripcion="Recargas y pagos de pasaje de la tarjeta, del más reciente al más antiguo. Toca un movimiento para ver el detalle.">
      <Cargar consulta={tarjetas}>
        {(lista) => {
          const actual = lista.find((t) => String(t.idTarjeta) === parametros.get('tarjeta')) ?? lista[0];
          if (!actual) return <Vacio>Vincula una tarjeta para ver su historial.</Vacio>;
          return (
            <>
              <SelectorTarjeta
                opciones={lista.map((tarjeta) => ({ tarjeta }))} seleccion={actual.idTarjeta}
                alElegir={(id) => setParametros({ tarjeta: String(id) }, { replace: true })}
              />
              <Panel className="space-y-4">
                <Segmentos
                  etiqueta="Tipo de movimiento" valor={tipo} alCambiar={setTipo}
                  opciones={[['TODOS', 'Todos'], ['RECARGA', 'Recargas'], ['PASAJE', 'Pasajes']]}
                />
                <FiltroFechas desde={desde} hasta={hasta} alCambiar={(d, h) => { setDesde(d); setHasta(h); }} />
              </Panel>
              {rangoInvalido(desde, hasta) ? (
                <Alerta>La fecha “Desde” no puede ser posterior a “Hasta”.</Alerta>
              ) : (
                <Resultados
                  key={`${actual.idTarjeta}-${tipo}-${desde}-${hasta}`}
                  filtro={{ tarjeta: actual.idTarjeta, tipo: tipo === 'TODOS' ? undefined : tipo, desde: desde || undefined, hasta: hasta || undefined }}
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
  const [pagina, setPagina] = useState(0);
  const consulta = useConsulta(() => api.transacciones.listar({ ...filtro, pagina }), [pagina]);
  if (consulta.cargando) return <Cargando />;
  return (
    <Cargar consulta={consulta}>
      {(resultado) => (
        <>
          <p role="status" className="text-sm text-slate-600">
            {resultado.totalElementos} {resultado.totalElementos === 1 ? 'movimiento' : 'movimientos'}
          </p>
          <ListaMovimientos movimientos={resultado.contenido} vacio="No hay movimientos con esos filtros." />
          <Paginador pagina={resultado.pagina} totalPaginas={resultado.totalPaginas} alCambiar={setPagina} />
        </>
      )}
    </Cargar>
  );
}
