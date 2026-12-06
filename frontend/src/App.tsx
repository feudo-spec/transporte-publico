import type { ReactNode } from 'react';
import { Navigate, Route, Routes, useLocation } from 'react-router';
import { AppLayout } from './components/layout/AppLayout';
import { Cargando } from './components/ui/Estados';
import { inicioDe, useSesion } from './context/Sesion';
import { EmitirTarjetasPage } from './features/admin/EmitirTarjetasPage';
import { SolicitudesPage } from './features/admin/SolicitudesPage';
import { UsuariosPage } from './features/admin/UsuariosPage';
import { LoginPage } from './features/auth/LoginPage';
import { RegistroPage } from './features/auth/RegistroPage';
import { BeneficiosPage } from './features/beneficios/BeneficiosPage';
import { FamiliaPage } from './features/familia/FamiliaPage';
import { PerfilPage } from './features/perfil/PerfilPage';
import { MetodosPagoPage } from './features/recargas/MetodosPagoPage';
import { RecargaPage } from './features/recargas/RecargaPage';
import { CanceladoPaypalPage, RetornoPaypalPage } from './features/recargas/RetornoPaypalPage';
import { TarjetasPage } from './features/tarjetas/TarjetasPage';
import { HistorialPage } from './features/transacciones/HistorialPage';
import { PagosPasajePage } from './features/transacciones/PagosPasajePage';
import type { Rol } from './types';

/** Solo controla la navegación; el backend revisa los roles en cada petición. */
function SoloRol({ rol, children }: { rol: Rol; children: ReactNode }) {
  const { usuario } = useSesion();
  if (usuario!.rol !== rol) return <Navigate to={inicioDe(usuario!)} replace />;
  return children;
}

export default function App() {
  const { usuario, cargando } = useSesion();
  const { pathname, search } = useLocation();

  if (cargando) return <Cargando texto="Cargando sesión…" />;

  if (!usuario) {
    return (
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/registro" element={<RegistroPage />} />
        <Route path="*" element={<Navigate to="/login" replace state={pathname === '/' ? undefined : { desde: pathname + search }} />} />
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
        <Route path="/recargas/paypal/retorno" element={usuarioRuta(<RetornoPaypalPage />)} />
        <Route path="/recargas/paypal/cancelado" element={usuarioRuta(<CanceladoPaypalPage />)} />
        <Route path="/historial" element={usuarioRuta(<HistorialPage />)} />
        <Route path="/pagos-pasaje" element={usuarioRuta(<PagosPasajePage />)} />
        <Route path="/metodos-pago" element={usuarioRuta(<MetodosPagoPage />)} />
        <Route path="/beneficios" element={usuarioRuta(<BeneficiosPage />)} />
        <Route path="/familia" element={usuarioRuta(<FamiliaPage />)} />
        <Route path="/perfil" element={<PerfilPage />} />
        <Route path="/admin/solicitudes" element={adminRuta(<SolicitudesPage />)} />
        <Route path="/admin/usuarios" element={adminRuta(<UsuariosPage />)} />
        <Route path="/admin/tarjetas" element={adminRuta(<EmitirTarjetasPage />)} />
        <Route path="*" element={<Navigate to={inicioDe(usuario)} replace />} />
      </Route>
    </Routes>
  );
}
