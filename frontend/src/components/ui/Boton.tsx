import { Loader2 } from 'lucide-react';
import type { ButtonHTMLAttributes } from 'react';

const VARIANTES = {
  primario: 'bg-teal-700 text-white hover:bg-teal-800',
  secundario: 'bg-white text-teal-800 ring-2 ring-inset ring-teal-700 hover:bg-teal-50',
  peligro: 'bg-rose-700 text-white hover:bg-rose-800',
  texto: 'text-teal-800 hover:bg-teal-50',
  textoPeligro: 'text-rose-700 hover:bg-rose-50',
};

interface Props extends ButtonHTMLAttributes<HTMLButtonElement> {
  variante?: keyof typeof VARIANTES;
  cargando?: boolean;
}

export function Boton({ variante = 'primario', cargando, disabled, className = '', children, type = 'button', ...resto }: Props) {
  return (
    <button
      type={type}
      disabled={disabled || cargando}
      aria-busy={cargando}
      className={`inline-flex min-h-11 items-center justify-center gap-2 rounded-xl px-4 py-2 text-sm font-semibold transition-colors disabled:cursor-not-allowed disabled:opacity-50 ${VARIANTES[variante]} ${className}`}
      {...resto}
    >
      {cargando && <Loader2 aria-hidden className="h-4 w-4 animate-spin" />}
      {children}
    </button>
  );
}
