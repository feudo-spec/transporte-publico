import { FileText } from 'lucide-react';
import { useState } from 'react';
import { Boton } from '../../components/ui/Boton';
import { Alerta, Cargar, Vacio } from '../../components/ui/Estados';
import { Pagina, Panel } from '../../components/ui/Presentacion';
import { useConsulta } from '../../hooks/useConsulta';
import { api, mensajeError } from '../../services';
import type { TipoBeneficio } from '../../types';
import { formatoFecha } from '../../utils/fechas';
import { abrirDocumento, EstadoSolicitudInsignia } from './estados';
import { SolicitarModal } from './SolicitarModal';

export function BeneficiosPage() {
  const consulta = useConsulta(async () => {
    const [tipos, solicitudes, tarjetas] = await Promise.all([
      api.beneficios.tipos(), api.beneficios.misSolicitudes(), api.tarjetas.listar(),
    ]);
    return { tipos, solicitudes, tarjetas };
  });
  const [solicitando, setSolicitando] = useState<TipoBeneficio | null>(null);
  const [errorDocumento, setErrorDocumento] = useState('');

  return (
    <Pagina titulo="Beneficios y descuentos" descripcion="Solicita un beneficio para una de tus tarjetas adjuntando tu documento de soporte.">
      <Cargar consulta={consulta}>
        {({ tipos, solicitudes, tarjetas }) => {
          const numero = (id: number) => tarjetas.find((t) => t.idTarjeta === id)?.numeroTarjeta ?? `#${id}`;
          return (
            <>
              <section className="space-y-3">
                <h2 className="font-semibold">Catálogo</h2>
                <ul className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">
                  {tipos.map((t) => (
                    <li key={t.idTipoBeneficio}>
                      <Panel className="flex h-full flex-col gap-3">
                        <div className="flex items-start justify-between gap-2">
                          <h3 className="font-bold text-sky-950">{t.nombre}</h3>
                          <span className="rounded-lg bg-teal-700 px-2 py-1 text-sm font-bold text-white">{t.porcentajeDescuento}%</span>
                        </div>
                        <div className="text-sm">
                          <p className="font-semibold">Requisitos</p>
                          <p className="mt-1 text-slate-600">{t.requisitos}</p>
                        </div>
                        <p className="text-sm"><span className="font-semibold">Vigencia:</span> {t.vigenciaMeses} meses desde la aprobación</p>
                        <Boton className="mt-auto" onClick={() => setSolicitando(t)}>Solicitar</Boton>
                      </Panel>
                    </li>
                  ))}
                </ul>
              </section>

              <section className="space-y-3">
                <h2 className="font-semibold">Mis solicitudes</h2>
                {errorDocumento && <Alerta>{errorDocumento}</Alerta>}
                {solicitudes.length === 0 ? <Vacio>Todavía no has solicitado beneficios.</Vacio> : (
                  <ul className="space-y-3">
                    {solicitudes.map((s) => (
                      <li key={s.idSolicitud}>
                        <Panel>
                          <div className="flex flex-wrap items-center justify-between gap-2">
                            <p className="font-semibold">{s.tipoBeneficio.nombre} · {s.tipoBeneficio.porcentajeDescuento}%</p>
                            <EstadoSolicitudInsignia solicitud={s} />
                          </div>
                          <p className="mt-1 text-sm text-slate-600">Tarjeta {numero(s.idTarjeta)} · enviada el {formatoFecha(s.fechaSolicitud)}</p>
                          {s.asignacion && (
                            <p className="text-sm text-emerald-800">Vigente del {formatoFecha(s.asignacion.fechaInicio)} al {formatoFecha(s.asignacion.fechaFin)}</p>
                          )}
                          {s.motivoRechazo && <p className="text-sm text-rose-800">Motivo: {s.motivoRechazo}</p>}
                          <Boton variante="texto" className="mt-1 px-0" onClick={() => {
                            setErrorDocumento('');
                            abrirDocumento(s).catch((e) => setErrorDocumento(mensajeError(e)));
                          }}>
                            <FileText aria-hidden className="h-4 w-4" /> Ver documento
                          </Boton>
                        </Panel>
                      </li>
                    ))}
                  </ul>
                )}
              </section>

              {solicitando && (
                <SolicitarModal
                  tipo={solicitando} tarjetas={tarjetas} solicitudes={solicitudes}
                  alCerrar={() => setSolicitando(null)} alEnviar={() => { setSolicitando(null); consulta.recargar(); }}
                />
              )}
            </>
          );
        }}
      </Cargar>
    </Pagina>
  );
}
