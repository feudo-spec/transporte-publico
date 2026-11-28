import { Check, FileText } from 'lucide-react';
import { useState } from 'react';
import { Boton } from '../../components/ui/Boton';
import { Cargar, Vacio } from '../../components/ui/Estados';
import { Pagina, Panel } from '../../components/ui/Presentacion';
import { useConsulta } from '../../hooks/useConsulta';
import { api } from '../../services';
import type { Beneficio } from '../../types';
import { formatoFecha } from '../../utils/fechas';
import { EstadoSolicitudInsignia, vencida } from './estados';
import { SolicitarModal } from './SolicitarModal';

export function BeneficiosPage() {
  const consulta = useConsulta(async () => {
    const [catalogo, solicitudes] = await Promise.all([api.beneficios.catalogo(), api.beneficios.misSolicitudes()]);
    return { catalogo, solicitudes };
  });
  const [solicitando, setSolicitando] = useState<Beneficio | null>(null);

  return (
    <Pagina titulo="Beneficios y descuentos" descripcion="Solicita un beneficio adjuntando tu documento de soporte.">
      <Cargar consulta={consulta}>
        {({ catalogo, solicitudes }) => (
          <>
            <section className="space-y-3">
              <h2 className="font-semibold">Catálogo</h2>
              <ul className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
                {catalogo.map((b) => {
                  const enCurso = solicitudes.find(
                    (s) => s.beneficioId === b.id && s.estado !== 'RECHAZADO' && !vencida(s),
                  );
                  return (
                    <li key={b.id}>
                      <Panel className="flex h-full flex-col gap-3">
                        <div className="flex items-start justify-between gap-2">
                          <h3 className="font-bold text-sky-950">{b.nombre}</h3>
                          <span className="rounded-lg bg-teal-700 px-2 py-1 text-sm font-bold text-white">{b.porcentajeDescuento}%</span>
                        </div>
                        <p className="text-sm text-slate-600">{b.descripcion}</p>
                        <div className="text-sm">
                          <p className="font-semibold">Requisitos</p>
                          <ul className="mt-1 space-y-1">
                            {b.requisitos.map((r) => (
                              <li key={r} className="flex gap-2"><Check aria-hidden className="mt-0.5 h-4 w-4 shrink-0 text-teal-700" />{r}</li>
                            ))}
                          </ul>
                        </div>
                        <p className="text-sm"><span className="font-semibold">Vigencia:</span> {b.vigenciaMeses} meses desde la aprobación</p>
                        <Boton className="mt-auto" disabled={!!enCurso} onClick={() => setSolicitando(b)}>
                          {!enCurso ? 'Solicitar' : enCurso.estado === 'PENDIENTE' ? 'En revisión' : 'Beneficio activo'}
                        </Boton>
                      </Panel>
                    </li>
                  );
                })}
              </ul>
            </section>

            <section className="space-y-3">
              <h2 className="font-semibold">Mis solicitudes</h2>
              {solicitudes.length === 0 ? <Vacio>Todavía no has solicitado beneficios.</Vacio> : (
                <ul className="space-y-3">
                  {solicitudes.map((s) => (
                    <li key={s.id}>
                      <Panel>
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <p className="font-semibold">{s.beneficio.nombre}</p>
                          <EstadoSolicitudInsignia solicitud={s} />
                        </div>
                        <p className="mt-1 text-sm text-slate-600">Enviada el {formatoFecha(s.fechaSolicitud)}</p>
                        <p className="flex items-center gap-1 text-sm break-all text-slate-600">
                          <FileText aria-hidden className="h-4 w-4 shrink-0" /> {s.documento.nombre}
                        </p>
                        {s.vigenteHasta && <p className="text-sm text-emerald-800">Vigente hasta el {formatoFecha(s.vigenteHasta)}</p>}
                        {s.motivoRechazo && <p className="text-sm text-rose-800">Motivo: {s.motivoRechazo}</p>}
                      </Panel>
                    </li>
                  ))}
                </ul>
              )}
            </section>
          </>
        )}
      </Cargar>
      {solicitando && (
        <SolicitarModal
          beneficio={solicitando} alCerrar={() => setSolicitando(null)}
          alEnviar={() => { setSolicitando(null); consulta.recargar(); }}
        />
      )}
    </Pagina>
  );
}
