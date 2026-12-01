import type { Api } from './contratos';
import { auth } from './mock/auth';
import { beneficios } from './mock/beneficios';
import { familias } from './mock/familias';
import { recargas } from './mock/recargas';
import { tarjetas } from './mock/tarjetas';
import { transacciones } from './mock/transacciones';
import { usuarios } from './mock/usuarios';

/** Punto único de intercambio entre los datos simulados y los clientes REST. */
export const api: Api = { auth, usuarios, tarjetas, recargas, transacciones, beneficios, familias };

export { CUENTAS_DEMO } from './mock/db';
export { mensajeError } from './errores';
