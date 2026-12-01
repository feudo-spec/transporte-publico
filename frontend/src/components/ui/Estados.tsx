import { AlertCircle, Inbox, Loader2 } from 'lucide-react';
import type { ReactNode } from 'react';
import type { Consulta } from '../../hooks/useConsulta';
import { Boton } from './Boton';

export function Cargando({ texto = 'Cargando…' }: { texto?: string }) {
  return (
    <p role="status" className="flex items-center justify-center gap-2 py-10 text-sm text-slate-500">
      <Loader2 aria-hidden className="h-5 w-5 animate-spin" /> {texto}
    </p>
  );
}

export function Alerta({ children, className = '' }: { children: ReactNode; className?: string }) {
  return (
    <div role="alert" className={`flex gap-2 rounded-xl bg-rose-50 p-3 text-sm text-rose-800 ${className}`}>
      <AlertCircle aria-hidden className="h-5 w-5 shrink-0" />
      <div>{children}</div>
    </div>
  );
}

export function Vacio({ children }: { children: ReactNode }) {
  return (
    <div className="flex flex-col items-center gap-2 rounded-2xl border-2 border-dashed border-slate-300 p-8 text-center text-sm text-slate-600">
      <Inbox aria-hidden className="h-8 w-8 text-slate-400" />
      {children}
    </div>
  );
}

/** Muestra carga o error y entrega los datos cuando ya existen. */
export function Cargar<T>({ consulta, children }: { consulta: Consulta<T>; children: (datos: T) => ReactNode }) {
  if (consulta.error) {
    return (
      <Alerta>
        {consulta.error}{' '}
        <Boton variante="texto" onClick={consulta.recargar}>Reintentar</Boton>
      </Alerta>
    );
  }
  return consulta.datos === undefined ? <Cargando /> : <>{children(consulta.datos)}</>;
}
