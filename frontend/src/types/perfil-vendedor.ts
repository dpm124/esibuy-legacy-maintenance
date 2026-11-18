/** Perfil del vendedor autenticado (HDU 332). */
export interface PerfilVendedor {
  nombre: string;
  apellidos: string;
  email: string;
  nombreComercial: string;
  categoriaId: string;
  dni: string;
  telefono: string | null;
  imagen: string | null;
  fechaRegistro: string | null;
}

/** Datos que el vendedor puede modificar (HDU 332): el correo y la contraseña no se cambian aquí. */
export interface DatosPerfilVendedor {
  nombre: string;
  apellidos: string;
  nombreComercial: string;
  categoriaId: string;
  dni: string;
  telefono: string;
}
