import type { Api } from './contratos';
import * as http from './http';
import * as mock from './mock';

/** Con VITE_USAR_MOCK=true el front funciona sin backend, con datos simulados. */
export const USANDO_MOCK = import.meta.env.VITE_USAR_MOCK === 'true';

export const api: Api = USANDO_MOCK ? mock.api : http.api;

export { CUENTAS_DEMO } from './mock/db';
export { esError, mensajeError } from './errores';
