import { X } from 'lucide-react';
import { useEffect, useId, useRef, type ReactNode } from 'react';
import { Boton } from './Boton';
import { Alerta } from './Estados';

interface Props {
  titulo: string;
  alCerrar(): void;
  /** Impide cerrar mientras hay una operación en curso. */
  bloqueado?: boolean;
  children: ReactNode;
}

/** `<dialog>` nativo: maneja el foco y la tecla Escape. Se monta solo cuando está abierto. */
export function Modal({ titulo, alCerrar, bloqueado, children }: Props) {
  const ref = useRef<HTMLDialogElement>(null);
  const id = useId();

  useEffect(() => {
    const dialogo = ref.current!;
    dialogo.showModal();
    return () => dialogo.close();
  }, []);

  return (
    <dialog
      ref={ref}
      aria-labelledby={id}
      onCancel={(e) => {
        e.preventDefault();
        if (!bloqueado) alCerrar();
      }}
      className="m-auto max-h-[90dvh] w-[calc(100%-2rem)] max-w-md overflow-y-auto rounded-2xl p-5 text-slate-800 shadow-2xl backdrop:bg-slate-900/60"
    >
      <div className="mb-4 flex items-start justify-between gap-3">
        <h2 id={id} className="text-lg font-bold text-sky-950">{titulo}</h2>
        <button type="button" aria-label="Cerrar" disabled={bloqueado} onClick={alCerrar} className="rounded p-1 disabled:opacity-40">
          <X aria-hidden className="h-5 w-5" />
        </button>
      </div>
      {children}
    </dialog>
  );
}

interface PropsConfirmacion extends Omit<Props, 'bloqueado'> {
  accion: string;
  alConfirmar(): void;
  enviando: boolean;
  error?: string;
  peligro?: boolean;
}

export function Confirmacion({ accion, alConfirmar, enviando, error, peligro, children, ...modal }: PropsConfirmacion) {
  return (
    <Modal {...modal} bloqueado={enviando}>
      <div className="space-y-3 text-sm">{children}</div>
      {error && <Alerta className="mt-3">{error}</Alerta>}
      <div className="mt-5 flex flex-col-reverse gap-2 sm:flex-row sm:justify-end">
        <Boton variante="secundario" disabled={enviando} onClick={modal.alCerrar}>Cancelar</Boton>
        <Boton variante={peligro ? 'peligro' : 'primario'} cargando={enviando} onClick={alConfirmar}>{accion}</Boton>
      </div>
    </Modal>
  );
}
