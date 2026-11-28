import type { Tarjeta, UUID } from '../../types';
import { nuevoId } from '../../utils/id';
import type { TarjetasService } from '../contratos';
import { fallar, responder, usuarioActual } from './comun';
import { db } from './db';

const propias = () => {
  const { idUsuario } = usuarioActual();
  return db.tarjetas.filter((t) => t.usuarioId === idUsuario);
};

export const tarjetas: TarjetasService = {
  listar: () => responder(propias),

  asociar: ({ numeroTarjeta, alias }) =>
    responder(() => {
      const { idUsuario } = usuarioActual();
      if (db.tarjetas.some((t) => t.numeroTarjeta === numeroTarjeta)) {
        fallar('TARJETA_YA_ASOCIADA', 'Esa tarjeta ya está asociada a una cuenta');
      }
      // Como en tarjetas-service, el descuento vigente del usuario aplica a todas sus tarjetas.
      const nueva: Tarjeta = {
        id: nuevoId(), numeroTarjeta, alias, usuarioId: idUsuario, saldo: 0, estado: 'ACTIVA',
        porcentajeDescuento: propias()[0]?.porcentajeDescuento ?? descuentoAprobado(idUsuario),
      };
      db.tarjetas.push(nueva);
      return nueva;
    }, 700),

  saldo: (id) =>
    responder(() => (propias().find((t) => t.id === id) ?? fallar('NO_ENCONTRADO', 'Tarjeta no encontrada')).saldo, 600),
};

function descuentoAprobado(usuarioId: UUID) {
  const ahora = new Date().toISOString();
  const vigente = db.solicitudes.find(
    (s) => s.usuarioId === usuarioId && s.estado === 'APROBADO' && s.vigenteHasta! > ahora,
  );
  return db.beneficios.find((b) => b.id === vigente?.beneficioId)?.porcentajeDescuento ?? 0;
}
