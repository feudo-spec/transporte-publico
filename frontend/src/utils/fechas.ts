import type { Fecha, FechaHora } from '../types';

/** Fecha local `YYYY-MM-DD` (toISOString usaría UTC y podría cambiar de día). */
export function aFechaLocal(d: Date): Fecha {
  const dos = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${dos(d.getMonth() + 1)}-${dos(d.getDate())}`;
}

export const formatoFechaHora = (f: FechaHora) =>
  new Date(f).toLocaleString('es-PA', {
    day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit',
  });

export const formatoFecha = (f: FechaHora | Fecha) =>
  new Date(f.length === 10 ? `${f}T00:00` : f).toLocaleDateString('es-PA', {
    day: '2-digit', month: 'short', year: 'numeric',
  });
