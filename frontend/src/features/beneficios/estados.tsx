import { Insignia, type Tono } from '../../components/ui/Presentacion';
import type { SolicitudBeneficio } from '../../types';

export const vencida = (s: SolicitudBeneficio) => s.estado === 'APROBADO' && s.vigenteHasta! <= new Date().toISOString();

const ESTADOS: Record<SolicitudBeneficio['estado'], [Tono, string]> = {
  PENDIENTE: ['ambar', 'Pendiente'],
  APROBADO: ['verde', 'Aprobado'],
  RECHAZADO: ['rojo', 'Rechazado'],
};

export function EstadoSolicitudInsignia({ solicitud }: { solicitud: SolicitudBeneficio }) {
  const [tono, texto] = vencida(solicitud) ? (['gris', 'Vencido'] as const) : ESTADOS[solicitud.estado];
  return <Insignia tono={tono}>{texto}</Insignia>;
}
