import type { Tarjeta } from '../../types';
import { formatoDinero } from '../../utils/dinero';
import { etiquetaTarjeta, EstadoInsignia } from './utilidades';

export interface OpcionTarjeta {
  tarjeta: Tarjeta;
  nota?: string;
  deshabilitada?: boolean;
}

export function SelectorTarjeta({ opciones, seleccion, alElegir, deshabilitado }: {
  opciones: OpcionTarjeta[]; seleccion?: number; alElegir(id: number): void; deshabilitado?: boolean;
}) {
  return (
    <fieldset disabled={deshabilitado} className="min-w-0">
      <legend className="mb-1 text-sm font-semibold text-slate-700">Tarjeta</legend>
      <div className="flex gap-2 overflow-x-auto p-1 sm:grid sm:grid-cols-2 xl:grid-cols-3">
        {opciones.map(({ tarjeta: t, nota, deshabilitada }) => (
          <label key={t.idTarjeta} className={`relative w-56 shrink-0 sm:w-auto ${deshabilitada ? 'cursor-not-allowed' : 'cursor-pointer'}`}>
            <input
              type="radio" name="tarjeta" className="peer sr-only"
              checked={t.idTarjeta === seleccion} disabled={deshabilitada} onChange={() => alElegir(t.idTarjeta)}
            />
            <span className="flex h-full flex-col rounded-xl border-2 border-slate-200 bg-white p-3 peer-checked:border-teal-600 peer-checked:bg-teal-50 peer-focus-visible:outline-2 peer-focus-visible:outline-teal-500 peer-disabled:bg-slate-100 peer-disabled:text-slate-500">
              <span className="flex items-start justify-between gap-2 text-sm font-semibold">
                <span className="min-w-0 truncate">{etiquetaTarjeta(t)}</span>
                <EstadoInsignia tarjeta={t} />
              </span>
              <span className="mt-1 font-mono text-xs">{t.numeroTarjeta}</span>
              <span className="text-lg font-bold tabular-nums">{formatoDinero(t.saldo)}</span>
              {nota && <span className="text-xs text-slate-600">{nota}</span>}
            </span>
          </label>
        ))}
      </div>
    </fieldset>
  );
}
