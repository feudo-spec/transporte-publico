import { Check, Copy } from 'lucide-react';
import { useState } from 'react';
import { agruparNumero, esEspecial } from '../../components/tarjetas/utilidades';
import { Boton } from '../../components/ui/Boton';
import { Campo, Selector } from '../../components/ui/Campo';
import { Alerta, Cargar, Vacio } from '../../components/ui/Estados';
import { Dato, Pagina, Panel } from '../../components/ui/Presentacion';
import { useAvisar } from '../../context/Avisos';
import { useConsulta } from '../../hooks/useConsulta';
import { useEnvio } from '../../hooks/useEnvio';
import { api } from '../../services';
import type { Tarjeta, TipoTarjetaEspecial, Usuario } from '../../types';
import { formatoFecha } from '../../utils/fechas';
import { cedula as validarCedula } from '../../utils/validaciones';

export function EmitirTarjetasPage() {
  // el admin recibe todas las tarjetas; las disponibles son las regulares que nadie ha vinculado
  const tarjetas = useConsulta(() => api.tarjetas.listar());
  return (
    <Pagina titulo="Emitir tarjetas" descripcion="Genera tarjetas para la venta en estaciones o una tarjeta especial con vencimiento para un usuario.">
      <div className="grid gap-5 xl:grid-cols-2 xl:items-start">
        <Lote alEmitir={tarjetas.recargar} />
        <Especial />
      </div>
      <Cargar consulta={tarjetas}>{(lista) => <Disponibles tarjetas={lista} />}</Cargar>
    </Pagina>
  );
}

function Disponibles({ tarjetas }: { tarjetas: Tarjeta[] }) {
  const [copiada, setCopiada] = useState<number | null>(null);
  const disponibles = tarjetas
    .filter((t) => t.usuarioId === null && t.estado === 'ACTIVA' && !esEspecial(t))
    .sort((a, b) => b.idTarjeta - a.idTarjeta);
  // el portapapeles solo existe en localhost o https
  const puedeCopiar = typeof navigator !== 'undefined' && !!navigator.clipboard;

  return (
    <Panel className="space-y-3">
      <h2 className="font-semibold">Tarjetas disponibles ({disponibles.length})</h2>
      {disponibles.length === 0 ? <Vacio>No hay tarjetas disponibles. Emite un lote.</Vacio> : (
        <ul className="grid max-h-96 gap-2 overflow-y-auto sm:grid-cols-2 lg:grid-cols-3">
          {disponibles.map((t) => (
            <li key={t.idTarjeta} className="flex items-center justify-between gap-2 rounded-lg bg-slate-50 px-3 py-2">
              <span>
                <span className="block font-mono">{agruparNumero(t.numeroTarjeta)}</span>
                <span className="block text-xs text-slate-500">Emitida el {formatoFecha(t.fechaEmision)}</span>
              </span>
              {puedeCopiar && (
                <Boton
                  variante="texto" aria-label={`Copiar ${t.numeroTarjeta}`}
                  onClick={() => navigator.clipboard.writeText(t.numeroTarjeta).then(() => setCopiada(t.idTarjeta))}
                >
                  {copiada === t.idTarjeta ? <Check aria-hidden className="h-4 w-4 text-emerald-600" /> : <Copy aria-hidden className="h-4 w-4" />}
                </Boton>
              )}
            </li>
          ))}
        </ul>
      )}
    </Panel>
  );
}

function Lote({ alEmitir }: { alEmitir(): void }) {
  const [cantidad, setCantidad] = useState('10');
  const [emitidas, setEmitidas] = useState<Tarjeta[]>([]);
  const envio = useEnvio();
  const avisar = useAvisar();
  const n = Number(cantidad);
  const error = !Number.isInteger(n) || n < 1 || n > 500 ? 'Entre 1 y 500 tarjetas' : '';

  return (
    <Panel className="space-y-4">
      <h2 className="font-semibold">Lote de tarjetas regulares</h2>
      <form
        noValidate className="flex items-end gap-2"
        onSubmit={(e) => {
          e.preventDefault();
          if (error) return;
          envio.ejecutar(async () => {
            const lote = await api.tarjetas.emitirLote(n);
            setEmitidas(lote);
            avisar(`${lote.length} tarjetas emitidas`);
            alEmitir();
          });
        }}
      >
        <Campo etiqueta="Cantidad" inputMode="numeric" value={cantidad} error={error || undefined} onChange={(e) => setCantidad(e.target.value.replace(/\D/g, ''))} />
        <Boton type="submit" cargando={envio.enviando}>Emitir</Boton>
      </form>
      {envio.error && <Alerta>{envio.error}</Alerta>}
      {emitidas.length > 0 && (
        <div>
          <p className="mb-2 text-sm text-slate-600">Números emitidos ({emitidas.length}):</p>
          <ul className="grid max-h-72 grid-cols-2 gap-1 overflow-y-auto rounded-lg bg-slate-50 p-3 font-mono text-sm sm:grid-cols-3">
            {emitidas.map((t) => <li key={t.idTarjeta}>{agruparNumero(t.numeroTarjeta)}</li>)}
          </ul>
        </div>
      )}
    </Panel>
  );
}

