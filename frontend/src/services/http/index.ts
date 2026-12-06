import type { Api } from '../contratos';
import { auth } from './auth';
import { beneficios } from './beneficios';
import { familias } from './familias';
import { recargas } from './recargas';
import { tarjetas } from './tarjetas';
import { transacciones } from './transacciones';
import { usuarios } from './usuarios';

export const api: Api = { auth, usuarios, tarjetas, recargas, transacciones, beneficios, familias };
