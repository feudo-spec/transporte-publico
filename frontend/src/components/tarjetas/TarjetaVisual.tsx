import { GraduationCap, Lock } from 'lucide-react';
import type { Tarjeta } from '../../types';
import { formatoDinero } from '../../utils/dinero';
import { formatoFecha } from '../../utils/fechas';
import { agruparNumero, esEspecial, etiquetaTarjeta, operable, vencida } from './utilidades';

export function TarjetaVisual({ tarjeta }: { tarjeta: Tarjeta }) {
  const activa = operable(tarjeta);
  return (
    <section
      aria-label={etiquetaTarjeta(tarjeta)}
      className={`relative overflow-hidden rounded-2xl bg-linear-to-br p-5 text-white shadow-lg ${activa ? 'from-sky-800 to-teal-600' : 'from-slate-700 to-slate-500'}`}
    >
      <div aria-hidden className="absolute -top-16 -right-12 h-52 w-52 rounded-full bg-white/10" />
      <div className="flex justify-between gap-2 border-b border-white/40 pb-2 text-[11px] font-semibold tracking-wide uppercase">
        <span>{esEspecial(tarjeta) ? 'Tarjeta especial' : 'Tarjeta de transporte público'}</span><span>Panamá</span>
      </div>
      <p className="mt-6 font-mono text-2xl tracking-widest">{agruparNumero(tarjeta.numeroTarjeta)}</p>
      {tarjeta.fechaVencimiento && (
        <p className="mt-1 text-xs text-sky-100">{vencida(tarjeta) ? 'Venció' : 'Vence'} el {formatoFecha(tarjeta.fechaVencimiento)}</p>
      )}
      <div className="mt-5 flex flex-wrap items-end justify-between gap-3">
        <div aria-live="polite">
          <p className="text-xs tracking-wide text-sky-100 uppercase">Saldo disponible</p>
          <p className="text-4xl font-bold tabular-nums">{formatoDinero(tarjeta.saldo)} <span className="text-base font-medium">USD</span></p>
        </div>
        {!activa ? (
          <p className="flex items-center gap-2 rounded-lg bg-rose-700 px-3 py-2 text-xs font-semibold uppercase">
            <Lock aria-hidden className="h-4 w-4" /> {vencida(tarjeta) ? 'Vencida' : 'Bloqueada'}
          </p>
        ) : (
          <p className="flex items-center gap-2 rounded-lg bg-teal-950/50 px-3 py-2 text-xs font-semibold uppercase">
            <GraduationCap aria-hidden className="h-5 w-5" />
            {tarjeta.porcentajeDescuento ? `Descuento ${tarjeta.porcentajeDescuento}%` : 'Sin descuento'}
          </p>
        )}
      </div>
    </section>
  );
}
