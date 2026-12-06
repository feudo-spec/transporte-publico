import { nuevoId } from '../../utils/id';
import type { AuthService } from '../contratos';
import { guardarTokens } from '../sesionGuardada';
import { exigirAdmin, fallar, responder } from './comun';
import { db } from './db';

const mismoTexto = (a: string, b: string) => a.trim().toLowerCase() === b.trim().toLowerCase();

/** Token con el mismo payload que emite auth-service, sin firma real. */
const tokenSimulado = (sub: string, correo: string, rol: string) =>
  `simulado.${btoa(JSON.stringify({ sub, correo, roles: [rol] })).replace(/=+$/, '')}.firma`;

export const auth: AuthService = {
  login: ({ correo, password }) =>
    responder(() => {
      const u = db.usuarios.find((x) => mismoTexto(x.correo, correo));
      if (!u || u.password !== password) fallar('CREDENCIALES_INVALIDAS', 'Correo o contraseña incorrectos');
      if (u.estado !== 'ACTIVO') fallar('USUARIO_DESACTIVADO', 'La cuenta está desactivada');
      const tokens = { accessToken: tokenSimulado(u.idUsuario, u.correo, u.rol), refreshToken: 'refresh-simulado' };
      guardarTokens(tokens);
      return { ...tokens, tipo: 'Bearer' as const, expiraEn: 900 };
    }),

  registro: ({ password, telefono, ...datos }) =>
    responder(() => {
      if (db.usuarios.some((u) => mismoTexto(u.correo, datos.correo))) fallar('CORREO_YA_REGISTRADO', 'Ese correo ya está registrado');
      const idUsuario = nuevoId();
      db.usuarios.push({
        ...datos, idUsuario, password, telefono: telefono ?? null, rol: 'USUARIO', estado: 'ACTIVO', fechaRegistro: new Date().toISOString(),
      });
      return { idUsuario };
    }),

  logout: () => responder(() => { guardarTokens(null); }, 100),

  roles: () => responder(() => {
    exigirAdmin();
    return ROLES;
  }),

  rolesDe: (ids) => responder(() => {
    exigirAdmin();
    return Object.fromEntries(db.usuarios.filter((u) => ids.includes(u.idUsuario)).map((u) => [u.idUsuario, u.rol]));
  }),

  asignarRol: (idUsuario, rol) => responder(() => {
    const yo = exigirAdmin();
    const u = db.usuarios.find((x) => x.idUsuario === idUsuario) ?? fallar('USUARIO_NO_ENCONTRADO', 'El usuario no existe');
    if (u.idUsuario === yo.idUsuario && rol !== 'ADMINISTRADOR') {
      fallar('OPERACION_INVALIDA', 'No puedes quitarte el rol de administrador a ti mismo');
    }
    u.rol = rol;
  }),
};

const ROLES = [
  {
    nombre: 'USUARIO', descripcion: 'Usuario de la tarjeta de transporte',
    permisos: ['BENEFICIO_SOLICITAR', 'FAMILIA_ADMINISTRAR', 'HISTORIAL_CONSULTAR', 'PERFIL_GESTIONAR', 'RECARGA_REALIZAR', 'TARJETA_CONSULTAR'],
  },
  { nombre: 'ADMINISTRADOR', descripcion: 'Gestiona usuarios y beneficios', permisos: ['BENEFICIO_EVALUAR', 'ROL_ASIGNAR', 'USUARIO_ADMINISTRAR'] },
  { nombre: 'VALIDADOR', descripcion: 'Cliente del simulador de validadores de Metro y Metrobus', permisos: ['TARJETA_REGISTRAR_USO'] },
];
