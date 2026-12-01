import { useState } from 'react';
import { Boton } from '../../components/ui/Boton';
import { Campo } from '../../components/ui/Campo';
import { Cargar, Vacio } from '../../components/ui/Estados';
import { Confirmacion } from '../../components/ui/Modal';
import { Insignia, Pagina, Panel, Segmentos } from '../../components/ui/Presentacion';
import { useAvisar } from '../../context/Avisos';
import { useSesion } from '../../context/Sesion';
import { useConsulta } from '../../hooks/useConsulta';
import { useEnvio } from '../../hooks/useEnvio';
import { api } from '../../services';
import type { Usuario } from '../../types';

const normalizar = (t: string) => t.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase();

export function UsuariosPage() {
  const { usuario: yo } = useSesion();
  const consulta = useConsulta(() => api.usuarios.listar());
  const [busqueda, setBusqueda] = useState('');
  const [estado, setEstado] = useState<'TODOS' | 'ACTIVOS' | 'INACTIVOS'>('TODOS');
  const [elegido, setElegido] = useState<Usuario | null>(null);
  const envio = useEnvio();
  const avisar = useAvisar();

  return (
    <Pagina titulo="Usuarios" descripcion="Consulta, activa o desactiva cuentas.">
      <Panel className="grid gap-3 md:grid-cols-2 md:items-end">
        <Campo etiqueta="Buscar por nombre, cédula o correo" type="search" value={busqueda} onChange={(e) => setBusqueda(e.target.value)} />
        <Segmentos
          etiqueta="Estado de la cuenta" valor={estado} alCambiar={setEstado}
          opciones={[['TODOS', 'Todos'], ['ACTIVOS', 'Activos'], ['INACTIVOS', 'Inactivos']]}
        />
      </Panel>
      <Cargar consulta={consulta}>
        {(usuarios) => {
          const visibles = usuarios.filter((u) =>
            (estado === 'TODOS' || u.activo === (estado === 'ACTIVOS'))
            && normalizar(`${u.nombres} ${u.apellidos} ${u.cedula} ${u.correo}`).includes(normalizar(busqueda.trim())));
          if (!visibles.length) return <Vacio>No hay usuarios que coincidan.</Vacio>;
          return (
            <ul className="space-y-3">
              {visibles.map((u) => (
                <li key={u.idUsuario}>
                  <Panel className="flex flex-wrap items-center justify-between gap-3">
                    <div className="min-w-0">
                      <p className="flex flex-wrap items-center gap-2 font-semibold">
                        {u.nombres} {u.apellidos}
                        <Insignia tono={u.activo ? 'verde' : 'rojo'}>{u.activo ? 'Activo' : 'Inactivo'}</Insignia>
                        {u.roles.includes('ADMINISTRADOR') && <Insignia tono="gris">Admin</Insignia>}
                      </p>
                      <p className="text-sm break-all text-slate-600">{u.cedula} · {u.correo} · {u.telefono}</p>
                    </div>
                    {u.idUsuario === yo!.idUsuario ? (
                      <span className="text-sm text-slate-500">Tu cuenta</span>
                    ) : (
                      <Boton variante={u.activo ? 'secundario' : 'primario'} onClick={() => { envio.limpiar(); setElegido(u); }}>
                        {u.activo ? 'Desactivar' : 'Activar'}
                      </Boton>
                    )}
                  </Panel>
                </li>
              ))}
            </ul>
          );
        }}
      </Cargar>

      {elegido && (
        <Confirmacion
          titulo={elegido.activo ? 'Desactivar usuario' : 'Activar usuario'}
          accion={elegido.activo ? 'Desactivar' : 'Activar'}
          peligro={elegido.activo} enviando={envio.enviando} error={envio.error}
          alCerrar={() => setElegido(null)}
          alConfirmar={() => envio.ejecutar(async () => {
            await api.usuarios.cambiarEstado(elegido.idUsuario, !elegido.activo);
            setElegido(null);
            avisar(elegido.activo ? 'Usuario desactivado' : 'Usuario activado');
            consulta.recargar();
          })}
        >
          <p>
            <strong>{elegido.nombres} {elegido.apellidos}</strong>{' '}
            {elegido.activo ? 'no podrá iniciar sesión hasta que reactives la cuenta.' : 'podrá volver a iniciar sesión.'}
          </p>
        </Confirmacion>
      )}
    </Pagina>
  );
}
