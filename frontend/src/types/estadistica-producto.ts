/** Estadísticas de un producto del catálogo del vendedor. */
export interface EstadisticaProducto {
  productoId: string;
  nombre: string;
  imagen: string | null;
  unidadesVendidas: number;
  importeTotalCentimos: number;
}
