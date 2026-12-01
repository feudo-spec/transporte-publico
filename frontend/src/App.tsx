import type { ReactNode } from 'react';
import { Navigate, Route, Routes } from 'react-router';
import { AppLayout } from './components/layout/AppLayout';
import { useSesion } from './context/Sesion';
import { SolicitudesPage } from './features/admin/SolicitudesPage';
import { UsuariosPage } from './features/admin/UsuariosPage';
import { LoginPage } from './features/auth/LoginPage';
import { RegistroPage } from './features/auth/RegistroPage';
import { BeneficiosPage } from './features/beneficios/BeneficiosPage';
import { FamiliaPage } from './features/familia/FamiliaPage';
import { PerfilPage } from './features/perfil/PerfilPage';
import { MetodosPagoPage } from './features/recargas/MetodosPagoPage';
import { RecargaPage } from './features/recargas/RecargaPage';
import { TarjetasPage } from './features/tarjetas/TarjetasPage';
import { HistorialPage } from './features/transacciones/HistorialPage';
import type { Rol } from './types';

/** El backend debe repetir esta validación; aquí solo se controla la navegación. */
function SoloRol({ rol, children }: { rol: Rol; children: ReactNode }) {
  const { rolActivo } = useSesion();
  if (rolActivo !== rol) return <Navigate to={rolActivo === 'ADMINISTRADOR' ? '/admin/solicitudes' : '/'} replace />;
  return children;
}

export default function App() {
  const { usuario } = useSesion();

  if (!usuario) {
    return (
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/registro" element={<RegistroPage />} />
        <Route path="*" element={<Navigate to="/login" replace />} />
      </Routes>
    );
  }

  const usuarioRuta = (pagina: ReactNode) => <SoloRol rol="USUARIO">{pagina}</SoloRol>;
  const adminRuta = (pagina: ReactNode) => <SoloRol rol="ADMINISTRADOR">{pagina}</SoloRol>;

  return (
    <Routes>
      <Route element={<AppLayout />}>
        <Route path="/" element={usuarioRuta(<TarjetasPage />)} />
        <Route path="/recargar" element={usuarioRuta(<RecargaPage />)} />
        <Route path="/metodos-pago" element={usuarioRuta(<MetodosPagoPage />)} />
        <Route path="/historial" element={usuarioRuta(<HistorialPage />)} />
        <Route path="/beneficios" element={usuarioRuta(<BeneficiosPage />)} />
        <Route path="/familia" element={usuarioRuta(<FamiliaPage />)} />
        <Route path="/perfil" element={<PerfilPage />} />
        <Route path="/admin/solicitudes" element={adminRuta(<SolicitudesPage />)} />
        <Route path="/admin/usuarios" element={adminRuta(<UsuariosPage />)} />
        <Route path="*" element={usuarioRuta(<Navigate to="/" replace />)} />
      </Route>
    </Routes>
  );
}
