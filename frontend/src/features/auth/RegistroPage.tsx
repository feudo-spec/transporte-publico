import { Link, useNavigate } from 'react-router';
import { Boton } from '../../components/ui/Boton';
import { Campo } from '../../components/ui/Campo';
import { Alerta } from '../../components/ui/Estados';
import { useEnvio } from '../../hooks/useEnvio';
import { useFormulario } from '../../hooks/useFormulario';
import { api } from '../../services';
import { aFechaLocal } from '../../utils/fechas';
import { cedula, correo, fechaPasada, password, requerido, telefono } from '../../utils/validaciones';
import { AuthLayout } from './AuthLayout';

const VACIO = {
  nombres: '', apellidos: '', cedula: '', fechaNacimiento: '', correo: '', telefono: '', password: '', confirmacion: '',
};

export function RegistroPage() {
  const navegar = useNavigate();
  const envio = useEnvio();
  const form = useFormulario(VACIO, {
    nombres: requerido(80), apellidos: requerido(80), cedula, fechaNacimiento: fechaPasada, correo, telefono, password,
    confirmacion: (v, valores) => (!v ? 'Campo obligatorio' : v !== valores.password ? 'Las contraseñas no coinciden' : ''),
  });

  return (
    <AuthLayout titulo="Crear cuenta">
      <form
        noValidate
        className="space-y-4"
        onSubmit={form.enviar(({ confirmacion: _, ...v }) =>
          envio.ejecutar(async () => {
            const datos = {
              ...v, nombres: v.nombres.trim(), apellidos: v.apellidos.trim(),
              cedula: v.cedula.trim().toUpperCase(), correo: v.correo.trim().toLowerCase(), telefono: v.telefono.trim() || undefined,
            };
            await api.auth.registro(datos);
            navegar('/login', { state: { correo: datos.correo } });
          }),
        )}
      >
        <div className="grid gap-4 sm:grid-cols-2">
          <Campo etiqueta="Nombre" autoComplete="given-name" {...form.campo('nombres')} />
          <Campo etiqueta="Apellidos" autoComplete="family-name" {...form.campo('apellidos')} />
          <Campo etiqueta="Cédula" placeholder="8-123-456" {...form.campo('cedula')} />
          <Campo etiqueta="Fecha de nacimiento" type="date" max={aFechaLocal(new Date())} {...form.campo('fechaNacimiento')} />
          <Campo etiqueta="Correo electrónico" type="email" autoComplete="email" {...form.campo('correo')} />
          <Campo etiqueta="Teléfono (opcional)" type="tel" autoComplete="tel" placeholder="6000-0000" {...form.campo('telefono')} />
          <Campo etiqueta="Contraseña" type="password" autoComplete="new-password" ayuda="Mínimo 8 caracteres" {...form.campo('password')} />
          <Campo etiqueta="Confirmar contraseña" type="password" autoComplete="new-password" {...form.campo('confirmacion')} />
        </div>
        {envio.error && <Alerta>{envio.error}</Alerta>}
        <Boton type="submit" className="w-full" cargando={envio.enviando}>Registrarme</Boton>
      </form>
      <p className="mt-4 text-center text-sm">
        ¿Ya tienes cuenta? <Link to="/login" className="font-semibold text-teal-800 underline">Inicia sesión</Link>
      </p>
    </AuthLayout>
  );
}
