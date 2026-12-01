import { Plus, ShieldCheck, Trash2 } from 'lucide-react';
import { useState } from 'react';
import { Boton } from '../../components/ui/Boton';
import { Cargar, Vacio } from '../../components/ui/Estados';
import { Confirmacion } from '../../components/ui/Modal';
import { Pagina, Panel } from '../../components/ui/Presentacion';
import { useAvisar } from '../../context/Avisos';
import { useConsulta } from '../../hooks/useConsulta';
import { useEnvio } from '../../hooks/useEnvio';
import { api } from '../../services';
import type { MetodoPago } from '../../types';
import { formatoFecha } from '../../utils/fechas';
import { AgregarMetodoModal } from './AgregarMetodoModal';
import { TIPOS_METODO } from './metodos';

export function MetodosPagoPage() {
  const consulta = useConsulta(() => api.recargas.metodosPago());
  const [agregando, setAgregando] = useState(false);
  const [porEliminar, setPorEliminar] = useState<MetodoPago | null>(null);
  const envio = useEnvio();
  const avisar = useAvisar();

  return (
    <Pagina
      titulo="Métodos de pago"
      descripcion="Se guardan como token: solo ves el alias y los últimos 4 dígitos."
      accion={<Boton onClick={() => setAgregando(true)}><Plus aria-hidden className="h-4 w-4" /> Agregar método</Boton>}
    >
      <Cargar consulta={consulta}>
        {(metodos) => metodos.length === 0 ? <Vacio>No tienes métodos de pago. Agrega uno para recargar en línea.</Vacio> : (
          <ul className="grid gap-3 md:grid-cols-2">
            {metodos.map((m) => {
              const { nombre, icono: Icono } = TIPOS_METODO[m.tipo];
              return (
                <li key={m.id}>
                  <Panel className="flex items-center gap-3">
                    <Icono aria-hidden className="h-8 w-8 shrink-0 text-sky-800" />
                    <div className="min-w-0 flex-1">
                      <p className="truncate font-semibold">{m.alias}</p>
                      <p className="text-sm text-slate-600">{nombre} •••• {m.referencia.slice(-4)}</p>
                      <p className="text-xs text-slate-500">Agregado el {formatoFecha(m.fechaCreacion)}</p>
                    </div>
                    <Boton variante="texto" aria-label={`Eliminar ${m.alias}`} onClick={() => { envio.limpiar(); setPorEliminar(m); }}>
                      <Trash2 aria-hidden className="h-5 w-5 text-rose-700" />
                    </Boton>
                  </Panel>
                </li>
              );
            })}
          </ul>
        )}
      </Cargar>
      <p className="flex items-center gap-2 text-xs text-slate-600">
        <ShieldCheck aria-hidden className="h-4 w-4 shrink-0" /> Nunca pedimos números completos, claves ni códigos de seguridad.
      </p>

      {agregando && (
        <AgregarMetodoModal alCerrar={() => setAgregando(false)} alAgregar={() => { setAgregando(false); consulta.recargar(); }} />
      )}
      {porEliminar && (
        <Confirmacion
          titulo="Eliminar método de pago" accion="Eliminar" peligro enviando={envio.enviando} error={envio.error}
          alCerrar={() => setPorEliminar(null)}
          alConfirmar={() => envio.ejecutar(async () => {
            await api.recargas.eliminarMetodo(porEliminar.id);
            setPorEliminar(null);
            avisar('Método de pago eliminado');
            consulta.recargar();
          })}
        >
          <p>¿Eliminar <strong>{porEliminar.alias}</strong> (•••• {porEliminar.referencia.slice(-4)})? Tu historial de recargas se conserva.</p>
        </Confirmacion>
      )}
    </Pagina>
  );
}
