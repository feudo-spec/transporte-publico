import { useState } from 'react';
import { Boton } from '../../components/ui/Boton';
import { Campo } from '../../components/ui/Campo';
import { Alerta } from '../../components/ui/Estados';
import { Modal } from '../../components/ui/Modal';
import { useAvisar } from '../../context/Avisos';
import { useEnvio } from '../../hooks/useEnvio';
import { api } from '../../services';
import type { Beneficio } from '../../types';

const TIPOS = ['application/pdf', 'image/jpeg', 'image/png'];
const MAXIMO_MB = 5;

function errorArchivo(archivo?: File) {
  if (!archivo) return 'Adjunta el documento de soporte';
  if (!TIPOS.includes(archivo.type)) return 'Solo se admiten archivos PDF, JPG o PNG';
  if (archivo.size === 0) return 'El archivo está vacío';
  return archivo.size > MAXIMO_MB * 1024 * 1024 ? `El archivo supera ${MAXIMO_MB} MB` : '';
}

export function SolicitarModal({ beneficio, alCerrar, alEnviar }: { beneficio: Beneficio; alCerrar(): void; alEnviar(): void }) {
  const [archivo, setArchivo] = useState<File>();
  const [acepta, setAcepta] = useState(false);
  const [intentado, setIntentado] = useState(false);
  const envio = useEnvio();
  const avisar = useAvisar();
  const error = errorArchivo(archivo);

  return (
    <Modal titulo={`Solicitar: ${beneficio.nombre}`} alCerrar={alCerrar} bloqueado={envio.enviando}>
      <form
        noValidate
        className="space-y-4"
        onSubmit={(e) => {
          e.preventDefault();
          setIntentado(true);
          if (error || !acepta) return;
          envio.ejecutar(async () => {
            await api.beneficios.solicitar(beneficio.id, archivo!);
            avisar('Solicitud enviada. Quedó pendiente de revisión.');
            alEnviar();
          });
        }}
      >
        <ul className="list-disc space-y-1 rounded-lg bg-sky-50 py-3 pr-3 pl-7 text-sm text-sky-900">
          {beneficio.requisitos.map((r) => <li key={r}>{r}</li>)}
        </ul>
        <Campo
          etiqueta="Documento de soporte" type="file" accept=".pdf,.jpg,.jpeg,.png"
          ayuda={`PDF, JPG o PNG de hasta ${MAXIMO_MB} MB`}
          // El tamaño y el tipo se avisan al elegir; la falta de archivo, al enviar.
          error={(archivo || intentado) && error ? error : undefined}
          onChange={(e) => setArchivo(e.target.files?.[0])}
        />
        <label className="flex gap-2 text-sm">
          <input type="checkbox" className="mt-1" checked={acepta} onChange={(e) => setAcepta(e.target.checked)} />
          Declaro que la información y el documento son verídicos.
        </label>
        {intentado && !acepta && <p className="text-xs font-medium text-rose-700">Debes aceptar la declaración</p>}
        {envio.error && <Alerta>{envio.error}</Alerta>}
        <Boton type="submit" className="w-full" cargando={envio.enviando}>Enviar solicitud</Boton>
      </form>
    </Modal>
  );
}
