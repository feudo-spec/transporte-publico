import { Boton } from '../../components/ui/Boton';
import { Campo, Selector } from '../../components/ui/Campo';
import { Alerta } from '../../components/ui/Estados';
import { Modal } from '../../components/ui/Modal';
import { useAvisar } from '../../context/Avisos';
import { useEnvio } from '../../hooks/useEnvio';
import { useFormulario } from '../../hooks/useFormulario';
import { api } from '../../services';
import type { MiembroFamiliar, Parentesco } from '../../types';
import { centavosATexto, textoACentavos } from '../../utils/dinero';
import { cedula } from '../../utils/validaciones';
import { limiteMensual, PARENTESCOS } from './parentescos';

interface Props { grupoId: number; alCerrar(): void; alGuardar(): void }

export function AgregarMiembroModal({ grupoId, alCerrar, alGuardar }: Props) {
  const form = useFormulario({ cedula: '', parentesco: 'HIJO', limite: '20.00' }, { cedula, limite: limiteMensual });
  const envio = useEnvio();
  const avisar = useAvisar();

  return (
    <Modal titulo="Agregar dependiente" alCerrar={alCerrar} bloqueado={envio.enviando}>
      <form
        noValidate
        className="space-y-4"
        onSubmit={form.enviar((v) => envio.ejecutar(async () => {
          await api.familias.agregarMiembro(grupoId, {
            cedula: v.cedula.trim().toUpperCase(), parentesco: v.parentesco as Parentesco, limiteMensualRecarga: textoACentavos(v.limite)!,
          });
          avisar('Dependiente agregado');
          alGuardar();
        }))}
      >
        <Campo etiqueta="Cédula" ayuda="La persona debe estar registrada y activa." {...form.campo('cedula')} />
        <Selector etiqueta="Parentesco" {...form.campo('parentesco')}>
          {Object.entries(PARENTESCOS).map(([valor, texto]) => <option key={valor} value={valor}>{texto}</option>)}
        </Selector>
        <Campo etiqueta="Límite mensual de recarga (USD)" inputMode="decimal" ayuda="Entre $1.00 y $500.00" {...form.campo('limite')} />
        {envio.error && <Alerta>{envio.error}</Alerta>}
        <Boton type="submit" className="w-full" cargando={envio.enviando}>Agregar</Boton>
      </form>
    </Modal>
  );
}

export function LimiteModal({ grupoId, miembro, alCerrar, alGuardar }: Props & { miembro: MiembroFamiliar }) {
  const form = useFormulario({ limite: centavosATexto(miembro.limiteMensualRecarga ?? 0) }, { limite: limiteMensual });
  const envio = useEnvio();
  const avisar = useAvisar();

  return (
    <Modal titulo={`Límite de ${miembro.nombre ?? miembro.cedula ?? 'dependiente'}`} alCerrar={alCerrar} bloqueado={envio.enviando}>
      <form
        noValidate
        className="space-y-4"
        onSubmit={form.enviar((v) => envio.ejecutar(async () => {
          await api.familias.cambiarLimite(grupoId, miembro.usuarioId, textoACentavos(v.limite)!);
          avisar('Límite actualizado');
          alGuardar();
        }))}
      >
        <Campo etiqueta="Límite mensual de recarga (USD)" inputMode="decimal" ayuda="Se aplica desde la próxima recarga; lo recargado este mes sigue contando." {...form.campo('limite')} />
        {envio.error && <Alerta>{envio.error}</Alerta>}
        <Boton type="submit" className="w-full" cargando={envio.enviando}>Guardar límite</Boton>
      </form>
    </Modal>
  );
}
