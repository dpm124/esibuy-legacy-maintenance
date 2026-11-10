/** Lo que el detalle necesita para pintar las valoraciones de un producto (HU-19). */
export interface ValoracionProducto {
  /** Media de estrellas, null si todavía no hay valoraciones. */
  media: number | null;
  numeroValoraciones: number;
  puedeValorar: boolean;
  /** Puntuación que el propio cliente ya dio, null si todavía no ha valorado. */
  miPuntuacion: number | null;
  /** Por qué no puede valorar (ya valoró o no ha recibido el producto); null si puede. */
  motivo: string | null;
}

/** Respuesta del backend al publicar una valoración. */
export interface ValoracionPublicada {
  productoId: string;
  puntuacion: number;
  fecha: string;
}
