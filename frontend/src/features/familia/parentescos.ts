import type { Parentesco } from '../../types';
import { formatoDinero, textoACentavos } from '../../utils/dinero';
import type { Regla } from '../../utils/validaciones';

export const PARENTESCOS: Record<Parentesco, string> = {
  HIJO: 'Hijo/a', CONYUGE: 'Cónyuge', PADRE: 'Padre o madre', OTRO: 'Otro',
};

export const limiteMensual: Regla = (v) => {
  const c = textoACentavos(v);
  return c === null || c < 100 || c > 50000 ? `Entre ${formatoDinero(100)} y ${formatoDinero(50000)}` : '';
};
