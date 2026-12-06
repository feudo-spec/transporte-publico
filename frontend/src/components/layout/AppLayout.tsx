import {
  BadgePercent, Bus, ClipboardCheck, CreditCard, History, IdCard, LogOut, Menu, PlusCircle, ShieldCheck, TrainFront, UserRound, Users,
  UsersRound, Wallet, type LucideIcon,
} from 'lucide-react';
import { useEffect, useState } from 'react';
import { NavLink, Outlet, useLocation } from 'react-router';
import { nombreDe, useSesion } from '../../context/Sesion';
import { USANDO_MOCK } from '../../services';
import type { Rol } from '../../types';
import { Boton } from '../ui/Boton';
import { Modal } from '../ui/Modal';

interface Enlace { ruta: string; texto: string; icono: LucideIcon }

const PERFIL: Enlace = { ruta: '/perfil', texto: 'Mi perfil', icono: UserRound };

const MENUS: Record<Rol, Enlace[]> = {
  USUARIO: [
    { ruta: '/', texto: 'Tarjetas', icono: Wallet },
    { ruta: '/recargar', texto: 'Recargar', icono: PlusCircle },
    { ruta: '/historial', texto: 'Historial', icono: History },
    { ruta: '/pagos-pasaje', texto: 'Pagos de pasaje', icono: Bus },
    { ruta: '/metodos-pago', texto: 'Métodos de pago', icono: CreditCard },
    { ruta: '/beneficios', texto: 'Beneficios', icono: BadgePercent },
    { ruta: '/familia', texto: 'Cuenta familiar', icono: UsersRound },
    PERFIL,
  ],
  ADMINISTRADOR: [
    { ruta: '/admin/solicitudes', texto: 'Solicitudes', icono: ClipboardCheck },
    { ruta: '/admin/usuarios', texto: 'Usuarios', icono: Users },
    { ruta: '/admin/tarjetas', texto: 'Emitir tarjetas', icono: IdCard },
    PERFIL,
  ],
};

/** En móvil, los primeros enlaces van en la barra y el resto en "Más". */
const EN_BARRA = 3;

export function AppLayout() {
  const { usuario, salir } = useSesion();
  const rolActivo = usuario!.rol;
  const [menuAbierto, setMenuAbierto] = useState(false);
  const { pathname } = useLocation();
  const enlaces = MENUS[rolActivo];
  const esAdmin = rolActivo === 'ADMINISTRADOR';

  useEffect(() => {
    setMenuAbierto(false);
    window.scrollTo({ top: 0 });
  }, [pathname]);

  const enlace = ({ ruta, texto, icono: Icono }: Enlace, clase: (activo: boolean) => string) => (
    <NavLink key={ruta} to={ruta} end={ruta === '/'} className={({ isActive }) => clase(isActive)} onClick={() => setMenuAbierto(false)}>
      <Icono aria-hidden className="h-5 w-5 shrink-0" />
      {texto}
    </NavLink>
  );
  const fila = (activo: boolean, oscuro: boolean) =>
    `flex items-center gap-3 rounded-lg px-3 py-3 text-sm font-medium ${
      activo ? 'bg-teal-600 text-white' : oscuro ? 'text-sky-100 hover:bg-white/10' : 'text-slate-700 hover:bg-slate-100'
    }`;

  return (
    <div className="min-h-dvh lg:flex">
      <aside className="sticky top-0 hidden h-dvh w-64 shrink-0 flex-col gap-6 overflow-y-auto bg-sky-950 p-4 text-white lg:flex">
        <div className="space-y-3">
          <Marca />
          {esAdmin && <InsigniaAdmin />}
        </div>
        <nav aria-label="Principal" className="flex flex-col gap-1">
          {enlaces.map((e) => enlace(e, (a) => fila(a, true)))}
        </nav>
        <div className="mt-auto space-y-3">
          <p className="truncate text-sm">{nombreDe(usuario!)}</p>
          <button type="button" onClick={salir} className="flex w-full items-center gap-3 rounded-lg px-3 py-2 text-sm text-sky-100 hover:bg-white/10">
            <LogOut aria-hidden className="h-5 w-5" /> Cerrar sesión
          </button>
        </div>
      </aside>

      <div className="min-w-0 flex-1">
        <header className="flex items-center justify-between gap-3 bg-sky-950 px-4 py-3 text-white lg:hidden">
          <Marca />
          {esAdmin ? <InsigniaAdmin /> : <span className="rounded-full bg-white/10 px-3 py-1 text-xs">Usuario</span>}
        </header>
        <main className="mx-auto max-w-5xl px-4 pt-5 pb-28 lg:px-8 lg:pt-8 lg:pb-10">
          {/* La clave reinicia el estado de la página al cambiar de ruta. */}
          <Outlet key={pathname} />
        </main>
      </div>

      <nav aria-label="Principal móvil" className="fixed inset-x-0 bottom-0 z-20 flex border-t border-slate-200 bg-white pb-[env(safe-area-inset-bottom)] lg:hidden">
        {enlaces.slice(0, EN_BARRA).map((e) =>
          enlace(e, (a) => `flex flex-1 flex-col items-center gap-1 py-2 text-xs font-medium ${a ? 'text-teal-700' : 'text-slate-500'}`),
        )}
        <button
          type="button" onClick={() => setMenuAbierto(true)} aria-haspopup="dialog"
          className={`flex flex-1 flex-col items-center gap-1 py-2 text-xs font-medium ${
            enlaces.slice(EN_BARRA).some((e) => e.ruta === pathname) ? 'text-teal-700' : 'text-slate-500'
          }`}
        >
          <Menu aria-hidden className="h-5 w-5" /> Más
        </button>
      </nav>

      {menuAbierto && (
        <Modal titulo="Menú" alCerrar={() => setMenuAbierto(false)}>
          <nav aria-label="Más opciones" className="flex flex-col gap-1">
            {enlaces.slice(EN_BARRA).map((e) => enlace(e, (a) => fila(a, false)))}
          </nav>
          <div className="mt-4 space-y-3 border-t border-slate-200 pt-4">
            <Boton variante="secundario" className="w-full" onClick={salir}>
              <LogOut aria-hidden className="h-4 w-4" /> Cerrar sesión
            </Boton>
          </div>
        </Modal>
      )}
    </div>
  );
}

function InsigniaAdmin() {
  return (
    <span className="inline-flex items-center gap-1.5 rounded-full bg-amber-400 px-3 py-1 text-xs font-bold tracking-wide text-amber-950 uppercase">
      <ShieldCheck aria-hidden className="h-4 w-4" /> Admin
    </span>
  );
}

export function Marca() {
  return (
    <div className="flex items-center gap-2">
      <TrainFront aria-hidden className="h-7 w-7 shrink-0 text-teal-300" />
      <span className="leading-tight font-bold">
        Transporte Público
        <span className="block text-xs font-normal opacity-80">Metro y Metrobus{USANDO_MOCK ? ' · Datos simulados' : ''}</span>
      </span>
    </div>
  );
}
