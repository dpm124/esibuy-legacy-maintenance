/*
 * HU-04 Consultar direcciones — pruebas de la página "Mis direcciones".
 *
 * Condición de satisfacción: "El cliente puede consultar todas las direcciones de envío que tiene guardadas
 * en su cuenta y acceder desde el listado a las opciones de añadir, modificar o eliminar una dirección."
 *   → 'muestra todas las direcciones…', 'cada dirección da acceso a modificar y eliminar…',
 *     'HU-05: "Añadir dirección" abre la ventana…'
 * Además, los estados de la página (cargando, vacía y error) que piden las reglas visuales del equipo.
 *
 * HU-05 Añadir dirección (desde esta página): "El cliente puede registrar una nueva dirección de envío
 * en su cuenta…" → 'HU-05: al guardar, la dirección nueva aparece la primera de la lista…'.
 * Las reglas del formulario se prueban en pages/formulario-direccion/formulario-direccion.component.spec.ts.
 *
 * HU-08 Modificar dirección y HU-09 Eliminar dirección (desde esta página). Condiciones: "El cliente puede
 * modificar / eliminar una dirección guardada, excepto si está vinculada a un pedido pagado que todavía no ha
 * finalizado. Si el pedido ha finalizado, o no se ha completado la compra, sí se puede."
 *   → 'HU-08: "Modificar" abre la ventana…', 'HU-08: al guardar los cambios…',
 *     'HU-09: "Eliminar" pide confirmación…', 'HU-09: al confirmar…',
 *     'HU-08 y HU-09: una dirección de un pedido pagado sin finalizar…' (el backend dice cuál está en uno así)
 *     y 'HU-09: si el backend no deja eliminarla…' (el backend lo comprueba también, por si la página no está al día).
 *
 * Cómo funcionan: no hay backend. HttpTestingController intercepta la petición GET /api/direcciones
 * y cada prueba decide qué "responde el servidor" (una lista, una lista vacía o un error).
 * Después se mira el HTML que ha pintado la página.
 */
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { URL_DIRECCIONES } from '../../../services/identidad/direccion.service';
import { Direccion } from '../../../types/direccion';
import { DireccionesComponent } from './direcciones.component';

// Datos de ejemplo: tres direcciones, una de ellas sin piso (pisoPuerta: null)
const DIRECCIONES: Direccion[] = [
  {
    id: 'd1',
    calle: 'Calle Toledo',
    numero: '12',
    pisoPuerta: '3º B',
    codigoPostal: '13001',
    ciudad: 'Ciudad Real',
    provincia: 'Ciudad Real',
  },
  {
    id: 'd2',
    calle: 'Paseo de la Universidad',
    numero: '4',
    pisoPuerta: null,
    codigoPostal: '13071',
    ciudad: 'Ciudad Real',
    provincia: 'Ciudad Real',
  },
  {
    id: 'd3',
    calle: 'Calle Mayor',
    numero: '25',
    pisoPuerta: '1º A',
    codigoPostal: '13500',
    ciudad: 'Puertollano',
    provincia: 'Ciudad Real',
  },
];

