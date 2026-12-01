import { CheckCircle2, X } from 'lucide-react';
import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';

const Contexto = createContext<(mensaje: string) => void>(() => {});

/** Confirmaciones breves de operaciones exitosas. */
export function ProveedorAvisos({ children }: { children: ReactNode }) {
  const [aviso, setAviso] = useState<{ mensaje: string; id: number } | null>(null);
  const avisar = useCallback((mensaje: string) => setAviso({ mensaje, id: Date.now() }), []);

  useEffect(() => {
    if (!aviso) return;
    const t = setTimeout(() => setAviso(null), 4000);
    return () => clearTimeout(t);
  }, [aviso]);

  return (
    <Contexto.Provider value={avisar}>
      {children}
      <div role="status" className="pointer-events-none fixed inset-x-4 bottom-20 z-50 flex justify-center lg:bottom-6">
        {aviso && (
          <div className="pointer-events-auto flex items-center gap-3 rounded-xl bg-slate-900 px-4 py-3 text-sm text-white shadow-xl">
            <CheckCircle2 aria-hidden className="h-5 w-5 shrink-0 text-emerald-400" />
            {aviso.mensaje}
            <button type="button" aria-label="Cerrar aviso" onClick={() => setAviso(null)}>
              <X aria-hidden className="h-4 w-4" />
            </button>
          </div>
        )}
      </div>
    </Contexto.Provider>
  );
}

export const useAvisar = () => useContext(Contexto);
