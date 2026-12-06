import { datosDelToken, leerTokens } from '../../services/sesionGuardada';
import type { Tarjeta } from '../../types';
import { aFechaLocal } from '../../utils/fechas';
import { Insignia } from '../ui/Presentacion';

// el alias no existe en el modelo de datos: se guarda en este navegador, aparte para cada usuario
function claveAlias() {
  const tokens = leerTokens();
  try {
    return `alias-tarjetas:${tokens ? datosDelToken(tokens.accessToken).idUsuario : ''}`;
  } catch {
    return 'alias-tarjetas:';
  }
}

function leerAlias(): Record<string, string> {
  try {
    return JSON.parse(localStorage.getItem(claveAlias()) ?? '{}') as Record<string, string>;
  } catch {
    return {};
  }
}

export const aliasDe = (t: Tarjeta) => leerAlias()[t.numeroTarjeta];

export function guardarAlias(t: Tarjeta, alias: string) {
  const todos = leerAlias();
  if (alias.trim()) todos[t.numeroTarjeta] = alias.trim();
  else delete todos[t.numeroTarjeta];
  try {
    localStorage.setItem(claveAlias(), JSON.stringify(todos));
  } catch {
    // sin almacenamiento no se guarda el alias
  }
}

export const esEspecial = (t: Tarjeta) => t.fechaVencimiento !== null;

export const vencida = (t: Tarjeta) => !!t.fechaVencimiento && t.fechaVencimiento < aFechaLocal(new Date());

/** Puede recibir recargas y pagar pasajes. */
export const operable = (t: Tarjeta) => t.estado === 'ACTIVA' && !vencida(t);

export const etiquetaTarjeta = (t: Tarjeta) => aliasDe(t) || `Tarjeta ${t.numeroTarjeta}`;

export const agruparNumero = (numero: string) => numero.replace(/(.{4})(?=.)/g, '$1 ');

export function EstadoInsignia({ tarjeta }: { tarjeta: Tarjeta }) {
  if (vencida(tarjeta)) return <Insignia tono="gris">Vencida</Insignia>;
  return <Insignia tono={tarjeta.estado === 'ACTIVA' ? 'verde' : 'rojo'}>{tarjeta.estado === 'ACTIVA' ? 'Activa' : 'Bloqueada'}</Insignia>;
}
