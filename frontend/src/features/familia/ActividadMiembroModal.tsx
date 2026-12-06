import { Link } from 'react-router';
import { agruparNumero, EstadoInsignia, operable } from '../../components/tarjetas/utilidades';
import { ListaMovimientos } from '../../components/transacciones/ListaMovimientos';
import { Cargar, Vacio } from '../../components/ui/Estados';
import { Modal } from '../../components/ui/Modal';
import { Insignia } from '../../components/ui/Presentacion';
import { useConsulta } from '../../hooks/useConsulta';
import type { MiembroFamiliar, Recarga } from '../../types';
import { formatoDinero } from '../../utils/dinero';
import { formatoFechaHora } from '../../utils/fechas';
import { cargarActividad } from './actividad';

const TONO_RECARGA = { APROBADA: 'verde', PENDIENTE: 'ambar', RECHAZADA: 'rojo' } as const;

export function ActividadMiembroModal({ miembro, alCerrar }: { miembro: MiembroFamiliar; alCerrar(): void }) {
  const consulta = useConsulta(() => cargarActividad(miembro.usuarioId));
  return (
    <Modal titulo={`Actividad de ${miembro.nombre ?? miembro.cedula ?? 'dependiente'}`} alCerrar={alCerrar}>
      <Cargar consulta={consulta}>
        {({ tarjetas, movimientos, recargas }) => (
          <div className="space-y-5">
            <section className="space-y-2">
              <h3 className="font-semibold">Tarjetas y saldos</h3>
              {tarjetas.length === 0 ? <Vacio>No tiene tarjetas vinculadas.</Vacio> : (
                <ul className="space-y-2">
                  {tarjetas.map((t) => (
                    <li key={t.idTarjeta} className="rounded-xl bg-sky-50 p-3">
                      <div className="flex items-center justify-between gap-2">
                        <span className="font-mono text-sm">{agruparNumero(t.numeroTarjeta)}</span>
                        <EstadoInsignia tarjeta={t} />
                      </div>
                      <div className="mt-1 flex items-end justify-between gap-2">
                        <span className="text-xl font-bold tabular-nums">{formatoDinero(t.saldo)}</span>
                        {operable(t) && <Link to={`/recargar?tarjeta=${t.idTarjeta}`} className="text-sm font-semibold text-teal-800 underline">Recargar</Link>}
                      </div>
                    </li>
                  ))}
                </ul>
              )}
            </section>
            <section className="space-y-2">
              <h3 className="font-semibold">Últimos movimientos</h3>
              <ListaMovimientos movimientos={movimientos} />
            </section>
            <section className="space-y-2">
              <h3 className="font-semibold">Recargas</h3>
              {recargas.length === 0 ? <Vacio>No hay recargas.</Vacio> : (
                <ul className="divide-y divide-slate-100 text-sm">
                  {recargas.map((r) => <FilaRecarga key={r.id} recarga={r} />)}
                </ul>
              )}
            </section>
          </div>
        )}
      </Cargar>
    </Modal>
  );
}

function FilaRecarga({ recarga: r }: { recarga: Recarga }) {
  return (
    <li className="flex items-center justify-between gap-3 py-2">
      <span>
        <span className="block font-semibold tabular-nums">{formatoDinero(r.monto)}</span>
        <span className="block text-xs text-slate-500">{formatoFechaHora(r.fechaSolicitud)}</span>
      </span>
      <Insignia tono={TONO_RECARGA[r.estado]}>{r.estado}</Insignia>
    </li>
  );
}
