import { createContext, useContext, useState, type ReactNode } from 'react';
import { useNavigate } from 'react-router';
import { api } from '../services';
import type { LoginRequest, Rol, Usuario } from '../types';

interface Sesion {
  usuario: Usuario | null;
  rolActivo: Rol;
  iniciar(datos: LoginRequest): Promise<void>;
  salir(): Promise<void>;
  /** Selector del prototipo; en producción el rol viene del token. */
  cambiarRol(rol: Rol): void;
  actualizarUsuario(usuario: Usuario): void;
}

const Contexto = createContext<Sesion | null>(null);

export function ProveedorSesion({ children }: { children: ReactNode }) {
  const [usuario, setUsuario] = useState<Usuario | null>(null);
  const [rolActivo, setRol] = useState<Rol>('USUARIO');
  const navegar = useNavigate();
  const inicio = (rol: Rol) => (rol === 'ADMINISTRADOR' ? '/admin/solicitudes' : '/');

  const sesion: Sesion = {
    usuario,
    rolActivo,
    async iniciar(datos) {
      await api.auth.login(datos);
      const perfil = await api.usuarios.perfil();
      const rol = perfil.roles.includes('ADMINISTRADOR') ? 'ADMINISTRADOR' : 'USUARIO';
      setRol(rol);
      setUsuario(perfil);
      navegar(inicio(rol), { replace: true });
    },
    async salir() {
      await api.auth.logout();
      setUsuario(null);
      navegar('/login', { replace: true });
    },
    cambiarRol(rol) {
      setRol(rol);
      navegar(inicio(rol));
    },
    actualizarUsuario: setUsuario,
  };

  return <Contexto.Provider value={sesion}>{children}</Contexto.Provider>;
}

export function useSesion() {
  const sesion = useContext(Contexto);
  if (!sesion) throw new Error('useSesion requiere ProveedorSesion');
  return sesion;
}
