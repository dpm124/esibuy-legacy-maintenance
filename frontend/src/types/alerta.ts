/**
 * Alerta de producto nuevo en una categoría favorita del cliente, tal y como la devuelve GET /api/alertas
 * (HDU 292). El backend la genera cuando se da de alta un producto de una de esas categorías.
 */
export interface AlertaProductoNuevo {
  id: string;
  /** Id del producto nuevo: sirve para abrir su detalle en el catálogo. */
  productoId: string;
  nombreProducto: string;
  /** Nombre de la categoría favorita del cliente por la que se le avisa. */
  categoria: string;
  /** Momento en que se generó, en formato ISO (por ejemplo "2026-11-18T10:00:00Z"). */
  fecha: string;
  leida: boolean;
  /** Tipo de alerta; ausente en respuestas/fixtures antiguos equivale a PRODUCTO_NUEVO. */
  tipo?: 'PRODUCTO_NUEVO' | 'FAVORITO_DISPONIBLE' | 'FAVORITO_PRECIO_BAJA';
  precioAnterior?: number | null;
  precioNuevo?: number | null;
}