describe('DireccionesComponent (HU-04)', () => {
  let fixture: ComponentFixture<DireccionesComponent>;
  let http: HttpTestingController;
  let elemento: HTMLElement;

  // Antes de cada prueba: se crea la página con un HttpClient de pruebas y se pinta por primera vez.
  // Al pintarse se ejecuta ngOnInit, así que la petición GET /api/direcciones queda pendiente de respuesta.
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [DireccionesComponent],
      // provideRouter: la página lleva el enlace "Volver a mi perfil" (routerLink)
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(DireccionesComponent);
    http = TestBed.inject(HttpTestingController);
    elemento = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  // Después de cada prueba: comprueba que no ha quedado ninguna petición sin responder ni ninguna de más
  afterEach(() => http.verify());

  /** Responde a la petición pendiente de GET /api/direcciones con esas direcciones. */
  function responder(direcciones: Direccion[]): void {
    const peticion = http.expectOne(URL_DIRECCIONES);
    expect(peticion.request.method).toBe('GET');
    peticion.flush(direcciones);
    fixture.detectChanges();
  }

  /** Responde a la petición pendiente con un error HTTP del servidor. */
  function responderError(status: number): void {
    http.expectOne(URL_DIRECCIONES).flush(null, { status, statusText: 'Error' });
    fixture.detectChanges();
  }

  // Ayudas: las tarjetas pintadas y el texto de un elemento (con los espacios normalizados)
  const tarjetas = () => Array.from(elemento.querySelectorAll('.lista-direcciones .tarjeta-direccion'));
  const texto = (selector: string) => elemento.querySelector(selector)?.textContent?.replaceAll(/\s+/g, ' ').trim();

  /** Pulsa un botón (dentro de la página o de una tarjeta) y vuelve a pintar. */
  function pulsar(selector: string, dentroDe: ParentNode = elemento): void {
    (dentroDe.querySelector(selector) as HTMLElement).click();
    fixture.detectChanges();
  }

  it('tiene el enlace "Volver a mi perfil", encima del título', () => {
    responder([]);

    expect(elemento.querySelector('.enlace-volver')?.getAttribute('href')).toBe('/perfil');
    expect(texto('.enlace-volver')).toBe('arrow_back Volver a mi perfil');
  });

  it('mientras llegan las direcciones indica que se están cargando', () => {
    expect(texto('output.visually-hidden')).toBe('Cargando tus direcciones…');
    expect(elemento.querySelectorAll('.tarjeta-cargando')).toHaveLength(3);
    responder([]);
    expect(elemento.querySelector('.tarjeta-cargando')).toBeNull();
  });

  it('muestra todas las direcciones guardadas, en el orden que envía el servidor', () => {
    responder(DIRECCIONES);

    expect(tarjetas()).toHaveLength(3);
    expect(tarjetas().map((t) => t.querySelector('.linea-calle')?.textContent?.trim())).toEqual([
      'Calle Toledo, 12',
      'Paseo de la Universidad, 4',
      'Calle Mayor, 25',
    ]);
    expect(texto('.result-count')).toBe('3 direcciones');
  });

  it('cada tarjeta muestra el piso solo si lo tiene, y el código postal, la ciudad y la provincia', () => {
    responder(DIRECCIONES);
    const [casa, universidad] = tarjetas();

    expect(casa.querySelector('.linea-piso')?.textContent).toContain('3º B');
    expect(casa.querySelector('.linea-localidad')?.textContent?.trim()).toBe('13001 Ciudad Real');
    expect(casa.querySelector('.linea-provincia')?.textContent?.trim()).toBe('Ciudad Real');
    expect(universidad.querySelector('.linea-piso')).toBeNull();
  });

  it('con una sola dirección el contador va en singular', () => {
    responder([DIRECCIONES[0]]);
    expect(texto('.result-count')).toBe('1 dirección');
  });

  it('cada dirección da acceso a modificar y eliminar, con un nombre accesible que dice cuál es', () => {
    responder(DIRECCIONES);
    const universidad = tarjetas()[1];

    expect(universidad.querySelector('.boton-modificar')?.getAttribute('aria-label')).toBe(
      'Modificar la dirección Paseo de la Universidad, 4',
    );
    expect(universidad.querySelector('.boton-eliminar')?.getAttribute('aria-label')).toBe(
      'Eliminar la dirección Paseo de la Universidad, 4',
    );
    // Ya no queda ningún aviso de "Muy pronto…"
    pulsar('.boton-modificar', universidad);
    expect(elemento.querySelector('.aviso-info')).toBeNull();
  });

  it('el aviso de arriba se puede ocultar con su botón ✕', () => {
    responder(DIRECCIONES);
    eliminarConfirmando(tarjetas()[1]);
    http.expectOne(`${URL_DIRECCIONES}/d2`).flush(null, { status: 204, statusText: 'No Content' });
    fixture.detectChanges();
    expect(elemento.querySelector('output.aviso-exito')).not.toBeNull();

    pulsar('.cerrar-aviso');
    expect(elemento.querySelector('output.aviso')).toBeNull();
  });

  // ---- HU-08: modificar dirección desde "Mis direcciones" ----

  /** Valor de un campo del formulario de la ventana. */
  const valorDe = (campo: string) =>
    (elemento.querySelector(`app-formulario-direccion [formcontrolname="${campo}"]`) as HTMLInputElement).value;

  it('HU-08: "Modificar" abre la ventana "Modificar dirección" con los datos de esa dirección', () => {
    responder(DIRECCIONES);

    pulsar('.boton-modificar', tarjetas()[2]);

    expect(texto('app-formulario-direccion dialog h2')).toBe('Modificar dirección');
    expect(valorDe('calle')).toBe('Calle Mayor');
    expect(valorDe('numero')).toBe('25');
    expect(valorDe('pisoPuerta')).toBe('1º A');
    expect(valorDe('codigoPostal')).toBe('13500');
    expect(valorDe('ciudad')).toBe('Puertollano');
    expect(texto('app-formulario-direccion .boton-guardar')).toBe('Guardar cambios');
  });

  it('HU-08: al guardar los cambios, la tarjeta se actualiza en su sitio y se confirma en verde', () => {
    responder(DIRECCIONES);
    pulsar('.boton-modificar', tarjetas()[2]);

    escribir('numero', '27');
    (elemento.querySelector('app-formulario-direccion form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    // Sale el PUT a la dirección elegida y el servidor responde con sus datos nuevos
    const peticion = http.expectOne(`${URL_DIRECCIONES}/d3`);
    expect(peticion.request.method).toBe('PUT');
    expect(peticion.request.body.numero).toBe('27');
    peticion.flush({ ...DIRECCIONES[2], numero: '27' });
    fixture.detectChanges();

    expect(elemento.querySelector('app-formulario-direccion')).toBeNull();
    expect(tarjetas()).toHaveLength(3);
    expect(tarjetas()[2].querySelector('.linea-calle')?.textContent?.trim()).toBe('Calle Mayor, 27');
    expect(texto('output.aviso-exito span')).toBe('Dirección «Calle Mayor, 27» modificada correctamente.');
  });

  it('HU-08: después de modificar, "Añadir dirección" vuelve a abrir la ventana vacía', () => {
    responder(DIRECCIONES);
    pulsar('.boton-modificar', tarjetas()[0]);
    pulsar('app-formulario-direccion .secondary-button');

    pulsar('.boton-anadir');
    expect(texto('app-formulario-direccion dialog h2')).toBe('Añadir dirección');
    expect(valorDe('calle')).toBe('');
  });

  it('HU-08 y HU-09: una dirección de un pedido pagado sin finalizar no se puede modificar ni eliminar, y dice por qué', () => {
    // El backend marca la primera: está en un pedido pagado que todavía no ha llegado
    responder([{ ...DIRECCIONES[0], enPedidoSinFinalizar: true }, DIRECCIONES[1]]);
    const [enPedido, libre] = tarjetas();

    const modificar = enPedido.querySelector('.boton-modificar') as HTMLButtonElement;
    const eliminar = enPedido.querySelector('.boton-eliminar') as HTMLButtonElement;
    expect(modificar.disabled).toBe(true);
    expect(eliminar.disabled).toBe(true);
    expect(enPedido.querySelector('.aviso-en-pedido')?.textContent?.replaceAll(/\s+/g, ' ').trim()).toBe(
      'local_shipping Está en un pedido que aún no has recibido: podrás modificarla o eliminarla cuando llegue.',
    );
    // Los lectores de pantalla leen el motivo junto al botón
    expect(modificar.getAttribute('aria-describedby')).toBe('en-pedido-d1');
    expect(elemento.querySelector('#en-pedido-d1')).not.toBeNull();

    // La otra dirección (sin pedido pendiente, o con el pedido ya finalizado) sí se puede modificar y eliminar
    expect((libre.querySelector('.boton-modificar') as HTMLButtonElement).disabled).toBe(false);
    expect((libre.querySelector('.boton-eliminar') as HTMLButtonElement).disabled).toBe(false);
    expect(libre.querySelector('.aviso-en-pedido')).toBeNull();
  });

  // ---- HU-09: eliminar dirección desde "Mis direcciones" ----

  /** Pulsa "Eliminar" en una tarjeta y "Sí, eliminar" en el diálogo de confirmación. */
  function eliminarConfirmando(tarjeta: Element): void {
    pulsar('.boton-eliminar', tarjeta);
    pulsar('app-dialogo-confirmacion .boton-confirmar');
  }

  it('HU-09: "Eliminar" pide confirmación con la dirección elegida, y "Cancelar" no borra nada', () => {
    responder(DIRECCIONES);

    pulsar('.boton-eliminar', tarjetas()[1]);
    expect(texto('app-dialogo-confirmacion dialog h2')).toBe('Eliminar dirección');
    expect(texto('app-dialogo-confirmacion .mensaje')).toBe(
      '¿Seguro que quieres eliminar la dirección «Paseo de la Universidad, 4»? Ya no podrás elegirla en tus pedidos.',
    );
    expect(texto('app-dialogo-confirmacion .boton-confirmar')).toBe('Sí, eliminar');
    // El botón de confirmar va en rojo porque la acción borra datos
    expect(elemento.querySelector('app-dialogo-confirmacion .danger-button')).not.toBeNull();

    pulsar('app-dialogo-confirmacion .secondary-button');
    expect(elemento.querySelector('app-dialogo-confirmacion')).toBeNull();
    expect(tarjetas()).toHaveLength(3);
    // Ninguna petición DELETE (lo comprueba http.verify())
  });

  it('HU-09: al confirmar se borra en el servidor, desaparece de la lista y se confirma en verde', () => {
    responder(DIRECCIONES);

    eliminarConfirmando(tarjetas()[1]);
    const peticion = http.expectOne(`${URL_DIRECCIONES}/d2`);
    expect(peticion.request.method).toBe('DELETE');
    // Mientras espera, el botón del diálogo está desactivado (no se puede pulsar dos veces)
    expect((elemento.querySelector('app-dialogo-confirmacion .boton-confirmar') as HTMLButtonElement).disabled).toBe(
      true,
    );

    peticion.flush(null, { status: 204, statusText: 'No Content' });
    fixture.detectChanges();

    expect(elemento.querySelector('app-dialogo-confirmacion')).toBeNull();
    expect(tarjetas().map((t) => t.querySelector('.linea-calle')?.textContent?.trim())).toEqual([
      'Calle Toledo, 12',
      'Calle Mayor, 25',
    ]);
    expect(texto('.result-count')).toBe('2 direcciones');
    expect(texto('output.aviso-exito span')).toBe(
      'Dirección «Paseo de la Universidad, 4» eliminada correctamente.',
    );
  });

  it('HU-09: si el backend no deja eliminarla (pedido pagado sin finalizar), explica el motivo en rojo y la dirección sigue', () => {
    responder(DIRECCIONES);

    eliminarConfirmando(tarjetas()[0]);
    http.expectOne(`${URL_DIRECCIONES}/d1`).flush(
      {
        estado: 409,
        mensaje:
          'No puedes eliminar esta dirección: la usa un pedido pagado que todavía no ha finalizado. ' +
          'Podrás hacerlo cuando lo recibas.',
      },
      { status: 409, statusText: 'Conflict' },
    );
    fixture.detectChanges();

    expect(elemento.querySelector('app-dialogo-confirmacion')).toBeNull();
    expect(texto('output.aviso-error span')).toBe(
      'No puedes eliminar esta dirección: la usa un pedido pagado que todavía no ha finalizado. ' +
        'Podrás hacerlo cuando lo recibas.',
    );
    expect(tarjetas()).toHaveLength(3);
  });

  it('HU-09: si falla sin explicar el motivo, da un mensaje general', () => {
    responder(DIRECCIONES);

    eliminarConfirmando(tarjetas()[0]);
    http.expectOne(`${URL_DIRECCIONES}/d1`).error(new ProgressEvent('error'));
    fixture.detectChanges();

    expect(texto('output.aviso-error span')).toBe('No se ha podido eliminar la dirección. Inténtalo de nuevo.');
    expect(tarjetas()).toHaveLength(3);
  });

  // ---- HU-05: añadir dirección desde "Mis direcciones" ----

  /** Escribe en un campo del formulario de la ventana como lo haría el cliente. */
  function escribir(campo: string, valor: string): void {
    const control = elemento.querySelector(`app-formulario-direccion [formcontrolname="${campo}"]`) as HTMLInputElement;
    control.value = valor;
    control.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  it('HU-05: "Añadir dirección" abre la ventana con el formulario y "Cancelar" la cierra sin guardar', () => {
    responder(DIRECCIONES);

    pulsar('.boton-anadir');
    expect(texto('app-formulario-direccion dialog h2')).toBe('Añadir dirección');

    pulsar('app-formulario-direccion .secondary-button');
    expect(elemento.querySelector('app-formulario-direccion')).toBeNull();
    expect(tarjetas()).toHaveLength(3);
  });

  it('HU-05: al guardar, la dirección nueva aparece la primera de la lista y se confirma en verde', () => {
    responder(DIRECCIONES);
    pulsar('.boton-anadir');

    // El cliente rellena el formulario (la provincia se elige sola con el código postal)
    escribir('calle', 'Calle Alarcos');
    escribir('numero', '7');
    escribir('codigoPostal', '13004');
    escribir('ciudad', 'Ciudad Real');
    (elemento.querySelector('app-formulario-direccion form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    // Sale el POST y el servidor responde con la dirección guardada
    const peticion = http.expectOne(URL_DIRECCIONES);
    expect(peticion.request.method).toBe('POST');
    peticion.flush({
      id: 'd4',
      calle: 'Calle Alarcos',
      numero: '7',
      pisoPuerta: null,
      codigoPostal: '13004',
      ciudad: 'Ciudad Real',
      provincia: 'Ciudad Real',
    });
    fixture.detectChanges();

    expect(elemento.querySelector('app-formulario-direccion')).toBeNull();
    expect(tarjetas()[0].querySelector('.linea-calle')?.textContent?.trim()).toBe('Calle Alarcos, 7');
    expect(texto('.result-count')).toBe('4 direcciones');
    expect(texto('output.aviso-exito span')).toBe('Dirección «Calle Alarcos, 7» guardada correctamente.');
  });

  it('si el cliente no tiene direcciones lo explica y le indica cómo añadir la primera', () => {
    responder([]);

    expect(elemento.querySelector('.lista-direcciones')).toBeNull();
    expect(elemento.querySelector('.result-count')).toBeNull();
    expect(texto('#titulo-vacio')).toBe('Todavía no tienes direcciones guardadas');
    expect(elemento.querySelector('.boton-anadir')).not.toBeNull();
  });

  it('si el servidor falla lo avisa y permite reintentar', () => {
    responderError(500);

    expect(texto('.aviso-error')).toBe('No se han podido cargar tus direcciones. Inténtalo de nuevo.');

    pulsar('.boton-reintentar');
    responder(DIRECCIONES);
    expect(elemento.querySelector('.aviso-error')).toBeNull();
    expect(tarjetas()).toHaveLength(3);
  });

  it('si no hay conexión con el servidor lo dice', () => {
    // Sin conexión, Angular entrega un error de red con status 0
    http.expectOne(URL_DIRECCIONES).error(new ProgressEvent('error'));
    fixture.detectChanges();
    expect(texto('.aviso-error')).toBe('No se ha podido conectar con el servidor. Inténtalo de nuevo más tarde.');
  });

  it('a quien no es cliente le explica que no tiene permiso y no ofrece reintentar', () => {
    responderError(403);

    expect(texto('.aviso-error')).toBe('Solo los clientes pueden guardar direcciones de envío.');
    expect(elemento.querySelector('.boton-reintentar')).toBeNull();
  });
});
