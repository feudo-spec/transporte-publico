import { useRef, useState } from 'react';
import { mensajeError } from '../services';

/** Ejecuta una operación evitando envíos dobles y capturando su error. */
export function useEnvio() {
  const [enviando, setEnviando] = useState(false);
  const [error, setError] = useState('');
  const ocupado = useRef(false);

  async function ejecutar(operacion: () => Promise<unknown>) {
    if (ocupado.current) return;
    ocupado.current = true;
    setEnviando(true);
    setError('');
    try {
      await operacion();
    } catch (e) {
      setError(mensajeError(e));
    } finally {
      ocupado.current = false;
      setEnviando(false);
    }
  }

  return { enviando, error, ejecutar, limpiar: () => setError('') };
}
