/** Dirección de envío de un cliente, tal y como la devuelve GET /api/direcciones (HU-04). */
export interface Direccion {
  id: string;
  calle: string;
  /** Texto y no número: admite valores como "12B" o "s/n". */
  numero: string;
  /** Piso, puerta o escalera; null si no tiene. */
  pisoPuerta: string | null;
  codigoPostal: string;
  ciudad: string;
  provincia: string;
  /**
   * HU-08 y HU-09: true si está en un pedido pagado que todavía no ha finalizado. Mientras lo esté no se puede
   * modificar ni eliminar (la página desactiva sus botones y explica por qué).
   */
  enPedidoSinFinalizar?: boolean;
}

/** HU-05 y HU-08: datos que se envían en POST /api/direcciones (nueva) o PUT /api/direcciones/{id} (modificar). */
export interface DatosDireccion {
  calle: string;
  numero: string;
  pisoPuerta: string | null;
  codigoPostal: string;
  ciudad: string;
  provincia: string;
}
