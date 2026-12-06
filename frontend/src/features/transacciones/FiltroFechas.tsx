import { Boton } from '../../components/ui/Boton';
import { Campo } from '../../components/ui/Campo';
import { aFechaLocal } from '../../utils/fechas';

export function FiltroFechas({ desde, hasta, alCambiar }: { desde: string; hasta: string; alCambiar(desde: string, hasta: string): void }) {
  const hoy = aFechaLocal(new Date());
  return (
    <div className="grid gap-3 sm:grid-cols-[1fr_1fr_auto] sm:items-end">
      <Campo etiqueta="Desde" type="date" max={hasta || hoy} value={desde} onChange={(e) => alCambiar(e.target.value, hasta)} />
      <Campo etiqueta="Hasta" type="date" min={desde} max={hoy} value={hasta} onChange={(e) => alCambiar(desde, e.target.value)} />
      <Boton variante="secundario" disabled={!desde && !hasta} onClick={() => alCambiar('', '')}>Limpiar fechas</Boton>
    </div>
  );
}

export const rangoInvalido = (desde: string, hasta: string) => !!desde && !!hasta && desde > hasta;
