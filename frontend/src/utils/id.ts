import type { UUID } from '../types';

/** UUID v4. `crypto.randomUUID` no existe si el prototipo se abre por HTTP desde otro equipo. */
export const nuevoId = (): UUID =>
  crypto.randomUUID?.() ?? '10000000-1000-4000-8000-100000000000'.replace(/[018]/g, (c) =>
    (Number(c) ^ (crypto.getRandomValues(new Uint8Array(1))[0] & (15 >> (Number(c) / 4)))).toString(16));
