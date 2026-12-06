import { createContext, useContext, useEffect, useState, type ReactNode } from 'react';
import { useLocation, useNavigate } from 'react-router';
import { api } from '../services';
import { ApiError, esError } from '../services/errores';
import { datosDelToken, guardarTokens, leerTokens, SESION_EXPIRADA } from '../services/sesionGuardada';
import type { LoginRequest, Usuario, UsuarioSesion } from '../types';

interface Sesion {
  usuario: UsuarioSesion | null;
  /** Mientras se recupera la sesión guardada al abrir la página. */
  cargando: boolean;
  /** La sesión se cerró sola porque el token ya no sirve. */
  expirada: boolean;
  iniciar(datos: LoginRequest): Promise<void>;
  salir(): Promise<void>;
  actualizarPerfil(perfil: Usuario): void;
}

const Contexto = createContext<Sesion | null>(null);

export const inicioDe = (u: UsuarioSesion) => (u.rol === 'ADMINISTRADOR' ? '/admin/solicitudes' : '/');

// el rol sale del token; el perfil lo tiene usuarios-service (el admin inicial no tiene)
async function cargarUsuario(): Promise<UsuarioSesion | null> {
  const tokens = leerTokens();
  if (!tokens) return null;
  const datos = datosDelToken(tokens.accessToken);
  let perfil = await buscarPerfil();
  // usuarios-service crea el perfil con el evento del registro: si alguien entra justo despues de registrarse
  // puede no existir todavia, asi que se espera un momento y se pregunta otra vez
  if (perfil === undefined && datos.rol === 'USUARIO') {
    await new Promise((listo) => setTimeout(listo, 1500));
    perfil = await buscarPerfil();
  }
  return { ...datos, perfil: perfil ?? null };
}

/** undefined si el perfil no existe (todavía). */
async function buscarPerfil(): Promise<Usuario | null | undefined> {
  try {
    return await api.usuarios.perfil();
  } catch (e) {
    // si el token ya no sirve se cierra la sesion; con otros errores (429, sin conexion) se sigue sin perfil
    if (e instanceof ApiError && e.status === 401) throw e;
    return esError(e, 'PERFIL_NO_ENCONTRADO') ? undefined : null;
  }
}

export function ProveedorSesion({ children }: { children: ReactNode }) {
  const [usuario, setUsuario] = useState<UsuarioSesion | null>(null);
  const [cargando, setCargando] = useState(true);
  const [expirada, setExpirada] = useState(false);
  const navegar = useNavigate();
  const ubicacion = useLocation();

  useEffect(() => {
    // App manda a /login recordando la página en la que estaba
    const terminar = () => {
      guardarTokens(null);
      setExpirada(true);
      setUsuario(null);
    };
    cargarUsuario().then(setUsuario, terminar).finally(() => setCargando(false));
    window.addEventListener(SESION_EXPIRADA, terminar);
    return () => window.removeEventListener(SESION_EXPIRADA, terminar);
  }, []);

  const sesion: Sesion = {
    usuario,
    cargando,
    expirada,
    async iniciar(datos) {
      await api.auth.login(datos);
      setExpirada(false);
      const nuevo = await cargarUsuario();
      setUsuario(nuevo);
      // si venía de una página protegida (por ejemplo, la vuelta de PayPal) se regresa a ella
      const desde = (ubicacion.state as { desde?: string } | null)?.desde;
      navegar(desde ?? inicioDe(nuevo!), { replace: true });
    },
    async salir() {
      try {
        await api.auth.logout();
      } catch {
        // los tokens ya se borraron; si el servidor no respondio igual se sale
      }
      setExpirada(false);
      setUsuario(null);
      navegar('/login', { replace: true });
    },
    actualizarPerfil(perfil) {
      setUsuario((u) => (u ? { ...u, perfil } : u));
    },
  };

  return <Contexto.Provider value={sesion}>{children}</Contexto.Provider>;
}

export function useSesion() {
  const sesion = useContext(Contexto);
  if (!sesion) throw new Error('useSesion requiere ProveedorSesion');
  return sesion;
}

/** Nombre para mostrar: el del perfil o, si no hay, el correo. */
export const nombreDe = (u: UsuarioSesion) => (u.perfil ? `${u.perfil.nombres} ${u.perfil.apellidos}` : u.correo);
