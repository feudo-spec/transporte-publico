import { CheckCircle2, Clock, XCircle } from 'lucide-react';
import { useEffect, useState } from 'react';
import { Link, useSearchParams } from 'react-router';
import { Boton } from '../../components/ui/Boton';
import { Cargando } from '../../components/ui/Estados';
import { Dato, Pagina, Panel } from '../../components/ui/Presentacion';
import { api, esError, mensajeError } from '../../services';
import type { Recarga } from '../../types';
import { formatoDinero } from '../../utils/dinero';
import { formatoFechaHora } from '../../utils/fechas';
import { olvidarEnPaypal } from './enPaypal';

// en desarrollo React monta dos veces el efecto; asi no se confirma dos veces al mismo tiempo
const enCurso = new Map<string, Promise<Recarga>>();
function confirmarUnaVez(id: string) {
  olvidarEnPaypal();
  let pedido = enCurso.get(id);
  if (!pedido) {
    pedido = api.recargas.confirmar(id).finally(() => enCurso.delete(id));
    enCurso.set(id, pedido);
  }
  return pedido;
}

type Estado = { tipo: 'cargando' } | { tipo: 'listo'; recarga: Recarga } | { tipo: 'error'; mensaje: string; rechazada: boolean };

/** PayPal manda aquí al usuario después de aprobar el pago. */
export function RetornoPaypalPage() {
  const id = useSearchParams()[0].get('recarga');
  const [estado, setEstado] = useState<Estado>({ tipo: 'cargando' });
  const [intento, setIntento] = useState(0);

  useEffect(() => {
    if (!id) {
      setEstado({ tipo: 'error', mensaje: 'Falta el identificador de la recarga.', rechazada: false });
      return;
    }
    let vigente = true;
    setEstado({ tipo: 'cargando' });
    confirmarUnaVez(id).then(
      (recarga) => vigente && setEstado({ tipo: 'listo', recarga }),
      (e) => vigente && setEstado({ tipo: 'error', mensaje: mensajeError(e), rechazada: esError(e, 'PAGO_RECHAZADO') }),
    );
    return () => { vigente = false; };
  }, [id, intento]);

  return (
    <Pagina titulo="Recarga en línea">
      <Panel className="mx-auto max-w-md text-center">
        {estado.tipo === 'cargando' && <Cargando texto="Confirmando el pago con PayPal…" />}
        {estado.tipo === 'error' && (
          <div role="alert">
            <XCircle aria-hidden className="mx-auto h-14 w-14 text-rose-600" />
            <h2 className="mt-2 text-xl font-bold">{estado.rechazada ? 'Pago rechazado' : 'No se pudo confirmar'}</h2>
            <p className="mt-2 text-sm text-slate-600">{estado.mensaje}</p>
            {!estado.rechazada && <Boton className="mt-4" onClick={() => setIntento((n) => n + 1)}>Reintentar</Boton>}
          </div>
        )}
        {estado.tipo === 'listo' && <Resultado recarga={estado.recarga} alReintentar={() => setIntento((n) => n + 1)} />}
        <div className="mt-5 flex flex-col gap-2">
          <Link to="/" className="rounded-xl bg-teal-700 py-3 text-sm font-semibold text-white hover:bg-teal-800">Ir a mis tarjetas</Link>
          <Link to="/recargar" className="text-sm font-semibold text-teal-800 underline">Nueva recarga</Link>
        </div>
      </Panel>
    </Pagina>
  );
}

function Resultado({ recarga, alReintentar }: { recarga: Recarga; alReintentar(): void }) {
  if (recarga.estado === 'PENDIENTE') {
    return (
      <div role="status">
        <Clock aria-hidden className="mx-auto h-14 w-14 text-amber-600" />
        <h2 className="mt-2 text-xl font-bold">Recarga en proceso</h2>
        <p className="mt-2 text-sm text-slate-600">
          {recarga.referenciaPasarela
            ? 'PayPal ya cobró el pago y estamos acreditando el saldo. Se completará en unos minutos.'
            : 'PayPal todavía no confirma el pago. Si lo aprobaste, se completará en unos minutos.'}
        </p>
        <Boton variante="secundario" className="mt-4" onClick={alReintentar}>Volver a consultar</Boton>
      </div>
    );
  }
  return (
    <>
      <div role="status">
        <CheckCircle2 aria-hidden className="mx-auto h-14 w-14 text-emerald-600" />
        <h2 className="mt-2 text-xl font-bold">Recarga aprobada</h2>
        <p className="text-3xl font-bold text-emerald-700 tabular-nums">+{formatoDinero(recarga.monto)}</p>
      </div>
      <dl className="mt-4 divide-y divide-slate-100 text-left text-sm">
        <Dato nombre="Referencia de PayPal" valor={recarga.referenciaPasarela} />
        {recarga.fechaConfirmacion && <Dato nombre="Confirmada" valor={formatoFechaHora(recarga.fechaConfirmacion)} />}
      </dl>
    </>
  );
}

/** PayPal manda aquí al usuario si cancela el pago. */
export function CanceladoPaypalPage() {
  const id = useSearchParams()[0].get('recarga');
  const [mensaje, setMensaje] = useState<string | null>(null);

  useEffect(() => {
    olvidarEnPaypal();
    if (!id) return;
    api.recargas.cancelar(id).then(() => setMensaje(''), (e) => setMensaje(mensajeError(e)));
  }, [id]);

  return (
    <Pagina titulo="Recarga en línea">
      <Panel className="mx-auto max-w-md text-center">
        {id && mensaje === null ? <Cargando /> : (
          <div role="status">
            <XCircle aria-hidden className="mx-auto h-14 w-14 text-slate-500" />
            <h2 className="mt-2 text-xl font-bold">Pago cancelado</h2>
            <p className="mt-2 text-sm text-slate-600">{mensaje || 'No se cobró nada y la recarga quedó cancelada.'}</p>
          </div>
        )}
        <div className="mt-5 flex flex-col gap-2">
          <Link to="/recargar" className="rounded-xl bg-teal-700 py-3 text-sm font-semibold text-white hover:bg-teal-800">Intentar de nuevo</Link>
          <Link to="/" className="text-sm font-semibold text-teal-800 underline">Ir a mis tarjetas</Link>
        </div>
      </Panel>
    </Pagina>
  );
}
