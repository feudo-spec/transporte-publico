import { CreditCard, Landmark, Smartphone, type LucideIcon } from 'lucide-react';
import type { TipoMetodoPago } from '../../types';

export const TIPOS_METODO: Record<TipoMetodoPago, { nombre: string; icono: LucideIcon }> = {
  VISA: { nombre: 'Visa', icono: CreditCard },
  MASTERCARD: { nombre: 'Mastercard', icono: CreditCard },
  YAPPY: { nombre: 'Yappy', icono: Smartphone },
  ACH: { nombre: 'Cuenta ACH', icono: Landmark },
};
