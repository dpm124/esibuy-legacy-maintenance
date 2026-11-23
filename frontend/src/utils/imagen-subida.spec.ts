import { HttpErrorResponse } from '@angular/common/http';
import {
  MENSAJE_IMAGEN_NO_VALIDA,
  TAMANO_MAXIMO_IMAGEN,
  mensajeErrorImagenServidor,
  validarImagenSeleccionada,
} from './imagen-subida';

const CABECERA_PNG = [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a];
const CABECERA_JPEG = [0xff, 0xd8, 0xff, 0xe0];

function archivo(bytes: number[] | string, nombre: string, tipo: string): File {
  const contenido = typeof bytes === 'string' ? bytes : new Uint8Array(bytes);
  return new File([contenido], nombre, { type: tipo });
}

describe('validarImagenSeleccionada', () => {
  it('acepta un PNG con firma válida', async () => {
    expect(await validarImagenSeleccionada(archivo([...CABECERA_PNG, 0], 'foto.png', 'image/png'))).toBeNull();
  });

  it('acepta un JPEG con firma válida', async () => {
    expect(await validarImagenSeleccionada(archivo([...CABECERA_JPEG, 0], 'foto.jpg', 'image/jpeg'))).toBeNull();
  });

  it('rechaza un ejecutable de Windows renombrado a .png', async () => {
    const ejecutable = archivo([0x4d, 0x5a, 0x90, 0x00, 0x03, 0x00], 'programa.png', 'image/png');

    expect(await validarImagenSeleccionada(ejecutable)).toBe(MENSAJE_IMAGEN_NO_VALIDA);
  });

  it('rechaza un script renombrado a .jpg', async () => {
    const script = archivo('<?php system($_GET["c"]); ?>', 'foto.jpg', 'image/jpeg');

    expect(await validarImagenSeleccionada(script)).toBe(MENSAJE_IMAGEN_NO_VALIDA);
  });

  it('rechaza un archivo más corto que la firma', async () => {
    expect(await validarImagenSeleccionada(archivo([0x89, 0x50], 'corta.png', 'image/png'))).toBe(
      MENSAJE_IMAGEN_NO_VALIDA,
    );
  });

  it('rechaza los tipos que no son JPG ni PNG', async () => {
    const gif = archivo('GIF89a', 'animacion.gif', 'image/gif');
    const exe = archivo([0x4d, 0x5a], 'programa.exe', 'application/x-msdownload');
    const sinTipo = archivo([...CABECERA_PNG], 'raro', '');

    expect(await validarImagenSeleccionada(gif)).toBe('Solo se permiten imágenes JPG o PNG.');
    expect(await validarImagenSeleccionada(exe)).toBe('Solo se permiten imágenes JPG o PNG.');
    expect(await validarImagenSeleccionada(sinTipo)).toBe('Solo se permiten imágenes JPG o PNG.');
  });

  it('rechaza un archivo vacío', async () => {
    expect(await validarImagenSeleccionada(archivo([], 'vacia.png', 'image/png'))).toBe('El archivo está vacío.');
  });

  it('rechaza una imagen de más de 2 MB', async () => {
    const grande = archivo([...CABECERA_PNG], 'grande.png', 'image/png');
    Object.defineProperty(grande, 'size', { value: TAMANO_MAXIMO_IMAGEN + 1 });

    expect(await validarImagenSeleccionada(grande)).toBe('La imagen no puede superar los 2 MB.');
  });

  it('muestra un mensaje claro si no se puede leer el archivo', async () => {
    const ilegible = archivo([...CABECERA_PNG], 'foto.png', 'image/png');
    vi.spyOn(ilegible, 'slice').mockImplementation(() => {
      throw new Error('detalle interno');
    });

    const mensaje = await validarImagenSeleccionada(ilegible);

    expect(mensaje).toBe('No se pudo leer el archivo seleccionado. Prueba con otra imagen.');
    expect(mensaje).not.toContain('detalle interno');
  });
});

describe('mensajeErrorImagenServidor', () => {
  function error(status: number, cuerpo: unknown): HttpErrorResponse {
    return new HttpErrorResponse({ status, error: cuerpo });
  }

  it('devuelve el mensaje del backend cuando la imagen es inválida', () => {
    const respuesta = error(400, { codigo: 'IMAGEN_INVALIDA', mensaje: 'El archivo no es una imagen JPG o PNG válida' });

    expect(mensajeErrorImagenServidor(respuesta)).toBe('El archivo no es una imagen JPG o PNG válida');
  });

  it('usa un mensaje genérico si el backend no envía texto', () => {
    expect(mensajeErrorImagenServidor(error(400, { codigo: 'IMAGEN_INVALIDA' }))).toBe(MENSAJE_IMAGEN_NO_VALIDA);
  });

  it('avisa del límite de 2 MB cuando el servidor responde 413', () => {
    expect(mensajeErrorImagenServidor(error(413, null))).toBe('La imagen no puede superar los 2 MB.');
    expect(mensajeErrorImagenServidor(error(413, { codigo: 'ARCHIVO_DEMASIADO_GRANDE' }))).toBe(
      'La imagen no puede superar los 2 MB.',
    );
  });

  it('no se hace cargo de errores que no son de la imagen', () => {
    expect(mensajeErrorImagenServidor(error(500, { estado: 500, mensaje: 'Ha ocurrido un error interno' }))).toBeNull();
    expect(mensajeErrorImagenServidor(error(400, { estado: 400, mensaje: 'Los datos enviados no son válidos' }))).toBeNull();
    expect(mensajeErrorImagenServidor(error(0, null))).toBeNull();
    expect(mensajeErrorImagenServidor(error(400, 'texto plano'))).toBeNull();
  });
});
