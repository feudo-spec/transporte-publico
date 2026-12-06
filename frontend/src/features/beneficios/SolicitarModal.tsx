import { useState } from 'react';
import { SelectorTarjeta } from '../../components/tarjetas/SelectorTarjeta';
import { operable } from '../../components/tarjetas/utilidades';
import { Boton } from '../../components/ui/Boton';
import { Campo } from '../../components/ui/Campo';
import { Alerta } from '../../components/ui/Estados';
import { Modal } from '../../components/ui/Modal';
import { useAvisar } from '../../context/Avisos';
import { useEnvio } from '../../hooks/useEnvio';
import { api } from '../../services';
import type { Solicitud, Tarjeta, TipoBeneficio } from '../../types';
import { ocupaTarjeta } from './estados';

const TIPOS = ['application/pdf', 'image/jpeg', 'image/png'];
const MAXIMO_MB = 5;

function errorArchivo(archivo?: File) {
  if (!archivo) return 'Adjunta el documento de soporte';
  if (!TIPOS.includes(archivo.type)) return 'Solo se admiten archivos PDF, JPG o PNG';
  if (archivo.size === 0) return 'El archivo está vacío';
  return archivo.size > MAXIMO_MB * 1024 * 1024 ? `El archivo supera ${MAXIMO_MB} MB` : '';
}

export function SolicitarModal({ tipo, tarjetas, solicitudes, alCerrar, alEnviar }: {
  tipo: TipoBeneficio; tarjetas: Tarjeta[]; solicitudes: Solicitud[]; alCerrar(): void; alEnviar(): void;
}) {
  const ocupadas = new Set(solicitudes.filter(ocupaTarjeta).map((s) => s.idTarjeta));
  const disponible = (t: Tarjeta) => operable(t) && !ocupadas.has(t.idTarjeta);
  const [tarjeta, setTarjeta] = useState(tarjetas.find(disponible)?.idTarjeta);
  const [archivo, setArchivo] = useState<File>();
  const [acepta, setAcepta] = useState(false);
  const [intentado, setIntentado] = useState(false);
  const envio = useEnvio();
  const avisar = useAvisar();
  const error = errorArchivo(archivo);

  return (
    <Modal titulo={`Solicitar: ${tipo.nombre}`} alCerrar={alCerrar} bloqueado={envio.enviando}>
      <form
        noValidate
        className="space-y-4"
        onSubmit={(e) => {
          e.preventDefault();
          setIntentado(true);
          if (error || !acepta || tarjeta === undefined) return;
          envio.ejecutar(async () => {
            await api.beneficios.solicitar(tipo.idTipoBeneficio, tarjeta, archivo!);
            avisar('Solicitud enviada. Quedó pendiente de revisión.');
            alEnviar();
          });
        }}
      >
        <p className="rounded-lg bg-sky-50 p-3 text-sm text-sky-900"><strong>Requisitos:</strong> {tipo.requisitos}</p>
        {tarjetas.length === 0 ? <Alerta>Vincula una tarjeta para poder solicitar el beneficio.</Alerta> : (
          <SelectorTarjeta
            seleccion={tarjeta} alElegir={setTarjeta}
            opciones={tarjetas.map((t) => ({
              tarjeta: t,
              deshabilitada: !disponible(t),
              nota: !operable(t) ? 'No está activa' : ocupadas.has(t.idTarjeta) ? 'Ya tiene una solicitud o beneficio' : undefined,
            }))}
          />
        )}
        {intentado && tarjeta === undefined && <p className="text-xs font-medium text-rose-700">Ninguna de tus tarjetas puede recibir este beneficio</p>}
        <Campo
          etiqueta="Documento de soporte" type="file" accept=".pdf,.jpg,.jpeg,.png"
          ayuda={`PDF, JPG o PNG de hasta ${MAXIMO_MB} MB`}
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
