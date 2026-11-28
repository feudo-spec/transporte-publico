import type { Rol, Usuario, UUID } from '../../types';
import { ApiError } from '../errores';
import { db } from './db';

/** Simula la latencia de red y entrega copias, como haría una respuesta JSON. */
export async function responder<T>(operacion: () => T, ms = 400): Promise<T> {
  await new Promise((resolver) => setTimeout(resolver, ms));
  const resultado = operacion();
  return resultado === undefined ? resultado : structuredClone(resultado);
}

export function fallar(codigo: string, mensaje: string): never {
  throw new ApiError(codigo, mensaje);
}

export const buscarUsuario = (id: UUID) =>
  db.usuarios.find((u) => u.idUsuario === id) ?? fallar('NO_ENCONTRADO', 'Usuario no encontrado');

export function sinPassword({ password: _, ...usuario }: Usuario & { password: string }): Usuario {
  return usuario;
}

export function usuarioActual() {
  return db.sesion ? buscarUsuario(db.sesion) : fallar('NO_AUTENTICADO', 'Tu sesión ha terminado');
}

/**
 * En el prototipo el selector de rol permite probar la vista de administrador con cualquier cuenta,
 * por eso solo se exige sesión. El backend debe exigir el rol del token.
 */
export function exigirSesion(_rol: Rol) {
  return usuarioActual();
}

export const nombreCompleto = (u: Usuario) => `${u.nombres} ${u.apellidos}`;

/** Total recargado en el mes actual a todas las tarjetas de un usuario. */
export function recargadoEsteMes(usuarioId: UUID) {
  const propias = new Set(db.tarjetas.filter((t) => t.usuarioId === usuarioId).map((t) => t.id));
  const hoy = new Date();
  return db.transacciones.reduce((total, m) => {
    const f = new Date(m.fecha);
    const cuenta = m.tipo === 'RECARGA' && propias.has(m.tarjetaId)
      && f.getMonth() === hoy.getMonth() && f.getFullYear() === hoy.getFullYear();
    return cuenta ? total + m.monto : total;
  }, 0);
}

/** Límite familiar que aplica a un usuario dependiente, si lo tiene. */
export const limiteDe = (usuarioId: UUID) =>
  db.grupos.flatMap((g) => g.miembros).find((m) => m.usuarioId === usuarioId)?.limiteMensualRecarga;
