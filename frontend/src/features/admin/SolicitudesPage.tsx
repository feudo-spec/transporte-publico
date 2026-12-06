import { FileText } from 'lucide-react';
import { useState } from 'react';
import { Boton } from '../../components/ui/Boton';
import { Campo } from '../../components/ui/Campo';
import { Alerta, Cargar, Vacio } from '../../components/ui/Estados';
import { Confirmacion } from '../../components/ui/Modal';
import { Dato, Pagina, Paginador, Panel } from '../../components/ui/Presentacion';
import { useAvisar } from '../../context/Avisos';
import { useConsulta } from '../../hooks/useConsulta';
import { useEnvio } from '../../hooks/useEnvio';
import { api, mensajeError } from '../../services';
import type { Pagina as Paginado, Solicitud, Tarjeta, TipoBeneficio, Usuario } from '../../types';
import { formatoFechaHora } from '../../utils/fechas';
import { abrirDocumento } from '../beneficios/estados';

interface Pendiente {
  solicitud: Solicitud;
  solicitante: Usuario | null;
  tarjeta: Tarjeta | null;
  tipo: TipoBeneficio | undefined;
}

type Decision = { pendiente: Pendiente; estado: 'APROBADA' | 'RECHAZADA' };

const oNull = <T,>(p: Promise<T>) => p.catch(() => null);

async function cargarPendientes(pagina: number): Promise<Paginado<Pendiente>> {
  const [resultado, tipos] = await Promise.all([api.beneficios.pendientes(pagina), api.beneficios.tipos()]);
  const contenido = await Promise.all(resultado.contenido.map(async (solicitud) => ({
    solicitud,
    solicitante: await oNull(api.usuarios.obtener(solicitud.idUsuario)),
    tarjeta: await oNull(api.tarjetas.obtener(solicitud.idTarjeta)),
    tipo: tipos.find((t) => t.idTipoBeneficio === solicitud.tipoBeneficio.idTipoBeneficio),
  })));
  return { ...resultado, contenido };
}

const nombreDe = (p: Pendiente) => (p.solicitante ? `${p.solicitante.nombres} ${p.solicitante.apellidos}` : 'Usuario no disponible');

export function SolicitudesPage() {
  const [pagina, setPagina] = useState(0);
  const consulta = useConsulta(() => cargarPendientes(pagina), [pagina]);
  const [decision, setDecision] = useState<Decision | null>(null);
  const [motivo, setMotivo] = useState('');
  const [faltaMotivo, setFaltaMotivo] = useState(false);
  const [errorDocumento, setErrorDocumento] = useState('');
  const envio = useEnvio();
  const avisar = useAvisar();

  const abrir = (d: Decision) => {
    envio.limpiar();
    setMotivo('');
    setFaltaMotivo(false);
    setDecision(d);
  };

  const resolver = ({ pendiente, estado }: Decision) => {
    if (estado === 'RECHAZADA' && !motivo.trim()) {
      setFaltaMotivo(true);
      return;
    }
    envio.ejecutar(async () => {
      await api.beneficios.resolver(
        pendiente.solicitud.idSolicitud,
        estado === 'APROBADA' ? { estado } : { estado, motivoRechazo: motivo.trim() },
      );
      setDecision(null);
      avisar(estado === 'APROBADA' ? 'Solicitud aprobada' : 'Solicitud rechazada');
      // la lista se corre al resolver una; se vuelve al inicio para no quedar en una página vacía
      if (pagina === 0) consulta.recargar();
      else setPagina(0);
    });
  };

  return (
    <Pagina titulo="Solicitudes pendientes" descripcion="Revisa el documento de soporte y resuelve cada solicitud, de la más antigua a la más reciente.">
      {errorDocumento && <Alerta>{errorDocumento}</Alerta>}
      <Cargar consulta={consulta}>
        {(resultado) => resultado.contenido.length === 0 ? <Vacio>No hay solicitudes pendientes.</Vacio> : (
          <>
            <p role="status" className="text-sm text-slate-600">
              {resultado.totalElementos} {resultado.totalElementos === 1 ? 'pendiente' : 'pendientes'}
            </p>
            <ul className="grid gap-4 md:grid-cols-2">
              {resultado.contenido.map((p) => {
                const s = p.solicitud;
                return (
                  <li key={s.idSolicitud}>
                    <Panel className="flex h-full flex-col gap-3">
                      <h2 className="font-semibold">{nombreDe(p)}</h2>
                      <dl className="divide-y divide-slate-100 text-sm">
                        <Dato nombre="Cédula" valor={p.solicitante?.cedula ?? '—'} />
                        <Dato nombre="Tarjeta" valor={p.tarjeta?.numeroTarjeta ?? `#${s.idTarjeta}`} />
                        <Dato nombre="Beneficio" valor={`${s.tipoBeneficio.nombre} (${s.tipoBeneficio.porcentajeDescuento}%)`} />
                        <Dato nombre="Enviada" valor={formatoFechaHora(s.fechaSolicitud)} />
                        {p.tipo && <Dato nombre="Requisitos" valor={p.tipo.requisitos} />}
                      </dl>
                      <Boton variante="secundario" onClick={() => {
                        setErrorDocumento('');
                        abrirDocumento(s).catch((e) => setErrorDocumento(mensajeError(e)));
                      }}>
                        <FileText aria-hidden className="h-4 w-4" /> Ver documento
                      </Boton>
                      <div className="mt-auto grid grid-cols-2 gap-2">
                        <Boton onClick={() => abrir({ pendiente: p, estado: 'APROBADA' })}>Aprobar</Boton>
                        <Boton variante="secundario" onClick={() => abrir({ pendiente: p, estado: 'RECHAZADA' })}>Rechazar</Boton>
                      </div>
                    </Panel>
                  </li>
                );
              })}
            </ul>
            <Paginador pagina={resultado.pagina} totalPaginas={resultado.totalPaginas} alCambiar={setPagina} />
          </>
        )}
      </Cargar>

      {decision && (
        <Confirmacion
          titulo={decision.estado === 'APROBADA' ? 'Aprobar solicitud' : 'Rechazar solicitud'}
          accion={decision.estado === 'APROBADA' ? 'Aprobar' : 'Rechazar'}
          peligro={decision.estado === 'RECHAZADA'}
          enviando={envio.enviando} error={envio.error}
          alCerrar={() => setDecision(null)} alConfirmar={() => resolver(decision)}
        >
          <p><strong>{nombreDe(decision.pendiente)}</strong> · {decision.pendiente.solicitud.tipoBeneficio.nombre}</p>
          {decision.estado === 'APROBADA' ? (
            <p>
              Se aplicará un {decision.pendiente.solicitud.tipoBeneficio.porcentajeDescuento}% de descuento a la tarjeta
              {decision.pendiente.tipo && ` durante ${decision.pendiente.tipo.vigenciaMeses} meses`}.
            </p>
          ) : (
            <Campo
              etiqueta="Motivo del rechazo" maxLength={300} value={motivo} onChange={(e) => setMotivo(e.target.value)}
              error={faltaMotivo && !motivo.trim() ? 'Indica el motivo' : undefined}
            />
          )}
        </Confirmacion>
      )}
    </Pagina>
  );
}
