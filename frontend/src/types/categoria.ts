export interface Categoria {
  id: string;
  nombre: string;
  /** Puede faltar en categorías creadas antes de que se añadiera la descripción. */
  descripcion: string | null;
  fechaCreacion: string;
  fechaModificacion: string | null;
}

/** Datos que se envían al crear o editar una categoría. */
export interface DatosCategoria {
  nombre: string;
  descripcion: string;
}

/** Categoría resumida para desplegables (por ejemplo, el del registro de vendedores). */
export interface CategoriaOpcion {
  id: string;
  nombre: string;
}
