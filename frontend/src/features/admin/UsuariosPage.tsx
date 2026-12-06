import { useState } from 'react';
import { Boton } from '../../components/ui/Boton';
import { Campo } from '../../components/ui/Campo';
import { Cargando, Cargar, Vacio } from '../../components/ui/Estados';
import { Confirmacion } from '../../components/ui/Modal';
import { Insignia, Paginador, Pagina, Panel, Segmentos } from '../../components/ui/Presentacion';
import { useAvisar } from '../../context/Avisos';
import { useConsulta } from '../../hooks/useConsulta';
import { useEnvio } from '../../hooks/useEnvio';
import { api } from '../../services';
import type { EstadoUsuario, Usuario } from '../../types';
import { formatoFecha } from '../../utils/fechas';

type OpcionEstado = 'TODOS' | EstadoUsuario;

export function UsuariosPage() {
  const [cedula, setCedula] = useState('');
  const [buscada, setBuscada] = useState('');
  const [estado, setEstado] = useState<OpcionEstado>('TODOS');

  return (
    <Pagina titulo="Usuarios" descripcion="Consulta las cuentas registradas y desactiva las que ya no deben operar.">
      <Panel className="grid gap-3 md:grid-cols-2 md:items-end">
        <form className="flex items-end gap-2" onSubmit={(e) => { e.preventDefault(); setBuscada(cedula.trim().toUpperCase()); }}>
          <Campo etiqueta="Buscar por cédula" type="search" placeholder="8-123-456" ayuda="Escribe la cédula completa" value={cedula} onChange={(e) => { setCedula(e.target.value); if (!e.target.value) setBuscada(''); }} />
          <Boton type="submit" variante="secundario">Buscar</Boton>
        </form>
        <Segmentos
          etiqueta="Estado de la cuenta" valor={estado} alCambiar={setEstado}
          opciones={[['TODOS', 'Todos'], ['ACTIVO', 'Activos'], ['DESACTIVADO', 'Desactivados']]}
        />
      </Panel>
      <Lista key={`${buscada}-${estado}`} cedula={buscada} estado={estado} />
    </Pagina>
  );
}

function Lista({ cedula, estado }: { cedula: string; estado: OpcionEstado }) {
  const [pagina, setPagina] = useState(0);
  const consulta = useConsulta(
    () => api.usuarios.listar({ cedula: cedula || undefined, estado: estado === 'TODOS' ? undefined : estado, pagina }),
    [pagina],
  );
  const [elegido, setElegido] = useState<Usuario | null>(null);
  const envio = useEnvio();
  const avisar = useAvisar();

  if (consulta.cargando) return <Cargando />;
  return (
    <>
      <Cargar consulta={consulta}>
        {(resultado) => resultado.contenido.length === 0 ? <Vacio>No hay usuarios que coincidan.</Vacio> : (
          <>
            <p role="status" className="text-sm text-slate-600">{resultado.totalElementos} {resultado.totalElementos === 1 ? 'usuario' : 'usuarios'}</p>
            <ul className="space-y-3">
              {resultado.contenido.map((u) => {
                const activo = u.estado === 'ACTIVO';
                return (
                  <li key={u.idUsuario}>
                    <Panel className="flex flex-wrap items-center justify-between gap-3">
                      <div className="min-w-0">
                        <p className="flex flex-wrap items-center gap-2 font-semibold">
                          {u.nombres} {u.apellidos}
                          <Insignia tono={activo ? 'verde' : 'rojo'}>{activo ? 'Activo' : 'Desactivado'}</Insignia>
                        </p>
                        <p className="text-sm break-all text-slate-600">
                          {u.cedula} · {u.correo}{u.telefono && ` · ${u.telefono}`} · desde el {formatoFecha(u.fechaRegistro)}
                        </p>
                      </div>
                      {activo && <Boton variante="secundario" onClick={() => { envio.limpiar(); setElegido(u); }}>Desactivar</Boton>}
                    </Panel>
                  </li>
                );
              })}
            </ul>
            <Paginador pagina={resultado.pagina} totalPaginas={resultado.totalPaginas} alCambiar={setPagina} />
          </>
        )}
      </Cargar>

      {elegido && (
        <Confirmacion
          titulo="Desactivar usuario" accion="Desactivar" peligro enviando={envio.enviando} error={envio.error}
          alCerrar={() => setElegido(null)}
          alConfirmar={() => envio.ejecutar(async () => {
            await api.usuarios.desactivar(elegido.idUsuario);
            setElegido(null);
            avisar('Usuario desactivado');
            consulta.recargar();
          })}
        >
          <p><strong>{elegido.nombres} {elegido.apellidos}</strong> ya no podrá iniciar sesión. Esta acción no se puede deshacer desde aquí.</p>
        </Confirmacion>
      )}
    </>
  );
}
