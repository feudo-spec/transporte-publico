import { useState } from 'react';
import { Boton } from '../../components/ui/Boton';
import { Campo } from '../../components/ui/Campo';
import { Alerta, Cargar } from '../../components/ui/Estados';
import { Dato, Pagina, Panel } from '../../components/ui/Presentacion';
import { useAvisar } from '../../context/Avisos';
import { useSesion } from '../../context/Sesion';
import { useConsulta } from '../../hooks/useConsulta';
import { useEnvio } from '../../hooks/useEnvio';
import { useFormulario } from '../../hooks/useFormulario';
import { api } from '../../services';
import type { Usuario } from '../../types';
import { aFechaLocal, formatoFecha } from '../../utils/fechas';
import { fechaPasada, requerido, telefono } from '../../utils/validaciones';

export function PerfilPage() {
  const { usuario } = useSesion();
  if (usuario?.perfil) return <Perfil u={usuario.perfil} />;
  if (usuario?.rol === 'USUARIO') return <PerfilPendiente />;
  return (
    <Pagina titulo="Mi perfil">
      <Panel className="max-w-2xl">
        <dl className="divide-y divide-slate-100 text-sm">
          <Dato nombre="Correo electrónico" valor={usuario?.correo} />
          <Dato nombre="Rol" valor="Administrador" />
        </dl>
      </Panel>
    </Pagina>
  );
}

/** Si al abrir la página no se pudo traer el perfil, se vuelve a pedir aquí. */
function PerfilPendiente() {
  const { actualizarPerfil } = useSesion();
  const consulta = useConsulta(async () => {
    const perfil = await api.usuarios.perfil();
    actualizarPerfil(perfil);
    return perfil;
  });
  return <Pagina titulo="Mi perfil"><Cargar consulta={consulta}>{() => null}</Cargar></Pagina>;
}

function Perfil({ u }: { u: Usuario }) {
  const { actualizarPerfil } = useSesion();
  const avisar = useAvisar();
  const envio = useEnvio();
  const [editando, setEditando] = useState(false);
  const actuales = { nombres: u.nombres, apellidos: u.apellidos, telefono: u.telefono ?? '', fechaNacimiento: u.fechaNacimiento };
  const form = useFormulario(actuales, {
    nombres: requerido(80), apellidos: requerido(80), telefono, fechaNacimiento: fechaPasada,
  });

  const cancelar = () => {
    envio.limpiar();
    setEditando(false);
  };

  return (
    <Pagina
      titulo="Mi perfil"
      descripcion="Consulta y actualiza tus datos personales."
      accion={!editando && <Boton onClick={() => { form.reiniciar(actuales); setEditando(true); }}>Editar datos</Boton>}
    >
      <Panel className="max-w-2xl">
        {editando ? (
          <form
            noValidate
            className="space-y-4"
            onSubmit={form.enviar((v) =>
              envio.ejecutar(async () => {
                actualizarPerfil(await api.usuarios.actualizarPerfil({
                  ...v, nombres: v.nombres.trim(), apellidos: v.apellidos.trim(), telefono: v.telefono.trim() || undefined,
                }));
                setEditando(false);
                avisar('Perfil actualizado');
              }),
            )}
          >
            <div className="grid gap-4 sm:grid-cols-2">
              <Campo etiqueta="Nombre" {...form.campo('nombres')} />
              <Campo etiqueta="Apellidos" {...form.campo('apellidos')} />
              <Campo etiqueta="Teléfono (opcional)" type="tel" {...form.campo('telefono')} />
              <Campo etiqueta="Fecha de nacimiento" type="date" max={aFechaLocal(new Date())} {...form.campo('fechaNacimiento')} />
              <Campo etiqueta="Cédula" value={u.cedula} disabled ayuda="No se puede modificar" />
              <Campo etiqueta="Correo electrónico" value={u.correo} disabled ayuda="Es tu usuario de acceso" />
            </div>
            {envio.error && <Alerta>{envio.error}</Alerta>}
            <div className="flex flex-wrap gap-2">
              <Boton type="submit" cargando={envio.enviando}>Guardar cambios</Boton>
              <Boton variante="secundario" disabled={envio.enviando} onClick={cancelar}>Cancelar</Boton>
            </div>
          </form>
        ) : (
          <dl className="divide-y divide-slate-100 text-sm">
            <Dato nombre="Nombre" valor={u.nombres} />
            <Dato nombre="Apellidos" valor={u.apellidos} />
            <Dato nombre="Cédula" valor={u.cedula} />
            <Dato nombre="Fecha de nacimiento" valor={formatoFecha(u.fechaNacimiento)} />
            <Dato nombre="Correo electrónico" valor={u.correo} />
            <Dato nombre="Teléfono" valor={u.telefono ?? '—'} />
            <Dato nombre="Miembro desde" valor={formatoFecha(u.fechaRegistro)} />
          </dl>
        )}
      </Panel>
    </Pagina>
  );
}
