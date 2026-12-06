import { ArrowUpRight, Bus, ChevronDown, TrainFront } from 'lucide-react';
import type { Sistema, Transaccion } from '../../types';
import { formatoDinero } from '../../utils/dinero';
import { formatoFechaHora } from '../../utils/fechas';
import { Vacio } from '../ui/Estados';
import { Dato } from '../ui/Presentacion';

export const SISTEMAS: Record<Sistema, string> = { METRO: 'Metro', METROBUS: 'Metrobus' };

export function ListaMovimientos({ movimientos, vacio = 'No hay movimientos para mostrar.' }: {
  movimientos: Transaccion[]; vacio?: string;
}) {
  if (!movimientos.length) return <Vacio>{vacio}</Vacio>;
  return (
    <ul className="space-y-3">
      {movimientos.map((m) => <Movimiento key={m.idTransaccion} m={m} />)}
    </ul>
  );
}

function Movimiento({ m }: { m: Transaccion }) {
  const recarga = m.tipo === 'RECARGA';
  const pasaje = m.pasaje;
  const Icono = recarga ? ArrowUpRight : pasaje?.sistema === 'METROBUS' ? Bus : TrainFront;
  const titulo = recarga ? 'Recarga en línea' : pasaje?.sistema ? `Pasaje · ${SISTEMAS[pasaje.sistema]}` : 'Pasaje';
  return (
    <li className={`rounded-2xl border-l-4 bg-white shadow-sm ${recarga ? 'border-emerald-500' : 'border-rose-400'}`}>
      <details className="group">
        <summary className="flex cursor-pointer list-none items-center gap-3 rounded-2xl p-3 sm:p-4 [&::-webkit-details-marker]:hidden">
          <span className={`flex h-10 w-10 shrink-0 items-center justify-center rounded-full ${recarga ? 'bg-emerald-100 text-emerald-700' : 'bg-sky-100 text-sky-800'}`}>
            <Icono aria-hidden className="h-5 w-5" />
          </span>
          <span className="min-w-0 flex-1">
            <span className="block text-sm font-semibold">{titulo}</span>
            {pasaje?.estacionRuta && <span className="block truncate text-xs text-slate-600">{pasaje.estacionRuta}</span>}
            <span className="block text-xs text-slate-500">{formatoFechaHora(m.fechaHora)}</span>
          </span>
          <span className="text-right">
            <span className={`block font-bold tabular-nums ${recarga ? 'text-emerald-700' : 'text-rose-700'}`}>
              {recarga ? '+' : '−'}{formatoDinero(m.monto)}
            </span>
            <span className="block text-[11px] font-medium text-slate-500 uppercase">{recarga ? 'Crédito' : 'Débito'}</span>
          </span>
          <ChevronDown aria-hidden className="h-4 w-4 shrink-0 text-slate-400 transition-transform group-open:rotate-180" />
        </summary>
        <dl className="mx-4 divide-y divide-slate-100 border-t border-slate-100 pb-2 text-sm">
          {recarga || !pasaje ? (
            <>
              <Dato nombre="Referencia" valor={<span className="font-mono text-xs">{m.idReferencia}</span>} />
              <Dato nombre="Monto acreditado" valor={formatoDinero(m.monto)} />
            </>
          ) : (
            <>
              {pasaje.estacionRuta && <Dato nombre={pasaje.sistema === 'METROBUS' ? 'Ruta' : 'Estación'} valor={pasaje.estacionRuta} />}
              <Dato nombre="Tarifa base" valor={formatoDinero(pasaje.tarifaBase)} />
              <Dato nombre="Descuento aplicado" valor={pasaje.descuentoAplicado ? `−${formatoDinero(pasaje.descuentoAplicado)}` : formatoDinero(0)} />
              <Dato nombre="Monto cobrado" valor={formatoDinero(pasaje.montoCobrado)} />
            </>
          )}
          <Dato nombre="Saldo resultante" valor={formatoDinero(m.saldoResultante)} />
        </dl>
      </details>
    </li>
  );
}
