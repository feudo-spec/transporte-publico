import type { EstadoTarjeta, Tarjeta } from '../../types';
import { Insignia } from '../ui/Presentacion';

export const etiquetaTarjeta = (t: Tarjeta) => t.alias || `Tarjeta ${t.numeroTarjeta.slice(-4)}`;

export const agruparNumero = (numero: string) => numero.replace(/(.{4})(?=.)/g, '$1 ');

export function EstadoInsignia({ estado }: { estado: EstadoTarjeta }) {
  return <Insignia tono={estado === 'ACTIVA' ? 'verde' : 'rojo'}>{estado}</Insignia>;
}
