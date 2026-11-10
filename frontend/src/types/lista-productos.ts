export interface ListaProductos {
  id: string;
  usuarioId: string;
  nombre: string;
  esFavoritos: boolean;
  productosId: string[];
}