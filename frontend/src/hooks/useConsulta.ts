import { useCallback, useEffect, useState, type DependencyList } from 'react';
import { mensajeError } from '../services';

export interface Consulta<T> {
  datos?: T;
  error?: string;
  cargando: boolean;
  recargar(): void;
}

/** Lectura asíncrona que descarta las respuestas que llegan tarde. */
export function useConsulta<T>(pedir: () => Promise<T>, dependencias: DependencyList = []): Consulta<T> {
  const [estado, setEstado] = useState<Omit<Consulta<T>, 'recargar'>>({ cargando: true });
  const [version, setVersion] = useState(0);
  const recargar = useCallback(() => setVersion((v) => v + 1), []);

  useEffect(() => {
    let vigente = true;
    setEstado((e) => ({ datos: e.datos, cargando: true }));
    pedir().then(
      (datos) => vigente && setEstado({ datos, cargando: false }),
      (e) => vigente && setEstado({ error: mensajeError(e), cargando: false }),
    );
    return () => { vigente = false; };
    // `pedir` cambia en cada render; las dependencias reales las indica quien llama.
  }, [...dependencias, version]);

  return { ...estado, recargar };
}
