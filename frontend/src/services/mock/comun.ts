import type { Pagina, UUID } from '../../types';
import { ApiError } from '../errores';
import { datosDelToken, leerTokens } from '../sesionGuardada';
import { db, type UsuarioDb } from './db';

/** Simula la latencia de red y entrega copias, como haría una respuesta JSON. */
export async function responder<T>(operacion: () => T, ms = 300): Promise<T> {
  await new Promise((resolver) => setTimeout(resolver, ms));
  const resultado = operacion();
  return resultado === undefined ? resultado : structuredClone(resultado);
}

export function fallar(codigo: string, mensaje: string): never {
  throw new ApiError(codigo, mensaje);
}

export const buscarUsuario = (id: UUID) =>
  db.usuarios.find((u) => u.idUsuario === id) ?? fallar('USUARIO_NO_ENCONTRADO', 'Usuario no encontrado');

export function sinPassword({ password: _p, rol: _r, ...usuario }: UsuarioDb) {
  return usuario;
}

/** El usuario sale del token simulado, igual que en el backend. */
export function usuarioActual(): UsuarioDb {
  const tokens = leerTokens();
  if (!tokens) fallar('NO_AUTENTICADO', 'Tu sesión terminó. Inicia sesión de nuevo.');
  return buscarUsuario(datosDelToken(tokens.accessToken).idUsuario);
}

export function exigirAdmin() {
  const u = usuarioActual();
  if (u.rol !== 'ADMINISTRADOR') fallar('ACCESO_DENEGADO', 'No tiene permiso para esta operación');
  return u;
}

export const nombreCompleto = (u: UsuarioDb) => `${u.nombres} ${u.apellidos}`;

export function paginar<T>(lista: T[], pagina = 0, tamano = 20): Pagina<T> {
  return {
    contenido: lista.slice(pagina * tamano, (pagina + 1) * tamano), pagina, tamano,
    totalElementos: lista.length, totalPaginas: Math.ceil(lista.length / tamano),
  };
}

/** Lo recargado este mes a las tarjetas de un usuario, como lo cuenta recargas-service. */
export function recargadoEsteMes(usuarioId: UUID) {
  const hoy = new Date();
  const propias = new Set(db.tarjetas.filter((t) => t.usuarioId === usuarioId).map((t) => t.idTarjeta));
  return db.recargas
    .filter((r) => propias.has(r.tarjetaId) && r.estado !== 'RECHAZADA')
    .filter((r) => { const f = new Date(r.fechaSolicitud); return f.getMonth() === hoy.getMonth() && f.getFullYear() === hoy.getFullYear(); })
    .reduce((total, r) => total + r.monto, 0);
}

export const grupoDeTitular = (usuarioId: UUID) => db.grupos.find((g) => g.titularId === usuarioId);
