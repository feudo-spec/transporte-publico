import { useState, type FormEvent } from 'react';
import { validar, type Reglas } from '../utils/validaciones';

/** Estado y validación de formularios de texto. Los errores aparecen tras el primer envío. */
export function useFormulario<K extends string>(inicial: Record<K, string>, reglas: Reglas<NoInfer<K>>) {
  const [valores, setValores] = useState(inicial);
  const [intentado, setIntentado] = useState(false);
  const errores = validar(valores, reglas);

  return {
    valores,
    campo: (nombre: K) => ({
      name: nombre,
      value: valores[nombre],
      error: intentado ? errores[nombre] : undefined,
      onChange: (e: { target: { value: string } }) => {
        const { value } = e.target;
        setValores((v) => ({ ...v, [nombre]: value }));
      },
    }),
    enviar: (accion: (valores: Record<K, string>) => void) => (e: FormEvent<HTMLFormElement>) => {
      e.preventDefault();
      setIntentado(true);
      if (Object.keys(errores).length === 0) {
        accion(valores);
        return;
      }
      const primero = Object.keys(errores)[0];
      e.currentTarget.querySelector<HTMLElement>(`[name="${primero}"]`)?.focus();
    },
    reiniciar: (nuevos = inicial) => {
      setValores(nuevos);
      setIntentado(false);
    },
  };
}
