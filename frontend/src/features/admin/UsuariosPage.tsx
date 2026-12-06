import { useState } from 'react';
import { Boton } from '../../components/ui/Boton';
import { Campo } from '../../components/ui/Campo';
import { Cargando, Cargar, Vacio } from '../../components/ui/Estados';
import { Confirmacion } from '../../components/ui/Modal';
import { Insignia, Paginador, Pagina, Panel, Segmentos } from '../../components/ui/Presentacion';
import { useAvisar } from '../../context/Avisos';
import { useSesion } from '../../context/Sesion';
import { useConsulta } from '../../hooks/useConsulta';
import { useEnvio } from '../../hooks/useEnvio';
import { api } from '../../services';
import type { EstadoUsuario, Rol, Usuario } from '../../types';
import { formatoFecha } from '../../utils/fechas';

type OpcionEstado = 'TODOS' | EstadoUsuario;
type Dialogo = { tipo: 'desactivar'; usuario: Usuario } | { tipo: 'rol'; usuario: Usuario; rol: Rol };

export function UsuariosPage() {
  const [cedula, setCedula] = useState('');
  const [buscada, setBuscada] = useState('');
  const [estado, setEstado] = useState<OpcionEstado>('TODOS');

  return (
    <Pagina titulo="Usuarios" descripcion="Consulta las cuentas registradas, asigna el rol de cada una y desactiva las que ya no deben operar.">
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
      <RolesYPermisos />
    </Pagina>
  );
}

function Lista({ cedula, estado }: { cedula: string; estado: OpcionEstado }) {
  const [pagina, setPagina] = useState(0);
  const consulta = useConsulta(async () => {
    const resultado = await api.usuarios.listar({ cedula: cedula || undefined, estado: estado === 'TODOS' ? undefined : estado, pagina });
    const roles = await api.auth.rolesDe(resultado.contenido.map((u) => u.idUsuario));
    return { ...resultado, roles };
  }, [pagina]);
  const [dialogo, setDialogo] = useState<Dialogo | null>(null);
  const yo = useSesion().usuario!.idUsuario;
  const envio = useEnvio();
  const avisar = useAvisar();
  const abrir = (d: Dialogo) => { envio.limpiar(); setDialogo(d); };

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
                const esAdmin = resultado.roles[u.idUsuario] === 'ADMINISTRADOR';
                return (
                  <li key={u.idUsuario}>
                    <Panel className="flex flex-wrap items-center justify-between gap-3">
                      <div className="min-w-0">
                        <p className="flex flex-wrap items-center gap-2 font-semibold">
                          {u.nombres} {u.apellidos}
                          <Insignia tono={activo ? 'verde' : 'rojo'}>{activo ? 'Activo' : 'Desactivado'}</Insignia>
                          {esAdmin && <Insignia tono="ambar">Administrador</Insignia>}
                        </p>
                        <p className="text-sm break-all text-slate-600">
                          {u.cedula} · {u.correo}{u.telefono && ` · ${u.telefono}`} · desde el {formatoFecha(u.fechaRegistro)}
                        </p>
                      </div>
                      {activo && u.idUsuario !== yo && (
                        <div className="flex flex-wrap gap-2">
                          <Boton variante="secundario" onClick={() => abrir({ tipo: 'rol', usuario: u, rol: esAdmin ? 'USUARIO' : 'ADMINISTRADOR' })}>
                            {esAdmin ? 'Quitar administrador' : 'Hacer administrador'}
                          </Boton>
                          <Boton variante="secundario" onClick={() => abrir({ tipo: 'desactivar', usuario: u })}>Desactivar</Boton>
                        </div>
                      )}
                    </Panel>
                  </li>
                );
              })}
            </ul>
            <Paginador pagina={resultado.pagina} totalPaginas={resultado.totalPaginas} alCambiar={setPagina} />
          </>
        )}
      </Cargar>

      {dialogo?.tipo === 'desactivar' && (
        <Confirmacion
          titulo="Desactivar usuario" accion="Desactivar" peligro enviando={envio.enviando} error={envio.error}
          alCerrar={() => setDialogo(null)}
          alConfirmar={() => envio.ejecutar(async () => {
            await api.usuarios.desactivar(dialogo.usuario.idUsuario);
            setDialogo(null);
            avisar('Usuario desactivado');
            consulta.recargar();
          })}
        >
          <p><strong>{dialogo.usuario.nombres} {dialogo.usuario.apellidos}</strong> ya no podrá iniciar sesión. Esta acción no se puede deshacer desde aquí.</p>
        </Confirmacion>
      )}

      {dialogo?.tipo === 'rol' && (
        <Confirmacion
          titulo={dialogo.rol === 'ADMINISTRADOR' ? 'Hacer administrador' : 'Quitar administrador'}
          accion={dialogo.rol === 'ADMINISTRADOR' ? 'Hacer administrador' : 'Quitar administrador'}
          peligro={dialogo.rol === 'USUARIO'} enviando={envio.enviando} error={envio.error}
          alCerrar={() => setDialogo(null)}
          alConfirmar={() => envio.ejecutar(async () => {
            await api.auth.asignarRol(dialogo.usuario.idUsuario, dialogo.rol);
            setDialogo(null);
            avisar('Rol actualizado');
            consulta.recargar();
          })}
        >
          <p>
            {dialogo.rol === 'ADMINISTRADOR'
              ? <><strong>{dialogo.usuario.nombres} {dialogo.usuario.apellidos}</strong> podrá revisar solicitudes de beneficio, administrar usuarios y emitir tarjetas.</>
              : <><strong>{dialogo.usuario.nombres} {dialogo.usuario.apellidos}</strong> volverá a ser un usuario normal.</>}
          </p>
          <p className="text-slate-600">El cambio aplica cuando renueve su sesión (en menos de 15 minutos) o vuelva a iniciar sesión.</p>
        </Confirmacion>
      )}
    </>
  );
}

function RolesYPermisos() {
  const consulta = useConsulta(() => api.auth.roles());
  return (
    <Panel className="space-y-3">
      <h2 className="font-semibold">Roles y permisos</h2>
      <Cargar consulta={consulta}>
        {(roles) => (
          <ul className="divide-y divide-slate-100">
            {roles.map((r) => (
              <li key={r.nombre} className="py-3">
                <p className="font-semibold">{r.nombre} <span className="font-normal text-slate-600">· {r.descripcion}</span></p>
                <ul className="mt-2 flex flex-wrap gap-1.5">
                  {r.permisos.map((p) => <li key={p} className="rounded-md bg-slate-100 px-2 py-0.5 font-mono text-xs text-slate-700">{p}</li>)}
                </ul>
              </li>
            ))}
          </ul>
        )}
      </Cargar>
    </Panel>
  );
}
