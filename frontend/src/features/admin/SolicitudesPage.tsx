import { FileText } from 'lucide-react';
import { useState } from 'react';
import { Boton } from '../../components/ui/Boton';
import { Campo } from '../../components/ui/Campo';
import { Cargar, Vacio } from '../../components/ui/Estados';
import { Confirmacion } from '../../components/ui/Modal';
import { Dato, Pagina, Panel } from '../../components/ui/Presentacion';
import { useAvisar } from '../../context/Avisos';
import { useConsulta } from '../../hooks/useConsulta';
import { useEnvio } from '../../hooks/useEnvio';
import { api } from '../../services';
import type { SolicitudDetallada } from '../../types';
import { formatoFecha } from '../../utils/fechas';

type Decision = { solicitud: SolicitudDetallada; estado: 'APROBADO' | 'RECHAZADO' };

export function SolicitudesPage() {
  const consulta = useConsulta(() => api.beneficios.pendientes());
  const [decision, setDecision] = useState<Decision | null>(null);
  const [motivo, setMotivo] = useState('');
  const [faltaMotivo, setFaltaMotivo] = useState(false);
  const envio = useEnvio();
  const avisar = useAvisar();

  const abrir = (d: Decision) => {
    envio.limpiar();
    setMotivo('');
    setFaltaMotivo(false);
    setDecision(d);
  };

  const resolver = ({ solicitud, estado }: Decision) => {
    if (estado === 'RECHAZADO' && !motivo.trim()) {
      setFaltaMotivo(true);
      return;
    }
    envio.ejecutar(async () => {
      await api.beneficios.resolver(
        solicitud.id,
        estado === 'APROBADO' ? { estado } : { estado, motivoRechazo: motivo.trim() },
      );
      setDecision(null);
      avisar(estado === 'APROBADO' ? 'Solicitud aprobada' : 'Solicitud rechazada');
      consulta.recargar();
    });
  };

  return (
    <Pagina titulo="Solicitudes pendientes" descripcion="Revisa y resuelve las solicitudes de beneficios.">
      <Cargar consulta={consulta}>
        {(solicitudes) => solicitudes.length === 0 ? <Vacio>No hay solicitudes pendientes.</Vacio> : (
          <ul className="grid gap-4 md:grid-cols-2">
            {solicitudes.map((s) => (
              <li key={s.id}>
                <Panel className="flex h-full flex-col gap-3">
                  <h2 className="font-semibold">{s.solicitante.nombre}</h2>
                  <dl className="divide-y divide-slate-100 text-sm">
                    <Dato nombre="Cédula" valor={s.solicitante.cedula} />
                    <Dato nombre="Beneficio" valor={`${s.beneficio.nombre} (${s.beneficio.porcentajeDescuento}%)`} />
                    <Dato nombre="Enviada" valor={formatoFecha(s.fechaSolicitud)} />
                    <Dato nombre="Requisitos" valor={s.beneficio.requisitos.join('; ')} />
                  </dl>
                  <div className="flex items-start gap-2 rounded-lg bg-slate-50 p-3 text-sm">
                    <FileText aria-hidden className="h-5 w-5 shrink-0 text-sky-800" />
                    <div className="min-w-0">
                      <p className="break-all">{s.documento.nombre} · {Math.max(1, Math.round(s.documento.tamanoBytes / 1024))} KB</p>
                      {s.documento.url
                        ? <a href={s.documento.url} target="_blank" rel="noreferrer" className="font-semibold text-teal-800 underline">Ver documento</a>
                        : <p className="text-xs text-slate-500">Dato de ejemplo, sin archivo.</p>}
                    </div>
                  </div>
                  <div className="mt-auto grid grid-cols-2 gap-2">
                    <Boton onClick={() => abrir({ solicitud: s, estado: 'APROBADO' })}>Aprobar</Boton>
                    <Boton variante="secundario" onClick={() => abrir({ solicitud: s, estado: 'RECHAZADO' })}>Rechazar</Boton>
                  </div>
                </Panel>
              </li>
            ))}
          </ul>
        )}
      </Cargar>

      {decision && (
        <Confirmacion
          titulo={decision.estado === 'APROBADO' ? 'Aprobar solicitud' : 'Rechazar solicitud'}
          accion={decision.estado === 'APROBADO' ? 'Aprobar' : 'Rechazar'}
          peligro={decision.estado === 'RECHAZADO'}
          enviando={envio.enviando} error={envio.error}
          alCerrar={() => setDecision(null)} alConfirmar={() => resolver(decision)}
        >
          <p><strong>{decision.solicitud.solicitante.nombre}</strong> · {decision.solicitud.beneficio.nombre}</p>
          {decision.estado === 'APROBADO' ? (
            <p>Se aplicará un {decision.solicitud.beneficio.porcentajeDescuento}% de descuento a sus tarjetas durante {decision.solicitud.beneficio.vigenciaMeses} meses.</p>
          ) : (
            <Campo
              etiqueta="Motivo del rechazo" maxLength={200} value={motivo} onChange={(e) => setMotivo(e.target.value)}
              error={faltaMotivo && !motivo.trim() ? 'Indica el motivo' : undefined}
            />
          )}
        </Confirmacion>
      )}
    </Pagina>
  );
}
