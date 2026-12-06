import { Eye, Pencil, Trash2, UserPlus } from 'lucide-react';
import { useState } from 'react';
import { Boton } from '../../components/ui/Boton';
import { Campo } from '../../components/ui/Campo';
import { Alerta, Cargar, Vacio } from '../../components/ui/Estados';
import { Confirmacion } from '../../components/ui/Modal';
import { Pagina, Panel } from '../../components/ui/Presentacion';
import { useAvisar } from '../../context/Avisos';
import { useSesion } from '../../context/Sesion';
import { useConsulta } from '../../hooks/useConsulta';
import { useEnvio } from '../../hooks/useEnvio';
import { useFormulario } from '../../hooks/useFormulario';
import { api, esError } from '../../services';
import type { GrupoFamiliar, MiembroFamiliar } from '../../types';
import { formatoDinero } from '../../utils/dinero';
import { formatoFecha } from '../../utils/fechas';
import { requerido } from '../../utils/validaciones';
import { ActividadMiembroModal } from './ActividadMiembroModal';
import { AgregarMiembroModal, LimiteModal } from './MiembroModales';
import { PARENTESCOS } from './parentescos';

export function FamiliaPage() {
  const consulta = useConsulta(() => api.familias.miGrupo());
  return (
    <Pagina titulo="Cuenta familiar" descripcion="Administra a tus dependientes y supervisa sus tarjetas.">
      <Cargar consulta={consulta}>
        {(grupo) => grupo
          ? <Grupo grupo={grupo} alCambiar={consulta.recargar} />
          : <CrearGrupo alCrear={consulta.recargar} />}
      </Cargar>
    </Pagina>
  );
}

// /familias/mia solo responde al titular; que es dependiente se sabe cuando intenta crear un grupo
const claveDependiente = (idUsuario: string) => `dependiente:${idUsuario}`;

function CrearGrupo({ alCrear }: { alCrear(): void }) {
  const { usuario } = useSesion();
  const clave = claveDependiente(usuario!.idUsuario);
  const [dependiente, setDependiente] = useState(() => sessionStorage.getItem(clave) === 'si');
  const form = useFormulario({ nombre: '' }, { nombre: requerido(80) });
  const envio = useEnvio();
  const avisar = useAvisar();

  const marcar = (valor: boolean) => {
    if (valor) sessionStorage.setItem(clave, 'si');
    else sessionStorage.removeItem(clave);
    setDependiente(valor);
  };

  if (dependiente) {
    return (
      <Panel className="max-w-lg space-y-3">
        <h2 className="font-semibold">Perteneces a un grupo familiar</h2>
        <p className="text-sm text-slate-600">
          Eres dependiente en el grupo de otra persona. Solo el titular puede ver el grupo, cambiar tu límite de recarga
          o quitarte de él.
        </p>
        <Boton variante="secundario" onClick={() => marcar(false)}>Ya no pertenezco, crear mi grupo</Boton>
      </Panel>
    );
  }

  return (
    <Panel className="max-w-lg">
      <h2 className="font-semibold">Crea tu grupo familiar</h2>
      <p className="mt-1 mb-4 text-sm text-slate-600">Serás el titular y podrás agregar dependientes, fijar límites de recarga y ver sus movimientos.</p>
      <form
        noValidate
        className="space-y-4"
        onSubmit={form.enviar((v) => envio.ejecutar(async () => {
          try {
            await api.familias.crear(v.nombre.trim());
          } catch (e) {
            if (esError(e, 'USUARIO_YA_EN_FAMILIA')) {
              marcar(true);
              return;
            }
            throw e;
          }
          avisar('Grupo familiar creado');
          alCrear();
        }))}
      >
        <Campo etiqueta="Nombre del grupo" placeholder="Ej. Familia Gómez" {...form.campo('nombre')} />
        {envio.error && <Alerta>{envio.error}</Alerta>}
        <Boton type="submit" cargando={envio.enviando}>Crear grupo</Boton>
      </form>
    </Panel>
  );
}

type Dialogo = { tipo: 'agregar' | 'disolver' } | { tipo: 'actividad' | 'limite' | 'eliminar'; miembro: MiembroFamiliar };

