import { Link } from 'react-router';
import { agruparNumero, EstadoInsignia } from '../../components/tarjetas/utilidades';
import { ListaMovimientos } from '../../components/transacciones/ListaMovimientos';
import { Cargar, Vacio } from '../../components/ui/Estados';
import { Modal } from '../../components/ui/Modal';
import { useConsulta } from '../../hooks/useConsulta';
import { api } from '../../services';
import type { MiembroFamiliar, UUID } from '../../types';
import { formatoDinero } from '../../utils/dinero';

export function ActividadMiembroModal({ grupoId, miembro, alCerrar }: {
  grupoId: UUID; miembro: MiembroFamiliar; alCerrar(): void;
}) {
  const consulta = useConsulta(() => api.familias.actividad(grupoId, miembro.usuarioId));
  return (
    <Modal titulo={`Actividad de ${miembro.nombre}`} alCerrar={alCerrar}>
      <Cargar consulta={consulta}>
        {({ tarjetas, movimientos }) => tarjetas.length === 0 ? <Vacio>No tiene tarjetas asociadas.</Vacio> : (
          <div className="space-y-4">
            <ul className="space-y-2">
              {tarjetas.map((t) => (
                <li key={t.id} className="rounded-xl bg-sky-50 p-3">
                  <div className="flex items-center justify-between gap-2">
                    <span className="font-mono text-sm">{agruparNumero(t.numeroTarjeta)}</span>
                    <EstadoInsignia estado={t.estado} />
                  </div>
                  <div className="mt-1 flex items-end justify-between gap-2">
                    <span className="text-xl font-bold tabular-nums">{formatoDinero(t.saldo)}</span>
                    {t.estado === 'ACTIVA' && (
                      <Link to={`/recargar?tarjeta=${t.id}`} className="text-sm font-semibold text-teal-800 underline">Recargar</Link>
                    )}
                  </div>
                </li>
              ))}
            </ul>
            <h3 className="font-semibold">Últimos movimientos</h3>
            <ListaMovimientos movimientos={movimientos} />
          </div>
        )}
      </Cargar>
    </Modal>
  );
}
