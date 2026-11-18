/** Producto del vendedor con su media de estrellas y el número de valoraciones recibidas (PBI 286). */
export interface ProductoValorado {
  id: string;
  nombre: string;
  /** Ruta de la imagen del producto, o null si no tiene. */
  imagen: string | null;
  media: number;
  total: number;
}

/**
 * Valoraciones de la tienda del vendedor (PBI 286): su nota media y los diez productos mejor y peor valorados.
 * La nota media es null mientras ningún cliente haya valorado un producto suyo.
 */
export interface ValoracionesVendedor {
  notaMedia: number | null;
  totalValoraciones: number;
  mejorValorados: ProductoValorado[];
  peorValorados: ProductoValorado[];
}
