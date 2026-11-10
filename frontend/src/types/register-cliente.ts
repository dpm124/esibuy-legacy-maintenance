export interface RegisterCliente {
  nombre: string;
  apellidos: string;
  fechaNacimiento: string;
  dni: string;
  email: string;
  password: string;
  telefono: string;
  imagen: string | null;
  tipoCliente: 'NORMAL' | 'PREMIUM';
}