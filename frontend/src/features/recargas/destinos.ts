import { operable } from '../../components/tarjetas/utilidades';
import { api } from '../../services';
import type { DestinoRecarga } from '../../types';

/** Las tarjetas propias y las de los dependientes, con lo que le queda a cada uno de su límite del mes. */
export async function cargarDestinos(): Promise<DestinoRecarga[]> {
  const [propias, grupo] = await Promise.all([api.tarjetas.listar(), api.familias.miGrupo()]);
  const destinos: DestinoRecarga[] = propias.map((tarjeta) => ({ tarjeta }));
  if (!grupo) return destinos;

  const deDependientes = await api.tarjetas.familia();
  for (const tarjeta of deDependientes) {
    const miembro = grupo.miembros.find((m) => m.usuarioId === tarjeta.usuarioId);
    if (!miembro) continue;
    const limite = miembro.limiteMensualRecarga;
    destinos.push({
      tarjeta,
      dependiente: miembro.nombre ?? miembro.cedula ?? 'Dependiente',
      disponibleMensual: limite == null ? undefined : Math.max(0, limite - (miembro.recargadoEsteMes ?? 0)),
    });
  }
  return destinos;
}

export const recargable = (d: DestinoRecarga) => operable(d.tarjeta);
