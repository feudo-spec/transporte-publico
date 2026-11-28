import { useId, type InputHTMLAttributes, type ReactNode, type SelectHTMLAttributes } from 'react';

const CONTROL =
  'mt-1 block w-full min-w-0 rounded-lg border bg-white px-3 py-2.5 text-base text-slate-900 disabled:bg-slate-100 disabled:text-slate-500';

interface Comun {
  etiqueta: string;
  error?: string;
  ayuda?: ReactNode;
}

function Envoltura({ id, etiqueta, error, ayuda, children }: Comun & { id: string; children: ReactNode }) {
  return (
    <div className="min-w-0">
      <label htmlFor={id} className="text-sm font-medium text-slate-700">{etiqueta}</label>
      {children}
      {(error || ayuda) && (
        <p id={`${id}-nota`} className={`mt-1 text-xs ${error ? 'font-medium text-rose-700' : 'text-slate-500'}`}>
          {error || ayuda}
        </p>
      )}
    </div>
  );
}

const accesibilidad = (id: string, error?: string, ayuda?: ReactNode) => ({
  id,
  'aria-invalid': !!error,
  'aria-describedby': error || ayuda ? `${id}-nota` : undefined,
  className: `${CONTROL} ${error ? 'border-rose-500' : 'border-slate-300'}`,
});

export function Campo({ etiqueta, error, ayuda, ...resto }: Comun & InputHTMLAttributes<HTMLInputElement>) {
  const id = useId();
  return (
    <Envoltura id={id} etiqueta={etiqueta} error={error} ayuda={ayuda}>
      <input {...resto} {...accesibilidad(id, error, ayuda)} />
    </Envoltura>
  );
}

export function Selector({ etiqueta, error, ayuda, children, ...resto }: Comun & SelectHTMLAttributes<HTMLSelectElement>) {
  const id = useId();
  return (
    <Envoltura id={id} etiqueta={etiqueta} error={error} ayuda={ayuda}>
      <select {...resto} {...accesibilidad(id, error, ayuda)}>{children}</select>
    </Envoltura>
  );
}
