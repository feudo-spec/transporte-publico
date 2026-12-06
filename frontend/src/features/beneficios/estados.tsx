import { Insignia, type Tono } from '../../components/ui/Presentacion';
import { api } from '../../services';
import type { Solicitud } from '../../types';

const ESTADOS: Record<string, [Tono, string]> = {
  PENDIENTE: ['ambar', 'Pendiente'],
  APROBADA: ['verde', 'Aprobada'],
  RECHAZADA: ['rojo', 'Rechazada'],
  VENCIDO: ['gris', 'Vencido'],
  REVOCADO: ['gris', 'Revocado'],
};

/** Una aprobada muestra el estado de su beneficio si ya no está vigente. */
export function EstadoSolicitudInsignia({ solicitud }: { solicitud: Solicitud }) {
  const asignacion = solicitud.asignacion?.estado;
  const [tono, texto] = ESTADOS[asignacion && asignacion !== 'VIGENTE' ? asignacion : solicitud.estado];
  return <Insignia tono={tono}>{texto}</Insignia>;
}

/** Una tarjeta no admite otra solicitud mientras tenga una pendiente o un beneficio vigente. */
export const ocupaTarjeta = (s: Solicitud) => s.estado === 'PENDIENTE' || s.asignacion?.estado === 'VIGENTE';

/** El documento pide el token, así que se descarga y se abre como blob en otra pestaña. */
export async function abrirDocumento(solicitud: Solicitud) {
  const ventana = window.open('', '_blank');
  try {
    const archivo = await api.beneficios.documento(solicitud);
    const url = URL.createObjectURL(archivo);
    if (ventana) ventana.location.href = url;
    else window.location.assign(url);
    // la otra pestaña ya lo cargó; se libera para no acumular archivos en memoria
    setTimeout(() => URL.revokeObjectURL(url), 60_000);
  } catch (e) {
    ventana?.close();
    throw e;
  }
}
