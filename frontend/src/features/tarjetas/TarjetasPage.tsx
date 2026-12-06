import { History, Pencil, Plus, PlusCircle, RefreshCw, Unlink } from 'lucide-react';
import { useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import { SelectorTarjeta } from '../../components/tarjetas/SelectorTarjeta';
import { TarjetaVisual } from '../../components/tarjetas/TarjetaVisual';
import { aliasDe, esEspecial, guardarAlias, operable, vencida } from '../../components/tarjetas/utilidades';
import { ListaMovimientos } from '../../components/transacciones/ListaMovimientos';
import { Boton } from '../../components/ui/Boton';
import { Campo } from '../../components/ui/Campo';
import { Alerta, Cargando, Cargar, Vacio } from '../../components/ui/Estados';
import { Confirmacion, Modal } from '../../components/ui/Modal';
import { Pagina } from '../../components/ui/Presentacion';
import { useAvisar } from '../../context/Avisos';
import { useConsulta } from '../../hooks/useConsulta';
import { useEnvio } from '../../hooks/useEnvio';
import { api } from '../../services';
import type { Tarjeta } from '../../types';
import { formatoDinero } from '../../utils/dinero';
import { AsociarTarjetaModal } from './AsociarTarjetaModal';

export function TarjetasPage() {
  const consulta = useConsulta(() => api.tarjetas.listar());
  const [parametros, setParametros] = useSearchParams();
  const [vinculando, setVinculando] = useState(false);
  const elegir = (id: number) => setParametros({ tarjeta: String(id) }, { replace: true });

  return (
    <Pagina
      titulo="Mis tarjetas"
      descripcion="Saldo, estado y descuento vigente."
      accion={<Boton onClick={() => setVinculando(true)}><Plus aria-hidden className="h-4 w-4" /> Vincular tarjeta</Boton>}
    >
      <Cargar consulta={consulta}>
        {(tarjetas) => {
          const actual = tarjetas.find((t) => String(t.idTarjeta) === parametros.get('tarjeta')) ?? tarjetas[0];
          if (!actual) return <Vacio>Aún no tienes tarjetas. Vincula la tuya con el número impreso para consultar su saldo y recargarla.</Vacio>;
          return (
            <>
              <SelectorTarjeta opciones={tarjetas.map((tarjeta) => ({ tarjeta }))} seleccion={actual.idTarjeta} alElegir={elegir} />
              <Detalle key={actual.idTarjeta} tarjeta={actual} alActualizar={consulta.recargar} />
            </>
          );
        }}
      </Cargar>
      {vinculando && (
        <AsociarTarjetaModal
          alCerrar={() => setVinculando(false)}
          alAsociar={(t) => { setVinculando(false); elegir(t.idTarjeta); consulta.recargar(); }}
        />
      )}
    </Pagina>
  );
}

function Detalle({ tarjeta, alActualizar }: { tarjeta: Tarjeta; alActualizar(): void }) {
  const movimientos = useConsulta(() => api.transacciones.listar({ tarjeta: tarjeta.idTarjeta, tamano: 4 }));
  const envio = useEnvio();
  const avisar = useAvisar();
  const [dialogo, setDialogo] = useState<'alias' | 'desvincular' | null>(null);
  const [alias, setAlias] = useState(aliasDe(tarjeta) ?? '');
  const activa = operable(tarjeta);
  const accion = 'flex items-center gap-3 rounded-xl p-4 text-sm font-semibold';

  const consultarSaldo = () =>
    envio.ejecutar(async () => {
      const saldo = await api.tarjetas.saldo(tarjeta.idTarjeta);
      avisar(`Saldo actualizado: ${formatoDinero(saldo)}`);
      alActualizar();
      movimientos.recargar();
    });

  return (
    <div className="grid gap-6 xl:grid-cols-2 xl:items-start">
      <div className="space-y-3">
        <TarjetaVisual tarjeta={tarjeta} />
        <div className="flex flex-wrap gap-1">
          <Boton variante="texto" cargando={envio.enviando && !dialogo} onClick={consultarSaldo}>
            <RefreshCw aria-hidden className="h-4 w-4" /> Consultar saldo
          </Boton>
          <Boton variante="texto" onClick={() => { setAlias(aliasDe(tarjeta) ?? ''); setDialogo('alias'); }}>
            <Pencil aria-hidden className="h-4 w-4" /> Nombre
          </Boton>
          {!esEspecial(tarjeta) && (
            <Boton variante="textoPeligro" onClick={() => { envio.limpiar(); setDialogo('desvincular'); }}>
              <Unlink aria-hidden className="h-4 w-4" /> Desvincular
            </Boton>
          )}
        </div>
        {envio.error && !dialogo && <Alerta>{envio.error}</Alerta>}
        <p className="text-sm text-slate-600">
          {vencida(tarjeta)
            ? 'Esta tarjeta venció: ya no puede recibir recargas ni pagar pasajes.'
            : tarjeta.estado !== 'ACTIVA'
              ? 'Esta tarjeta está bloqueada: no puede recibir recargas ni pagar pasajes.'
              : tarjeta.porcentajeDescuento
                ? `Tienes un ${tarjeta.porcentajeDescuento}% de descuento vigente en cada pasaje.`
                : 'Sin descuento vigente: pagas la tarifa completa.'}
        </p>
        <div className="grid grid-cols-2 gap-3">
          {activa ? (
            <Link to={`/recargar?tarjeta=${tarjeta.idTarjeta}`} className={`${accion} bg-sky-700 text-white hover:bg-sky-800`}>
              <PlusCircle aria-hidden className="h-6 w-6 shrink-0" /> Recargar en línea
            </Link>
          ) : (
            <span aria-disabled className={`${accion} cursor-not-allowed bg-slate-200 text-slate-600`}>
              <PlusCircle aria-hidden className="h-6 w-6 shrink-0" /> No admite recargas
            </span>
          )}
          <Link to={`/historial?tarjeta=${tarjeta.idTarjeta}`} className={`${accion} bg-teal-700 text-white hover:bg-teal-800`}>
            <History aria-hidden className="h-6 w-6 shrink-0" /> Ver historial
          </Link>
        </div>
      </div>
      <section className="space-y-2">
        <h2 className="font-semibold">Movimientos recientes</h2>
        {movimientos.cargando && !movimientos.datos ? <Cargando /> : (
          <Cargar consulta={movimientos}>{(m) => <ListaMovimientos movimientos={m.contenido} />}</Cargar>
        )}
      </section>

      {dialogo === 'alias' && (
        <Modal titulo="Nombre de la tarjeta" alCerrar={() => setDialogo(null)}>
          <form
            className="space-y-4"
            onSubmit={(e) => { e.preventDefault(); guardarAlias(tarjeta, alias); setDialogo(null); alActualizar(); }}
          >
            <Campo etiqueta="Nombre para identificarla" maxLength={30} value={alias} onChange={(e) => setAlias(e.target.value)}
              ayuda="Se guarda solo en este navegador. Déjalo vacío para quitarlo." />
            <Boton type="submit" className="w-full">Guardar</Boton>
          </form>
        </Modal>
      )}
      {dialogo === 'desvincular' && (
        <Confirmacion
          titulo="Desvincular tarjeta" accion="Desvincular" peligro enviando={envio.enviando} error={envio.error}
          alCerrar={() => setDialogo(null)}
          alConfirmar={() => envio.ejecutar(async () => {
            await api.tarjetas.desvincular(tarjeta.idTarjeta);
            guardarAlias(tarjeta, '');
            setDialogo(null);
            avisar('Tarjeta desvinculada');
            alActualizar();
          })}
        >
          <p>La tarjeta <strong>{tarjeta.numeroTarjeta}</strong> dejará de estar en tu cuenta y volverá a ser anónima.</p>
          <p>Conserva su saldo de <strong>{formatoDinero(tarjeta.saldo)}</strong>, pero pierde el descuento, y otra persona podrá vincularla.</p>
        </Confirmacion>
      )}
    </div>
  );
}
