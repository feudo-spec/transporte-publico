import { Boton } from '../../components/ui/Boton';
import { Campo, Selector } from '../../components/ui/Campo';
import { Alerta } from '../../components/ui/Estados';
import { Modal } from '../../components/ui/Modal';
import { useAvisar } from '../../context/Avisos';
import { useEnvio } from '../../hooks/useEnvio';
import { useFormulario } from '../../hooks/useFormulario';
import { api } from '../../services';
import type { MetodoPago, TipoMetodoPago } from '../../types';
import { requerido, ultimos4 } from '../../utils/validaciones';
import { TIPOS_METODO } from './metodos';

export function AgregarMetodoModal({ alCerrar, alAgregar }: { alCerrar(): void; alAgregar(m: MetodoPago): void }) {
  const form = useFormulario({ tipo: 'VISA', alias: '', ultimos4: '' }, { alias: requerido(50), ultimos4 });
  const envio = useEnvio();
  const avisar = useAvisar();
  const digitos = form.campo('ultimos4');

  return (
    <Modal titulo="Agregar método de pago" alCerrar={alCerrar} bloqueado={envio.enviando}>
      <form
        noValidate
        className="space-y-4"
        onSubmit={form.enviar((v) =>
          envio.ejecutar(async () => {
            const metodo = await api.recargas.agregarMetodo({
              tipo: v.tipo as TipoMetodoPago, alias: v.alias.trim(), ultimos4: v.ultimos4,
            });
            avisar('Método de pago tokenizado y guardado');
            alAgregar(metodo);
          }),
        )}
      >
        <p className="rounded-lg bg-sky-50 p-3 text-xs text-sky-900">
          Simulación: el proveedor de pagos capturaría tus datos y nos entregaría un token. Aquí solo se piden los últimos 4 dígitos.
        </p>
        <Selector etiqueta="Tipo" {...form.campo('tipo')}>
          {Object.entries(TIPOS_METODO).map(([valor, { nombre }]) => <option key={valor} value={valor}>{nombre}</option>)}
        </Selector>
        <Campo etiqueta="Alias" placeholder="Ej. Visa del trabajo" maxLength={50} {...form.campo('alias')} />
        <Campo
          etiqueta="Últimos 4 dígitos" inputMode="numeric" autoComplete="off" {...digitos}
          onChange={(e) => digitos.onChange({ target: { value: e.target.value.replace(/\D/g, '').slice(0, 4) } })}
        />
        {envio.error && <Alerta>{envio.error}</Alerta>}
        <Boton type="submit" className="w-full" cargando={envio.enviando}>
          {envio.enviando ? 'Tokenizando…' : 'Guardar método'}
        </Boton>
      </form>
    </Modal>
  );
}
