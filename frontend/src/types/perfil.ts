import { TipoCliente } from './usuario';

/** Perfil del cliente autenticado (HU-03). */
export interface PerfilCliente {
  nombre: string;
  apellidos: string;
  email: string;
  dni: string;
  telefono: string;
  fechaNacimiento: string;
  tipoCliente: TipoCliente;
  imagen: string | null;
  fechaRegistro: string | null;
  categoriasFavoritas?: string[];
}

/** Datos que el cliente puede modificar (HU-35): el email y la contraseña no se cambian aquí.
 * El tipoCliente no se edita directamente desde el perfil (HDU 329 / Tarea 331).
 */
export interface DatosPerfil {
  nombre: string;
  apellidos: string;
  dni: string;
  telefono: string;
  fechaNacimiento: string;
  tipoCliente?: TipoCliente;
}

/** Configuración de factores de autenticación adicionales (HDU 367 / Tarea 373). */
export interface ConfiguracionSeguridad {
  segundoFactorHabilitado: boolean;
  tercerFactorHabilitado: boolean;
  totpConfigurado: boolean;
}
