export type RolUsuario = 'ADMIN' | 'VENDEDOR' | 'CLIENTE';
export type EstadoUsuario = 'ACTIVO' | 'INACTIVO' | 'BLOQUEADO';

export interface Usuario {
  id: string;
  nombre: string;
  apellidos: string;
  email: string;
  rol: RolUsuario;
  estado: EstadoUsuario;
  fechaRegistro: string;
}

export interface UsuarioSesion {
  email: string;
  nombre: string;
  rol: RolUsuario;
  token?: string;
  imagen?: string | null;
}

export type TipoCliente = 'NORMAL' | 'PREMIUM';

/** Detalle de un usuario para el formulario de edición del administrador (HU-25). */
export interface UsuarioDetalle {
  id: string;
  rol: RolUsuario;
  estado: EstadoUsuario;
  nombre: string;
  apellidos: string;
  email: string;
  telefono: string | null;
  dni: string | null;
  fechaNacimiento: string | null;
  tipoCliente: TipoCliente | null;
  nombreComercial: string | null;
  categoriaId: string | null;
  sede: string | null;
}

/** Lo que el administrador puede cambiar de un usuario; los campos de otro rol van a null. */
export interface DatosEdicionUsuario {
  nombre: string;
  apellidos: string;
  email: string;
  telefono: string | null;
  dni: string | null;
  fechaNacimiento: string | null;
  tipoCliente: TipoCliente | null;
  nombreComercial: string | null;
  categoriaId: string | null;
  sede: string | null;
}

export interface DatosNuevoAdministrador {
  nombre: string;
  apellidos: string;
  email: string;
  password: string;
  sede: string | null;
}
