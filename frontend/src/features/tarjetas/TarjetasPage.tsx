import { History, Plus, PlusCircle, RefreshCw } from 'lucide-react';
import { useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import { SelectorTarjeta } from '../../components/tarjetas/SelectorTarjeta';
import { TarjetaVisual } from '../../components/tarjetas/TarjetaVisual';
import { ListaMovimientos } from '../../components/transacciones/ListaMovimientos';
import { Boton } from '../../components/ui/Boton';
import { Alerta, Cargando, Cargar, Vacio } from '../../components/ui/Estados';
import { Pagina } from '../../components/ui/Presentacion';
import { useAvisar } from '../../context/Avisos';
import { useConsulta } from '../../hooks/useConsulta';
import { useEnvio } from '../../hooks/useEnvio';
import { api } from '../../services';
import type { Tarjeta, UUID } from '../../types';
import { formatoDinero } from '../../utils/dinero';
import { AsociarTarjetaModal } from './AsociarTarjetaModal';

export function TarjetasPage() {
  const consulta = useConsulta(() => api.tarjetas.listar());
  const [parametros, setParametros] = useSearchParams();
  const [asociando, setAsociando] = useState(false);
  const elegir = (id: UUID) => setParametros({ tarjeta: id }, { replace: true });

  return (
    <Pagina
      titulo="Mis tarjetas"
      descripcion="Saldo, estado y descuento vigente."
      accion={<Boton onClick={() => setAsociando(true)}><Plus aria-hidden className="h-4 w-4" /> Asociar tarjeta</Boton>}
    >
      <Cargar consulta={consulta}>
        {(tarjetas) => {
          const actual = tarjetas.find((t) => t.id === parametros.get('tarjeta')) ?? tarjetas[0];
          if (!actual) return <Vacio>Aún no tienes tarjetas. Asocia la primera para consultar su saldo y recargarla.</Vacio>;
          return (
            <>
              <SelectorTarjeta opciones={tarjetas.map((tarjeta) => ({ tarjeta }))} seleccion={actual.id} alElegir={elegir} />
              <Detalle key={actual.id} tarjeta={actual} alActualizar={consulta.recargar} />
            </>
          );
        }}
      </Cargar>
      {asociando && (
        <AsociarTarjetaModal
          alCerrar={() => setAsociando(false)}
          alAsociar={(t) => { setAsociando(false); elegir(t.id); consulta.recargar(); }}
        />
      )}
    </Pagina>
  );
}

function Detalle({ tarjeta, alActualizar }: { tarjeta: Tarjeta; alActualizar(): void }) {
  const movimientos = useConsulta(() => api.transacciones.listar({ tarjetaId: tarjeta.id }));
  const envio = useEnvio();
  const avisar = useAvisar();
  const activa = tarjeta.estado === 'ACTIVA';
  const accion = 'flex items-center gap-3 rounded-xl p-4 text-sm font-semibold';

  const consultarSaldo = () =>
    envio.ejecutar(async () => {
      const saldo = await api.tarjetas.saldo(tarjeta.id);
      avisar(`Saldo actualizado: ${formatoDinero(saldo)}`);
      alActualizar();
      movimientos.recargar();
    });

  return (
    <div className="grid gap-6 xl:grid-cols-2 xl:items-start">
      <div className="space-y-3">
        <TarjetaVisual tarjeta={tarjeta} />
        <Boton variante="texto" cargando={envio.enviando} onClick={consultarSaldo}>
          {!envio.enviando && <RefreshCw aria-hidden className="h-4 w-4" />} Consultar saldo
        </Boton>
        {envio.error && <Alerta>{envio.error}</Alerta>}
        <p className="text-sm text-slate-600">
          {!activa
            ? 'Esta tarjeta está bloqueada: no puede recibir recargas ni pagar pasajes.'
            : tarjeta.porcentajeDescuento
              ? `Tienes un ${tarjeta.porcentajeDescuento}% de descuento vigente en cada pasaje.`
              : 'Sin descuento vigente: pagas la tarifa completa.'}
        </p>
        <div className="grid grid-cols-2 gap-3">
          {activa ? (
            <Link to={`/recargar?tarjeta=${tarjeta.id}`} className={`${accion} bg-sky-700 text-white hover:bg-sky-800`}>
              <PlusCircle aria-hidden className="h-6 w-6 shrink-0" /> Recargar en línea
            </Link>
          ) : (
            <span aria-disabled className={`${accion} cursor-not-allowed bg-slate-200 text-slate-600`}>
              <PlusCircle aria-hidden className="h-6 w-6 shrink-0" /> No admite recargas
            </span>
          )}
          <Link to={`/historial?tarjeta=${tarjeta.id}`} className={`${accion} bg-teal-700 text-white hover:bg-teal-800`}>
            <History aria-hidden className="h-6 w-6 shrink-0" /> Ver historial
          </Link>
        </div>
      </div>
      <section className="space-y-2">
        <h2 className="font-semibold">Movimientos recientes</h2>
        {movimientos.cargando && !movimientos.datos ? <Cargando /> : (
          <Cargar consulta={movimientos}>{(m) => <ListaMovimientos movimientos={m.slice(0, 4)} />}</Cargar>
        )}
      </section>
    </div>
  );
}
