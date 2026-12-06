import { api } from '../../services';

// la recarga que se mandó a PayPal y todavía no volvió por la página de retorno o de cancelado
const CLAVE = 'recarga-en-paypal';

export function recordarEnPaypal(id: string) {
  sessionStorage.setItem(CLAVE, id);
}

export function olvidarEnPaypal() {
  sessionStorage.removeItem(CLAVE);
}

/**
 * Si el usuario volvió de PayPal con "Atrás", la recarga queda PENDIENTE y ocupa el límite familiar
 * hasta que el backend la rechaza a las 3 horas; se cancela al volver a la página de recarga.
 * Si PayPal ya la cobró, el backend no deja cancelarla y no pasa nada.
 */
export async function cancelarAbandonada() {
  const id = sessionStorage.getItem(CLAVE);
  if (!id) return;
  olvidarEnPaypal();
  try {
    await api.recargas.cancelar(id);
  } catch {
    // ya estaba cobrada o resuelta
  }
}