function Grupo({ grupo, alCambiar }: { grupo: GrupoFamiliar; alCambiar(): void }) {
  const dependientes = grupo.miembros.filter((m) => !m.esTitular);
  const [dialogo, setDialogo] = useState<Dialogo | null>(null);
  const envio = useEnvio();
  const avisar = useAvisar();
  const cerrar = () => setDialogo(null);
  const abrir = (d: Dialogo) => { envio.limpiar(); setDialogo(d); };
  const listo = () => { cerrar(); alCambiar(); };
  const confirmar = (operacion: () => Promise<void>, mensaje: string) =>
    envio.ejecutar(async () => { await operacion(); avisar(mensaje); listo(); });

  return (
    <>
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-lg font-bold">{grupo.nombre}</h2>
          <p className="text-sm text-slate-600">Eres el titular · {dependientes.length} {dependientes.length === 1 ? 'dependiente' : 'dependientes'}</p>
        </div>
        <Boton onClick={() => abrir({ tipo: 'agregar' })}><UserPlus aria-hidden className="h-4 w-4" /> Agregar dependiente</Boton>
      </div>

      {dependientes.length === 0 ? <Vacio>Aún no hay dependientes en el grupo.</Vacio> : (
        <ul className="grid gap-4 md:grid-cols-2">
          {dependientes.map((m) => (
            <li key={m.usuarioId}>
              <Panel className="space-y-3">
                <div>
                  <p className="font-semibold">{m.nombre ?? 'Dependiente'}</p>
                  <p className="text-sm text-slate-600">
                    {m.parentesco ? PARENTESCOS[m.parentesco] : 'Sin parentesco'}{m.cedula && ` · Cédula ${m.cedula}`} · desde el {formatoFecha(m.fechaAlta)}
                  </p>
                </div>
                <div>
                  <div className="flex justify-between gap-2 text-sm">
                    <span>Recargado este mes</span>
                    <span className="font-semibold tabular-nums">
                      {m.recargadoEsteMes === null ? 'No disponible' : formatoDinero(m.recargadoEsteMes)} de {formatoDinero(m.limiteMensualRecarga ?? 0)}
                    </span>
                  </div>
                  <progress
                    aria-label={`Límite mensual usado por ${m.nombre ?? 'el dependiente'}`} max={m.limiteMensualRecarga ?? 0}
                    value={Math.min(m.recargadoEsteMes ?? 0, m.limiteMensualRecarga ?? 0)} className="h-2 w-full accent-teal-700"
                  />
                </div>
                <div className="flex flex-wrap gap-2">
                  <Boton onClick={() => abrir({ tipo: 'actividad', miembro: m })}><Eye aria-hidden className="h-4 w-4" /> Supervisar</Boton>
                  <Boton variante="secundario" onClick={() => abrir({ tipo: 'limite', miembro: m })}><Pencil aria-hidden className="h-4 w-4" /> Límite</Boton>
                  <Boton variante="texto" aria-label={`Eliminar a ${m.nombre ?? 'dependiente'}`} onClick={() => abrir({ tipo: 'eliminar', miembro: m })}>
                    <Trash2 aria-hidden className="h-4 w-4 text-rose-700" />
                  </Boton>
                </div>
              </Panel>
            </li>
          ))}
        </ul>
      )}

      <Boton variante="textoPeligro" onClick={() => abrir({ tipo: 'disolver' })}>Disolver grupo familiar</Boton>

      {dialogo?.tipo === 'agregar' && <AgregarMiembroModal grupoId={grupo.id} alCerrar={cerrar} alGuardar={listo} />}
      {dialogo?.tipo === 'limite' && <LimiteModal grupoId={grupo.id} miembro={dialogo.miembro} alCerrar={cerrar} alGuardar={listo} />}
      {dialogo?.tipo === 'actividad' && <ActividadMiembroModal miembro={dialogo.miembro} alCerrar={cerrar} />}
      {dialogo?.tipo === 'eliminar' && (
        <Confirmacion
          titulo="Eliminar dependiente" accion="Eliminar" peligro enviando={envio.enviando} error={envio.error} alCerrar={cerrar}
          alConfirmar={() => confirmar(() => api.familias.eliminarMiembro(grupo.id, dialogo.miembro.usuarioId), 'Dependiente eliminado')}
        >
          <p>¿Quitar a <strong>{dialogo.miembro.nombre ?? 'este dependiente'}</strong> del grupo? Dejarás de ver sus tarjetas y se quitará su límite.</p>
        </Confirmacion>
      )}
      {dialogo?.tipo === 'disolver' && (
        <Confirmacion
          titulo="Disolver grupo" accion="Disolver" peligro enviando={envio.enviando} error={envio.error} alCerrar={cerrar}
          alConfirmar={() => confirmar(() => api.familias.disolver(grupo.id), 'Grupo familiar disuelto')}
        >
          <p>Se eliminará <strong>{grupo.nombre}</strong> con todos sus miembros y límites. Las cuentas y tarjetas de los dependientes no se borran.</p>
        </Confirmacion>
      )}
    </>
  );
}
