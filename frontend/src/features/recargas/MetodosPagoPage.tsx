import { CreditCard, ShieldCheck, Trash2 } from 'lucide-react';
import { useState } from 'react';
import { Link } from 'react-router';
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

const nombreMetodo = (m: MetodoPago) => (m.tipo === 'PAYPAL' ? 'PayPal' : m.tipo);

export function MetodosPagoPage() {
  const consulta = useConsulta(() => api.recargas.metodosPago());
  const [porEliminar, setPorEliminar] = useState<MetodoPago | null>(null);
  const envio = useEnvio();
  const avisar = useAvisar();

  return (
    <Pagina titulo="Métodos de pago" descripcion="Las cuentas PayPal con las que pagaste recargas. Se guardan solas al pagar.">
      <Cargar consulta={consulta}>
        {(metodos) => metodos.length === 0 ? (
          <Vacio>
            <p>Aún no tienes métodos de pago. Tu cuenta PayPal se guarda la primera vez que pagas una recarga.</p>
            <Link to="/recargar" className="font-semibold text-teal-800 underline">Hacer una recarga</Link>
          </Vacio>
        ) : (
          <ul className="grid gap-3 md:grid-cols-2">
            {metodos.map((m) => (
              <li key={m.id}>
                <Panel className="flex items-center gap-3">
                  <CreditCard aria-hidden className="h-8 w-8 shrink-0 text-sky-800" />
                  <div className="min-w-0 flex-1">
                    <p className="font-semibold">{nombreMetodo(m)}{m.ultimos4 && ` •••• ${m.ultimos4}`}</p>
                    {m.alias && <p className="truncate text-sm text-slate-600">{m.alias}</p>}
                    <p className="text-xs text-slate-500">Desde el {formatoFecha(m.fechaCreacion)}</p>
                  </div>
                  <Boton variante="texto" aria-label={`Eliminar ${m.alias ?? nombreMetodo(m)}`} onClick={() => { envio.limpiar(); setPorEliminar(m); }}>
                    <Trash2 aria-hidden className="h-5 w-5 text-rose-700" />
                  </Boton>
                </Panel>
              </li>
            ))}
          </ul>
        )}
      </Cargar>
      <p className="flex items-center gap-2 text-xs text-slate-600">
        <ShieldCheck aria-hidden className="h-4 w-4 shrink-0" /> Nunca guardamos números de tarjeta ni contraseñas: el pago se aprueba en PayPal.
      </p>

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
          <p>¿Eliminar <strong>{porEliminar.alias ?? nombreMetodo(porEliminar)}</strong>? Tu historial de recargas se conserva. Si vuelves a pagar con esa cuenta, aparecerá de nuevo.</p>
        </Confirmacion>
      )}
    </Pagina>
  );
}
