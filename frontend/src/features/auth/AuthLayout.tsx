import type { ReactNode } from 'react';
import { Marca } from '../../components/layout/AppLayout';

export function AuthLayout({ titulo, children }: { titulo: string; children: ReactNode }) {
  return (
    <div className="flex min-h-dvh flex-col items-center bg-linear-to-b from-sky-950 to-teal-800 px-4 py-8 sm:justify-center">
      <div className="mb-6 text-white"><Marca /></div>
      <main className="w-full max-w-lg rounded-2xl bg-white p-5 shadow-2xl sm:p-8">
        <h1 className="mb-5 text-2xl font-bold text-sky-950">{titulo}</h1>
        {children}
      </main>
      <p className="mt-4 text-center text-xs text-sky-100">Proyecto académico con datos ficticios. No ingreses información real.</p>
    </div>
  );
}
