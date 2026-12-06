import { Link, useLocation } from 'react-router';
import { Boton } from '../../components/ui/Boton';
import { Campo } from '../../components/ui/Campo';
import { Alerta } from '../../components/ui/Estados';
import { useSesion } from '../../context/Sesion';
import { useEnvio } from '../../hooks/useEnvio';
import { useFormulario } from '../../hooks/useFormulario';
import { CUENTAS_DEMO, USANDO_MOCK } from '../../services';
import { correo, requerido } from '../../utils/validaciones';
import { AuthLayout } from './AuthLayout';

export function LoginPage() {
  const { iniciar, expirada } = useSesion();
  const registrado = (useLocation().state as { correo?: string } | null)?.correo;
  const form = useFormulario({ correo: registrado ?? '', password: '' }, { correo, password: requerido(72) });
  const envio = useEnvio();

  return (
    <AuthLayout titulo="Iniciar sesión">
      {registrado && (
        <p role="status" className="mb-4 rounded-xl bg-emerald-50 p-3 text-sm text-emerald-800">
          Cuenta creada. Inicia sesión para continuar.
        </p>
      )}
      {expirada && !registrado && (
        <p role="status" className="mb-4 rounded-xl bg-amber-50 p-3 text-sm text-amber-900">
          Tu sesión expiró. Vuelve a iniciar sesión.
        </p>
      )}
      <form noValidate className="space-y-4" onSubmit={form.enviar((v) => envio.ejecutar(() => iniciar(v)))}>
        <Campo etiqueta="Correo electrónico" type="email" autoComplete="username" {...form.campo('correo')} />
        <Campo etiqueta="Contraseña" type="password" autoComplete="current-password" {...form.campo('password')} />
        {envio.error && <Alerta>{envio.error}</Alerta>}
        <Boton type="submit" className="w-full" cargando={envio.enviando}>Entrar</Boton>
      </form>
      <p className="mt-4 text-center text-sm">
        ¿No tienes cuenta? <Link to="/registro" className="font-semibold text-teal-800 underline">Regístrate</Link>
      </p>
      {USANDO_MOCK && <div className="mt-6 border-t border-slate-200 pt-4">
        <p className="mb-2 text-xs font-medium text-slate-500">Acceso rápido de prueba</p>
        <div className="grid gap-2 sm:grid-cols-2">
          {CUENTAS_DEMO.map(({ etiqueta, ...cuenta }) => (
            <Boton key={cuenta.correo} variante="secundario" disabled={envio.enviando} onClick={() => envio.ejecutar(() => iniciar(cuenta))}>
              {etiqueta}
            </Boton>
          ))}
        </div>
      </div>}
    </AuthLayout>
  );
}
