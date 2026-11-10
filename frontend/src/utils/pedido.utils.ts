const LONGITUD_REFERENCIA = 6;

/** Referencia corta de un pedido ("#2DF9E4"), las últimas cifras de su id. */
export function referenciaDePedido(id: string): string {
  return '#' + id.slice(-LONGITUD_REFERENCIA).toUpperCase();
}

/** Suma las unidades de todas las líneas de un pedido. */
export function contarArticulos(lineas: { cantidad: number }[]): number {
  return lineas.reduce((total, linea) => total + linea.cantidad, 0);
}