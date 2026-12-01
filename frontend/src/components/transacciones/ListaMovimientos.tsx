import { ArrowUpRight, Bus, ChevronDown, TrainFront } from 'lucide-react';
import type { Transaccion } from '../../types';
import { formatoDinero } from '../../utils/dinero';
import { formatoFechaHora } from '../../utils/fechas';
import { Vacio } from '../ui/Estados';
import { Dato } from '../ui/Presentacion';

const MEDIOS = { METRO: 'Metro', METROBUS: 'Metrobus' } as const;

export function ListaMovimientos({ movimientos, vacio = 'No hay movimientos para mostrar.' }: {
  movimientos: Transaccion[]; vacio?: string;
}) {
  if (!movimientos.length) return <Vacio>{vacio}</Vacio>;
  return (
    <ul className="space-y-3">
      {movimientos.map((m) => <Movimiento key={m.id} m={m} />)}
    </ul>
  );
}

function Movimiento({ m }: { m: Transaccion }) {
  const recarga = m.tipo === 'RECARGA';
  const Icono = m.tipo === 'RECARGA' ? ArrowUpRight : m.medio === 'METRO' ? TrainFront : Bus;
  return (
    <li className={`rounded-2xl border-l-4 bg-white shadow-sm ${recarga ? 'border-emerald-500' : 'border-rose-400'}`}>
      <details className="group">
        <summary className="flex cursor-pointer list-none items-center gap-3 rounded-2xl p-3 sm:p-4 [&::-webkit-details-marker]:hidden">
          <span className={`flex h-10 w-10 shrink-0 items-center justify-center rounded-full ${recarga ? 'bg-emerald-100 text-emerald-700' : 'bg-sky-100 text-sky-800'}`}>
            <Icono aria-hidden className="h-5 w-5" />
          </span>
          <span className="min-w-0 flex-1">
            <span className="block text-sm font-semibold">{m.tipo === 'RECARGA' ? 'Recarga en línea' : `Pasaje · ${MEDIOS[m.medio]}`}</span>
            <span className="block truncate text-xs text-slate-600">{m.tipo === 'RECARGA' ? m.metodoPago : m.lugar}</span>
            <span className="block text-xs text-slate-500">{formatoFechaHora(m.fecha)}</span>
          </span>
          <span className="text-right">
            <span className={`block font-bold tabular-nums ${recarga ? 'text-emerald-700' : 'text-rose-700'}`}>
              {recarga ? '+' : '−'}{formatoDinero(m.monto)}
            </span>
            <span className="block text-[11px] font-medium text-slate-500 uppercase">{recarga ? 'Acreditación' : 'Débito'}</span>
          </span>
          <ChevronDown aria-hidden className="h-4 w-4 shrink-0 text-slate-400 transition-transform group-open:rotate-180" />
        </summary>
        <dl className="mx-4 divide-y divide-slate-100 border-t border-slate-100 pb-2 text-sm">
          {m.tipo === 'RECARGA' ? (
            <>
              <Dato nombre="Referencia" valor={m.referenciaPago} />
              <Dato nombre="Método de pago" valor={m.metodoPago} />
              <Dato nombre="Monto acreditado" valor={formatoDinero(m.monto)} />
            </>
          ) : (
            <>
              <Dato nombre={m.medio === 'METRO' ? 'Estación' : 'Ruta'} valor={m.lugar} />
              <Dato nombre="Tarifa base" valor={formatoDinero(m.tarifaBase)} />
              <Dato nombre="Descuento aplicado" valor={m.descuentoAplicado ? `−${formatoDinero(m.descuentoAplicado)}` : formatoDinero(0)} />
              <Dato nombre="Monto cobrado" valor={formatoDinero(m.monto)} />
            </>
          )}
          <Dato nombre="Saldo resultante" valor={formatoDinero(m.saldoResultante)} />
        </dl>
      </details>
    </li>
  );
}
