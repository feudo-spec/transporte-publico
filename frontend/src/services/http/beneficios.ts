import type { Pagina, Solicitud, TipoBeneficio } from '../../types';
import type { BeneficiosService } from '../contratos';
import { get, pedir, post, put } from './cliente';

export const beneficios: BeneficiosService = {
  tipos: () => get<TipoBeneficio[]>('/api/beneficios/tipos'),
  misSolicitudes: () => get<Solicitud[]>('/api/beneficios/solicitudes/mias'),

  solicitar(idTipoBeneficio, idTarjeta, documento) {
    const formulario = new FormData();
    formulario.set('idTipoBeneficio', String(idTipoBeneficio));
    formulario.set('idTarjeta', String(idTarjeta));
    formulario.set('documento', documento);
    return post<Solicitud>('/api/beneficios/solicitudes', undefined, { formulario });
  },

  pendientes: (pagina) => get<Pagina<Solicitud>>('/api/beneficios/solicitudes', { estado: 'PENDIENTE', pagina, tamano: 20 }),
  resolver: (idSolicitud, resolucion) => put<Solicitud>(`/api/beneficios/solicitudes/${idSolicitud}/resolucion`, resolucion),
  documento: (solicitud) => pedir<Blob>('GET', solicitud.documentoUrl, { respuesta: 'blob' }),
};
