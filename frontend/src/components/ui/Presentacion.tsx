import type { ReactNode } from 'react';

export function Pagina({ titulo, descripcion, accion, children }: {
  titulo: string; descripcion?: string; accion?: ReactNode; children: ReactNode;
}) {
  return (
    <div className="space-y-6">
      <header className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="text-2xl font-bold text-sky-950">{titulo}</h1>
          {descripcion && <p className="mt-1 text-sm text-slate-600">{descripcion}</p>}
        </div>
        {accion}
      </header>
      {children}
    </div>
  );
}

export function Panel({ children, className = '' }: { children: ReactNode; className?: string }) {
  return <section className={`rounded-2xl bg-white p-4 shadow-sm ring-1 ring-slate-200 sm:p-5 ${className}`}>{children}</section>;
}

const TONOS = {
  verde: 'bg-emerald-100 text-emerald-800',
  rojo: 'bg-rose-100 text-rose-800',
  ambar: 'bg-amber-100 text-amber-900',
  gris: 'bg-slate-100 text-slate-700',
};

export type Tono = keyof typeof TONOS;

export function Insignia({ tono, children }: { tono: Tono; children: ReactNode }) {
  return <span className={`inline-block rounded-full px-2.5 py-0.5 text-[11px] font-bold uppercase ${TONOS[tono]}`}>{children}</span>;
}

export function Dato({ nombre, valor }: { nombre: string; valor: ReactNode }) {
  return (
    <div className="flex justify-between gap-4 py-2">
      <dt className="text-slate-500">{nombre}</dt>
      <dd className="min-w-0 break-words text-right font-semibold tabular-nums">{valor}</dd>
    </div>
  );
}

/** Grupo de opciones excluyentes con aspecto de control segmentado. */
export function Segmentos<T extends string>({ etiqueta, opciones, valor, alCambiar }: {
  etiqueta: string; opciones: readonly (readonly [NoInfer<T>, string])[]; valor: T; alCambiar(valor: NoInfer<T>): void;
}) {
  return (
    <div role="group" aria-label={etiqueta} className="flex rounded-full bg-white p-1 ring-1 ring-slate-200">
      {opciones.map(([v, texto]) => (
        <button
          key={v} type="button" aria-pressed={valor === v} onClick={() => alCambiar(v)}
          className={`flex-1 rounded-full px-3 py-2 text-sm font-medium ${valor === v ? 'bg-teal-700 text-white' : 'text-slate-600 hover:bg-slate-100'}`}
        >
          {texto}
        </button>
      ))}
    </div>
  );
}

/** Anterior / siguiente para las listas paginadas del backend. */
export function Paginador({ pagina, totalPaginas, alCambiar }: { pagina: number; totalPaginas: number; alCambiar(pagina: number): void }) {
  if (totalPaginas <= 1) return null;
  const boton = 'rounded-xl px-4 py-2 text-sm font-semibold text-teal-800 ring-2 ring-teal-700 ring-inset hover:bg-teal-50 disabled:opacity-40';
  return (
    <nav aria-label="Páginas" className="flex items-center justify-between gap-3">
      <button type="button" className={boton} disabled={pagina === 0} onClick={() => alCambiar(pagina - 1)}>Anterior</button>
      <span className="text-sm text-slate-600">Página {pagina + 1} de {totalPaginas}</span>
      <button type="button" className={boton} disabled={pagina + 1 >= totalPaginas} onClick={() => alCambiar(pagina + 1)}>Siguiente</button>
    </nav>
  );
}
