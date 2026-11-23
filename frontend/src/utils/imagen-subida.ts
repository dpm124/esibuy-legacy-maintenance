import { HttpErrorResponse } from '@angular/common/http';

/** Tamaño máximo de una imagen subida: el mismo límite que aplica el backend (2 MB). */
export const TAMANO_MAXIMO_IMAGEN = 2 * 1024 * 1024;

const TIPOS_PERMITIDOS = ['image/jpeg', 'image/png'];

/** Firma binaria (magic numbers) con la que empieza un PNG: 89 50 4E 47 0D 0A 1A 0A. */
const FIRMA_PNG = [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a];

/** Firma binaria con la que empieza un JPEG: FF D8 FF. */
const FIRMA_JPEG = [0xff, 0xd8, 0xff];

export const MENSAJE_IMAGEN_NO_VALIDA = 'El archivo no es una imagen JPG o PNG válida.';
const MENSAJE_IMAGEN_GRANDE = 'La imagen no puede superar los 2 MB.';

function empiezaPor(bytes: Uint8Array, firma: number[]): boolean {
  return bytes.length >= firma.length && firma.every((valor, indice) => bytes[indice] === valor);
}

/**
 * Comprueba en el navegador que el archivo elegido es una imagen JPG o PNG real.
 *
 * El tipo (`archivo.type`) lo deduce el navegador de la extensión, así que un ejecutable
 * renombrado a «foto.png» llega como «image/png». Por eso se leen también los primeros bytes
 * y se comparan con la firma de PNG y de JPEG. Es solo una ayuda para dar feedback rápido:
 * la comprobación que cuenta es la del backend, que vuelve a validar y recodifica la imagen.
 *
 * @param archivo archivo elegido en el formulario
 * @returns mensaje de error para el usuario, o null si el archivo puede enviarse
 */
export async function validarImagenSeleccionada(archivo: File): Promise<string | null> {
  if (!TIPOS_PERMITIDOS.includes(archivo.type)) {
    return 'Solo se permiten imágenes JPG o PNG.';
  }

  if (archivo.size === 0) {
    return 'El archivo está vacío.';
  }

  if (archivo.size > TAMANO_MAXIMO_IMAGEN) {
    return MENSAJE_IMAGEN_GRANDE;
  }

  let cabecera: Uint8Array;

  try {
    cabecera = new Uint8Array(await archivo.slice(0, FIRMA_PNG.length).arrayBuffer());
  } catch {
    return 'No se pudo leer el archivo seleccionado. Prueba con otra imagen.';
  }

  if (!empiezaPor(cabecera, FIRMA_PNG) && !empiezaPor(cabecera, FIRMA_JPEG)) {
    return MENSAJE_IMAGEN_NO_VALIDA;
  }

  return null;
}

/**
 * Traduce un error del servidor relacionado con la imagen subida a un mensaje claro.
 * No muestra detalles técnicos: solo textos pensados para el usuario.
 *
 * @param error respuesta de error del backend
 * @returns mensaje para el usuario, o null si el error no tiene que ver con la imagen
 */
export function mensajeErrorImagenServidor(error: HttpErrorResponse): string | null {
  const cuerpo = error.error as { codigo?: unknown; mensaje?: unknown } | null | undefined;

  if (error.status === 413 || cuerpo?.codigo === 'ARCHIVO_DEMASIADO_GRANDE') {
    return MENSAJE_IMAGEN_GRANDE;
  }

  if (error.status === 400 && cuerpo?.codigo === 'IMAGEN_INVALIDA') {
    return typeof cuerpo.mensaje === 'string' && cuerpo.mensaje ? cuerpo.mensaje : MENSAJE_IMAGEN_NO_VALIDA;
  }

  return null;
}
