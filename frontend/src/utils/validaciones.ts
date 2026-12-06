import { aFechaLocal } from './fechas';

/** Cada regla devuelve el mensaje de error, o cadena vacía si el valor es válido. */
export type Regla = (valor: string) => string;

const patron = (expresion: RegExp, mensaje: string): Regla => (v) =>
  !v.trim() ? 'Campo obligatorio' : expresion.test(v.trim()) ? '' : mensaje;

export const requerido = (maximo: number): Regla => (v) =>
  !v.trim() ? 'Campo obligatorio' : v.trim().length > maximo ? `Máximo ${maximo} caracteres` : '';

export const correo: Regla = (v) =>
  requerido(120)(v) || patron(/^[^\s@]+@[^\s@]+\.[^\s@]+$/, 'Correo no válido')(v);

export const cedula = patron(/^(\d{1,2}|PE|E|N)(-(AV|PI))?-\d{1,4}-\d{1,6}$/i, 'Formato de cédula no válido, p. ej. 8-123-456');

/** Opcional, como en auth-service. */
export const telefono: Regla = (v) => (!v.trim() || /^(\d{3}|\d{4})-?\d{4}$/.test(v.trim()) ? '' : 'Teléfono no válido, p. ej. 6000-0000');

export const password: Regla = (v) => (v.length < 8 || v.length > 72 ? 'Debe tener entre 8 y 72 caracteres' : '');

export const fechaPasada: Regla = (v) =>
  !v ? 'Campo obligatorio' : v >= aFechaLocal(new Date()) || v < '1900-01-01' ? 'Fecha no válida' : '';

export const numeroTarjeta: Regla = (v) =>
  /^\d{8}$/.test(v.replace(/\s/g, '')) ? '' : 'El número debe tener 8 dígitos';

export type Reglas<K extends string> = Partial<Record<K, (valor: string, valores: Record<K, string>) => string>>;

export function validar<K extends string>(valores: Record<K, string>, reglas: Reglas<K>) {
  const errores: Partial<Record<K, string>> = {};
  for (const campo in reglas) {
    const mensaje = reglas[campo]!(valores[campo], valores);
    if (mensaje) errores[campo] = mensaje;
  }
  return errores;
}