function Especial() {
  const [cedula, setCedula] = useState('');
  const [tipo, setTipo] = useState<TipoTarjetaEspecial>('ESTUDIANTE');
  const [usuario, setUsuario] = useState<Usuario | null>(null);
  const [noEncontrado, setNoEncontrado] = useState(false);
  const [emitida, setEmitida] = useState<{ tarjeta: Tarjeta; nombre: string } | null>(null);
  const busqueda = useEnvio();
  const envio = useEnvio();
  const avisar = useAvisar();
  const errorCedula = cedula ? validarCedula(cedula) : '';

  return (
    <Panel className="space-y-4">
      <h2 className="font-semibold">Tarjeta especial</h2>
      <form
        noValidate className="flex items-end gap-2"
        onSubmit={(e) => {
          e.preventDefault();
          if (!cedula || errorCedula) return;
          setUsuario(null); setNoEncontrado(false); setEmitida(null); envio.limpiar();
          busqueda.ejecutar(async () => {
            const encontrado = (await api.usuarios.listar({ cedula: cedula.trim().toUpperCase(), pagina: 0 })).contenido[0] ?? null;
            setUsuario(encontrado);
            setNoEncontrado(!encontrado);
          });
        }}
      >
        <Campo etiqueta="Cédula del usuario" value={cedula} error={errorCedula || undefined} onChange={(e) => setCedula(e.target.value)} />
        <Boton type="submit" variante="secundario" cargando={busqueda.enviando}>Buscar</Boton>
      </form>
      {busqueda.error && <Alerta>{busqueda.error}</Alerta>}
      {noEncontrado && <Alerta>No hay un usuario registrado con esa cédula.</Alerta>}

      {usuario && (
        <>
          <dl className="divide-y divide-slate-100 text-sm">
            <Dato nombre="Nombre" valor={`${usuario.nombres} ${usuario.apellidos}`} />
            <Dato nombre="Correo" valor={usuario.correo} />
            <Dato nombre="Estado" valor={usuario.estado === 'ACTIVO' ? 'Activo' : 'Desactivado'} />
          </dl>
          {usuario.estado !== 'ACTIVO' ? <Alerta>El usuario está desactivado.</Alerta> : (
            <div className="flex items-end gap-2">
              <Selector etiqueta="Tipo" value={tipo} onChange={(e) => setTipo(e.target.value as TipoTarjetaEspecial)}>
                <option value="ESTUDIANTE">Estudiante</option>
                <option value="JUBILADO">Jubilado</option>
              </Selector>
              <Boton cargando={envio.enviando} onClick={() => envio.ejecutar(async () => {
                const tarjeta = await api.tarjetas.emitirEspecial(usuario.idUsuario, tipo);
                // se limpia la búsqueda para que otro clic no emita una segunda tarjeta
                setEmitida({ tarjeta, nombre: `${usuario.nombres} ${usuario.apellidos}` });
                setUsuario(null);
                setCedula('');
                avisar('Tarjeta especial emitida');
              })}>Emitir</Boton>
            </div>
          )}
        </>
      )}
      {envio.error && <Alerta>{envio.error}</Alerta>}
      {emitida && (
        <p role="status" className="rounded-lg bg-emerald-50 p-3 text-sm text-emerald-900">
          Tarjeta <strong className="font-mono">{agruparNumero(emitida.tarjeta.numeroTarjeta)}</strong> vinculada a {emitida.nombre}
          {emitida.tarjeta.fechaVencimiento && `, vence el ${formatoFecha(emitida.tarjeta.fechaVencimiento)}`}.
        </p>
      )}
    </Panel>
  );
}
