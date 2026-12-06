import { Boton } from '../../components/ui/Boton';
import { Campo } from '../../components/ui/Campo';
import { Alerta } from '../../components/ui/Estados';
import { Modal } from '../../components/ui/Modal';
import { guardarAlias } from '../../components/tarjetas/utilidades';
import { useAvisar } from '../../context/Avisos';
import { useEnvio } from '../../hooks/useEnvio';
import { useFormulario } from '../../hooks/useFormulario';
import { api } from '../../services';
import type { Tarjeta } from '../../types';
import { numeroTarjeta } from '../../utils/validaciones';

export function AsociarTarjetaModal({ alCerrar, alAsociar }: { alCerrar(): void; alAsociar(t: Tarjeta): void }) {
  const form = useFormulario(
    { numero: '', alias: '' },
    { numero: numeroTarjeta, alias: (v) => (v.trim().length > 30 ? 'Máximo 30 caracteres' : '') },
  );
  const envio = useEnvio();
  const avisar = useAvisar();
  const numero = form.campo('numero');

  return (
    <Modal titulo="Vincular tarjeta" alCerrar={alCerrar} bloqueado={envio.enviando}>
      <form
        noValidate
        className="space-y-4"
        onSubmit={form.enviar((v) =>
          envio.ejecutar(async () => {
            const tarjeta = await api.tarjetas.vincular(v.numero.replace(/\s/g, ''));
            guardarAlias(tarjeta, v.alias);
            avisar('Tarjeta vinculada');
            alAsociar(tarjeta);
          }),
        )}
      >
        <Campo
          etiqueta="Número de la tarjeta de transporte" inputMode="numeric" autoComplete="off" placeholder="0000 0000"
          ayuda="Los 8 dígitos impresos en tu tarjeta. Conserva el saldo que tenga." {...numero}
          onChange={(e) => numero.onChange({ target: { value: e.target.value.replace(/\D/g, '').slice(0, 8).replace(/(.{4})(?=.)/, '$1 ') } })}
        />
        <Campo etiqueta="Nombre para identificarla (opcional)" maxLength={30} ayuda="Se guarda solo en este navegador" {...form.campo('alias')} />
        {envio.error && <Alerta>{envio.error}</Alerta>}
        <Boton type="submit" className="w-full" cargando={envio.enviando}>Vincular</Boton>
      </form>
    </Modal>
  );
}
