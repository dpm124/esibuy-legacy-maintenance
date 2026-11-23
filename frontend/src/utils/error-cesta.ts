import { HttpErrorResponse } from '@angular/common/http';

export function mensajeErrorCesta(error: HttpErrorResponse, nombre: string): string {
  if (error.status === 0) {
    return 'No se pudo conectar con ESIBuy. Comprueba que el servidor esté disponible.';
  }
  if (error.status === 403) {
    return `«${nombre}» es exclusivo para clientes Premium.`;
  }
  if (error.status === 409) {
    return `No hay stock suficiente de «${nombre}»; puede haberse agotado. Revisa tu cesta.`;
  }
  return 'No se pudo añadir el producto a la cesta. Inténtalo de nuevo.';
}
