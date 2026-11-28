import { nuevoId } from '../../utils/id';
import type { AuthService } from '../contratos';
import { fallar, responder } from './comun';
import { db } from './db';

const mismoTexto = (a: string, b: string) => a.trim().toLowerCase() === b.trim().toLowerCase();

export const auth: AuthService = {
  login: ({ correo, password }) =>
    responder(() => {
      const u = db.usuarios.find((x) => mismoTexto(x.correo, correo));
      if (!u || u.password !== password) fallar('CREDENCIALES_INVALIDAS', 'Correo o contraseña incorrectos');
      if (!u.activo) fallar('USUARIO_DESACTIVADO', 'Tu cuenta está desactivada. Contacta a un administrador.');
      db.sesion = u.idUsuario;
      return { accessToken: 'token-simulado', refreshToken: 'refresh-simulado', tipo: 'Bearer', expiraEn: 900 };
    }),

  registro: ({ password, ...datos }) =>
    responder(() => {
      if (db.usuarios.some((u) => mismoTexto(u.correo, datos.correo))) {
        fallar('CORREO_YA_REGISTRADO', 'Ese correo ya está registrado');
      }
      if (db.usuarios.some((u) => mismoTexto(u.cedula, datos.cedula))) {
        fallar('CEDULA_YA_REGISTRADA', 'Esa cédula ya está registrada');
      }
      const idUsuario = nuevoId();
      db.usuarios.push({ ...datos, idUsuario, password, roles: ['USUARIO'], activo: true, creadoEn: new Date().toISOString() });
      return { idUsuario };
    }),

  logout: () =>
    responder(() => {
      db.sesion = null;
    }, 100),
};
