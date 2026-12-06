import type { Centavos } from '../types';

export const LIMITE_RECARGA = { minimo: 100, maximo: 10000 } as const;
/** Ninguna tarjeta puede tener más saldo que esto. */
export const SALDO_MAXIMO = 5000;

export const formatoDinero = (c: Centavos) =>
  `$${(c / 100).toLocaleString('en-US', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`;

/** Texto como "12.3" a centavos sin pasar por coma flotante. Devuelve null si no es válido. */
export function textoACentavos(texto: string): Centavos | null {
  const partes = /^(\d{1,6})(?:\.(\d{0,2}))?$/.exec(texto.trim());
  return partes ? Number(partes[1]) * 100 + Number((partes[2] ?? '').padEnd(2, '0')) : null;
}

export const centavosATexto = (c: Centavos) => (c / 100).toFixed(2);

/** Para integrar con los DTO decimales del backend. */
export const deDecimal = (valor: number): Centavos => Math.round(valor * 100);
export const aDecimal = (c: Centavos): number => c / 100;

/** Mismo redondeo (HALF_UP) que tarjetas-service. */
export const calcularDescuento = (base: Centavos, porcentaje: number): Centavos =>
  Math.round((base * porcentaje) / 100);
