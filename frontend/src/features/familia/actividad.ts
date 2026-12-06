import { api } from '../../services';
import type { ActividadMiembro, UUID } from '../../types';

/** Lo que el titular ve de un dependiente, armado con los endpoints que ya validan que sea su titular. */
export async function cargarActividad(usuarioId: UUID): Promise<ActividadMiembro> {
  const [deFamilia, recargas] = await Promise.all([api.tarjetas.familia(), api.recargas.delUsuario(usuarioId)]);
  const tarjetas = deFamilia.filter((t) => t.usuarioId === usuarioId);
  const paginas = await Promise.all(tarjetas.map((t) => api.transacciones.listar({ tarjeta: t.idTarjeta, tamano: 10 })));
  const movimientos = paginas
    .flatMap((p) => p.contenido)
    .sort((a, b) => b.fechaHora.localeCompare(a.fechaHora))
    .slice(0, 10);
  return { tarjetas, movimientos, recargas: recargas.slice(0, 10) };
}
