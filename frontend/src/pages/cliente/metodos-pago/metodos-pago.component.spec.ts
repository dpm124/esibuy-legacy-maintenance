/*
 * HU-10 Consultar métodos de pago — pruebas de la página "Mis métodos de pago".
 *
 * Condiciones de satisfacción y pruebas que las comprueban:
 *  1. "El cliente puede consultar los métodos de pago guardados en su cuenta"
 *       → 'muestra todos los métodos guardados…'
 *  2. "El sistema muestra el tipo y una descripción de cada método, sin exponer datos sensibles"
 *       → 'cada tarjeta muestra el tipo, su logo, el dato oculto…' (lo que llega ya viene oculto del backend)
 *  3. "Si el cliente no tiene métodos de pago guardados, el sistema muestra un mensaje informativo"
 *       → 'sin métodos de pago muestra un mensaje…'
 *  4. "El cliente puede seleccionar un método para añadir, modificarlo o eliminarlo"
 *       → 'HU-11: "Añadir método de pago" abre la ventana…' y 'cada método da acceso a modificar y eliminar…'
 * Además, los logos que no cargan, y los estados de carga y de error.
 *
 * HU-11 Añadir método de pago (desde esta página):
 *  - "El sistema confirma que el método de pago se ha añadido correctamente" y "el nuevo método de pago aparece en
 *    la lista de métodos guardados" → 'HU-11: al guardar, el método nuevo aparece el primero de la lista…'
 * Las reglas del formulario se prueban en pages/formulario-metodo-pago/formulario-metodo-pago.component.spec.ts.
 *
 * HU-13 Modificar método de pago (desde esta página):
 *  - "El cliente puede seleccionar un método de pago guardado y modificar sus datos"
 *       → 'HU-13: "Modificar" abre la ventana "Modificar método de pago"…'
 *  - "El sistema guarda los cambios y confirma la actualización" → 'HU-13: al guardar los cambios…'
 * HU-14 Eliminar método de pago (desde esta página):
 *  - "El sistema solicita confirmación antes de eliminar el método de pago" → 'HU-14: "Eliminar" pide confirmación…'
 *  - "Si el cliente confirma, el sistema elimina el método de pago y muestra un mensaje de confirmación" y
 *    "el método eliminado deja de aparecer en la lista" → 'HU-14: al confirmar…'
 *  - "… y en el proceso de compra": la compra elige entre los métodos guardados, que ya no lo tienen (backend).
 *
 * Cómo funcionan: no hay backend. HttpTestingController intercepta GET /api/metodos-pago y cada prueba
 * decide qué "responde el servidor". Después se mira el HTML que ha pintado la página.
 */
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { URL_METODOS_PAGO, URL_TIPOS_METODO_PAGO } from '../../../services/identidad/metodo-pago.service';
import { MetodoPago, TipoMetodoPago } from '../../../types/metodo-pago';
import { MetodosPagoComponent } from './metodos-pago.component';

// Datos de ejemplo tal y como los envía el backend: con los datos sensibles ya ocultos
const METODOS: MetodoPago[] = [
  {
    id: 'm1',
    codigoTipo: 'VISA',
    tipo: 'Visa',
    categoria: 'TARJETA',
    logo: '/imagenes/metodos-pago/visa.svg',
    titular: 'Laura García López',
    detalle: '•••• 4242',
    caducidad: '12/28',
  },
  {
    id: 'm2',
    codigoTipo: 'BIZUM',
    tipo: 'Bizum',
    categoria: 'BIZUM',
    logo: '/imagenes/metodos-pago/bizum.svg',
    titular: null,
    detalle: '••• ••• 678',
    caducidad: null,
  },
  {
    id: 'm3',
    codigoTipo: 'GOOGLE_PAY',
    tipo: 'Google Pay',
    categoria: 'CARTERA_DIGITAL',
    logo: '/imagenes/metodos-pago/google-pay.svg',
    titular: null,
    detalle: 'l•••@example.org',
    caducidad: null,
  },
];

// HU-11: métodos que ofrece la plataforma (lo que pide la ventana "Añadir método de pago" al abrirse)
const TIPOS: TipoMetodoPago[] = [
  { codigo: 'VISA', nombre: 'Visa', categoria: 'TARJETA', logo: '/imagenes/metodos-pago/visa.svg' },
  { codigo: 'BIZUM', nombre: 'Bizum', categoria: 'BIZUM', logo: '/imagenes/metodos-pago/bizum.png' },
];

describe('MetodosPagoComponent (HU-10)', () => {
  let fixture: ComponentFixture<MetodosPagoComponent>;
  let http: HttpTestingController;
  let elemento: HTMLElement;

  // Antes de cada prueba se crea la página; al pintarse, la petición GET queda pendiente de respuesta
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [MetodosPagoComponent],
      // provideRouter: la página lleva el enlace "Volver a mi perfil" (routerLink)
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(MetodosPagoComponent);
    http = TestBed.inject(HttpTestingController);
    elemento = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  // Comprueba que no queda ninguna petición sin responder ni ninguna de más
  afterEach(() => http.verify());

  /** Responde a la petición pendiente de GET /api/metodos-pago con esos métodos. */
  function responder(metodos: MetodoPago[]): void {
    const peticion = http.expectOne(URL_METODOS_PAGO);
    expect(peticion.request.method).toBe('GET');
    peticion.flush(metodos);
    fixture.detectChanges();
  }

  /** Responde a la petición pendiente con un error HTTP. */
  function responderError(status: number): void {
    http.expectOne(URL_METODOS_PAGO).flush(null, { status, statusText: 'Error' });
    fixture.detectChanges();
  }

  const tarjetas = () => Array.from(elemento.querySelectorAll('.lista-metodos .tarjeta-metodo'));
  const texto = (selector: string, dentroDe: ParentNode = elemento) =>
    dentroDe.querySelector(selector)?.textContent?.replaceAll(/\s+/g, ' ').trim();

  /** Pulsa un botón (de la página o de una tarjeta) y vuelve a pintar. */
  function pulsar(selector: string, dentroDe: ParentNode = elemento): void {
    (dentroDe.querySelector(selector) as HTMLElement).click();
    fixture.detectChanges();
  }

  it('tiene el enlace "Volver a mi perfil", encima del título', () => {
    responder([]);

    expect(elemento.querySelector('.enlace-volver')?.getAttribute('href')).toBe('/perfil');
    expect(texto('.enlace-volver')).toBe('arrow_back Volver a mi perfil');
  });

  it('mientras llegan los métodos indica que se están cargando', () => {
    expect(texto('output.visually-hidden')).toBe('Cargando tus métodos de pago…');
    expect(elemento.querySelectorAll('.tarjeta-cargando')).toHaveLength(3);
    responder([]);
    expect(elemento.querySelector('.tarjeta-cargando')).toBeNull();
  });

  it('muestra todos los métodos guardados, en el orden que envía el servidor, con su contador', () => {
    responder(METODOS);

    expect(tarjetas().map((t) => texto('.nombre-metodo', t))).toEqual(['Visa', 'Bizum', 'Google Pay']);
    expect(texto('.result-count')).toBe('3 métodos de pago');
  });

  it('con un solo método el contador va en singular', () => {
    responder([METODOS[0]]);
    expect(texto('.result-count')).toBe('1 método de pago');
  });

  it('cada tarjeta muestra el tipo, su logo, el dato oculto y, si los tiene, el titular y la caducidad', () => {
    responder(METODOS);
    const [visa, bizum] = tarjetas();

    expect(visa.querySelector('.logo-metodo img')?.getAttribute('src')).toBe(
      'https://localhost:8081/imagenes/metodos-pago/visa.svg',
    );
    expect(texto('.detalle-metodo', visa)).toBe('•••• 4242');
    expect(texto('.titular-metodo', visa)).toBe('Laura García López');
    expect(texto('.caducidad-metodo', visa)).toBe('12/28');
    // Bizum no tiene titular ni caducidad: esas líneas no aparecen
    expect(texto('.detalle-metodo', bizum)).toBe('••• ••• 678');
    expect(bizum.querySelector('.datos-metodo')).toBeNull();
  });

  it('si el logo de un tipo no carga, se ve el icono de su familia en todos los métodos de ese tipo', () => {
    const otraVisa: MetodoPago = { ...METODOS[0], id: 'm4', detalle: '•••• 1881' };
    responder([METODOS[0], otraVisa, METODOS[1]]);

    // El navegador avisa de que la imagen de la primera Visa no existe (evento "error" de la etiqueta img)
    tarjetas()[0].querySelector('.logo-metodo img')?.dispatchEvent(new Event('error'));
    fixture.detectChanges();

    const [visa, segundaVisa, bizum] = tarjetas();
    expect(visa.querySelector('.logo-metodo img')).toBeNull();
    expect(texto('.icono-metodo', visa)).toBe('credit_card');
    expect(texto('.icono-metodo', segundaVisa)).toBe('credit_card');
    // El logo de Bizum es otra imagen: se sigue intentando enseñar
    expect(bizum.querySelector('.logo-metodo img')).not.toBeNull();
  });

  it('un método cuyo tipo ya no existe se muestra con un icono genérico', () => {
    responder([{ ...METODOS[0], categoria: null, logo: null }]);

    expect(tarjetas()[0].querySelector('.logo-metodo img')).toBeNull();
    expect(texto('.icono-metodo')).toBe('payments');
  });

  it('sin métodos de pago muestra un mensaje informativo y no muestra contador', () => {
    responder([]);

    expect(texto('#titulo-vacio')).toBe('Todavía no tienes métodos de pago guardados');
    expect(elemento.querySelector('.result-count')).toBeNull();
  });

  it('HU-11: "Añadir método de pago" abre la ventana con el formulario y "Cancelar" la cierra sin guardar', () => {
    responder(METODOS);

    pulsar('.boton-anadir');
    expect(texto('app-formulario-metodo-pago dialog h2')).toBe('Añadir método de pago');
    // Al abrirse, la ventana pide los métodos que ofrece la plataforma
    http.expectOne(URL_TIPOS_METODO_PAGO).flush(TIPOS);
    fixture.detectChanges();

    pulsar('app-formulario-metodo-pago .boton-cancelar');
    expect(elemento.querySelector('app-formulario-metodo-pago')).toBeNull();
    expect(tarjetas()).toHaveLength(3);
  });

  it('HU-11: al guardar, el método nuevo aparece el primero de la lista y se confirma en verde', () => {
    responder(METODOS);
    pulsar('.boton-anadir');
    http.expectOne(URL_TIPOS_METODO_PAGO).flush(TIPOS);
    fixture.detectChanges();

    // El cliente elige Bizum, escribe su teléfono y guarda
    const desplegable = elemento.querySelector('app-formulario-metodo-pago select') as HTMLSelectElement;
    desplegable.value = 'BIZUM';
    desplegable.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    const telefono = elemento.querySelector('app-formulario-metodo-pago input[name="telefono"]') as HTMLInputElement;
    telefono.value = '699 111 222';
    telefono.dispatchEvent(new Event('input'));
    (elemento.querySelector('app-formulario-metodo-pago form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    // Sale el POST y el servidor responde con el método guardado, ya oculto
    const peticion = http.expectOne(URL_METODOS_PAGO);
    expect(peticion.request.method).toBe('POST');
    expect(peticion.request.body).toEqual({ codigoTipo: 'BIZUM', telefono: '699 111 222' });
    peticion.flush({ ...METODOS[1], id: 'm9', detalle: '••• ••• 222' });
    fixture.detectChanges();

    expect(elemento.querySelector('app-formulario-metodo-pago')).toBeNull();
    expect(texto('.detalle-metodo', tarjetas()[0])).toBe('••• ••• 222');
    expect(texto('.result-count')).toBe('4 métodos de pago');
    expect(texto('output.aviso-exito span')).toBe('Método de pago «Bizum ••• ••• 222» guardado correctamente.');
  });

  it('cada método da acceso a modificar y eliminar, con un nombre accesible que dice cuál es', () => {
    responder(METODOS);
    const bizum = tarjetas()[1];

    expect(bizum.querySelector('.boton-modificar')?.getAttribute('aria-label')).toBe('Modificar Bizum ••• ••• 678');
    expect(bizum.querySelector('.boton-eliminar')?.getAttribute('aria-label')).toBe('Eliminar Bizum ••• ••• 678');
    // Ya no queda ningún aviso de "Muy pronto…"
    pulsar('.boton-eliminar', bizum);
    expect(elemento.querySelector('.aviso-info')).toBeNull();
    pulsar('app-dialogo-confirmacion .secondary-button');
  });

  // ---- HU-13: modificar un método de pago desde "Mis métodos de pago" ----

  it('HU-13: "Modificar" abre la ventana "Modificar método de pago" con ese método y su tipo bloqueado', () => {
    responder(METODOS);

    pulsar('.boton-modificar', tarjetas()[0]);
    expect(texto('app-formulario-metodo-pago dialog h2')).toBe('Modificar método de pago');
    http.expectOne(URL_TIPOS_METODO_PAGO).flush(TIPOS);
    fixture.detectChanges();

    const desplegable = elemento.querySelector('app-formulario-metodo-pago select') as HTMLSelectElement;
    expect(desplegable.value).toBe('VISA');
    expect(desplegable.disabled).toBe(true);
    const titular = elemento.querySelector('app-formulario-metodo-pago input[name="titular"]') as HTMLInputElement;
    expect(titular.value).toBe('Laura García López');

    // "Cancelar" la cierra sin cambiar nada; después "Añadir" vuelve a abrir la ventana de añadir
    pulsar('app-formulario-metodo-pago .boton-cancelar');
    expect(elemento.querySelector('app-formulario-metodo-pago')).toBeNull();
    pulsar('.boton-anadir');
    expect(texto('app-formulario-metodo-pago dialog h2')).toBe('Añadir método de pago');
    http.expectOne(URL_TIPOS_METODO_PAGO).flush(TIPOS);
  });

  it('HU-13: al guardar los cambios, la tarjeta se actualiza en su sitio y se confirma en verde', () => {
    responder(METODOS);
    pulsar('.boton-modificar', tarjetas()[1]);
    http.expectOne(URL_TIPOS_METODO_PAGO).flush(TIPOS);
    fixture.detectChanges();

    // El cliente cambia el teléfono de su Bizum y guarda
    const telefono = elemento.querySelector('app-formulario-metodo-pago input[name="telefono"]') as HTMLInputElement;
    telefono.value = '699 111 222';
    telefono.dispatchEvent(new Event('input'));
    (elemento.querySelector('app-formulario-metodo-pago form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();

    // Sale el PUT a ese método y el servidor responde con sus datos nuevos, ya ocultos
    const peticion = http.expectOne(`${URL_METODOS_PAGO}/m2`);
    expect(peticion.request.method).toBe('PUT');
    expect(peticion.request.body).toEqual({ codigoTipo: 'BIZUM', telefono: '699 111 222' });
    peticion.flush({ ...METODOS[1], detalle: '••• ••• 222' });
    fixture.detectChanges();

    expect(elemento.querySelector('app-formulario-metodo-pago')).toBeNull();
    expect(tarjetas().map((t) => texto('.detalle-metodo', t))).toEqual([
      '•••• 4242',
      '••• ••• 222',
      'l•••@example.org',
    ]);
    expect(texto('output.aviso-exito span')).toBe('Método de pago «Bizum ••• ••• 222» modificado correctamente.');
  });

  // ---- HU-14: eliminar un método de pago desde "Mis métodos de pago" ----

  /** Pulsa "Eliminar" en una tarjeta y "Sí, eliminar" en el diálogo de confirmación. */
  function eliminarConfirmando(tarjeta: Element): void {
    pulsar('.boton-eliminar', tarjeta);
    pulsar('app-dialogo-confirmacion .boton-confirmar');
  }

  it('HU-14: "Eliminar" pide confirmación con el método elegido, y "Cancelar" no borra nada', () => {
    responder(METODOS);

    pulsar('.boton-eliminar', tarjetas()[0]);
    expect(texto('app-dialogo-confirmacion dialog h2')).toBe('Eliminar método de pago');
    expect(texto('app-dialogo-confirmacion .mensaje')).toBe(
      '¿Seguro que quieres eliminar el método de pago «Visa •••• 4242»? Ya no podrás elegirlo al pagar tus pedidos.',
    );
    expect(texto('app-dialogo-confirmacion .boton-confirmar')).toBe('Sí, eliminar');
    expect(elemento.querySelector('app-dialogo-confirmacion .danger-button')).not.toBeNull();

    pulsar('app-dialogo-confirmacion .secondary-button');
    expect(elemento.querySelector('app-dialogo-confirmacion')).toBeNull();
    expect(tarjetas()).toHaveLength(3);
    // Ninguna petición DELETE (lo comprueba http.verify())
  });

  it('HU-14: al confirmar se borra, desaparece de la lista y se confirma en verde (el aviso se puede ocultar)', () => {
    responder(METODOS);

    eliminarConfirmando(tarjetas()[0]);
    const peticion = http.expectOne(`${URL_METODOS_PAGO}/m1`);
    expect(peticion.request.method).toBe('DELETE');
    // Mientras espera, el botón del diálogo está desactivado (no se puede pulsar dos veces)
    expect((elemento.querySelector('app-dialogo-confirmacion .boton-confirmar') as HTMLButtonElement).disabled).toBe(
      true,
    );

    peticion.flush(null, { status: 204, statusText: 'No Content' });
    fixture.detectChanges();

    expect(elemento.querySelector('app-dialogo-confirmacion')).toBeNull();
    expect(tarjetas().map((t) => texto('.nombre-metodo', t))).toEqual(['Bizum', 'Google Pay']);
    expect(texto('.result-count')).toBe('2 métodos de pago');
    expect(texto('output.aviso-exito span')).toBe('Método de pago «Visa •••• 4242» eliminado correctamente.');

    pulsar('.cerrar-aviso');
    expect(elemento.querySelector('output.aviso')).toBeNull();
  });

  it('HU-14: al eliminar el último, se ve el mensaje de que no tiene métodos guardados', () => {
    responder([METODOS[2]]);

    eliminarConfirmando(tarjetas()[0]);
    http.expectOne(`${URL_METODOS_PAGO}/m3`).flush(null, { status: 204, statusText: 'No Content' });
    fixture.detectChanges();

    expect(texto('#titulo-vacio')).toBe('Todavía no tienes métodos de pago guardados');
  });

  it('HU-14: si el backend no lo puede eliminar, explica el motivo en rojo y el método sigue en la lista', () => {
    responder(METODOS);

    eliminarConfirmando(tarjetas()[1]);
    http
      .expectOne(`${URL_METODOS_PAGO}/m2`)
      .flush({ estado: 404, mensaje: 'El método de pago no existe' }, { status: 404, statusText: 'Not Found' });
    fixture.detectChanges();

    expect(texto('output.aviso-error span')).toBe('El método de pago no existe');
    expect(tarjetas()).toHaveLength(3);
  });

  it('HU-14: si falla sin explicar el motivo, da un mensaje general', () => {
    responder(METODOS);

    eliminarConfirmando(tarjetas()[1]);
    http.expectOne(`${URL_METODOS_PAGO}/m2`).error(new ProgressEvent('error'));
    fixture.detectChanges();

    expect(texto('output.aviso-error span')).toBe('No se ha podido eliminar el método de pago. Inténtalo de nuevo.');
  });

  it('si el servidor falla, lo explica y deja reintentar', () => {
    responderError(500);
    expect(texto('[role="alert"]')).toBe('No se han podido cargar tus métodos de pago. Inténtalo de nuevo.');

    pulsar('.boton-reintentar');
    responder(METODOS);
    expect(tarjetas()).toHaveLength(3);
  });

  it('sin conexión con el servidor lo dice claramente', () => {
    // status 0: el navegador no ha llegado a hablar con el servidor
    http.expectOne(URL_METODOS_PAGO).error(new ProgressEvent('error'));
    fixture.detectChanges();

    expect(texto('[role="alert"]')).toBe('No se ha podido conectar con el servidor. Inténtalo de nuevo más tarde.');
  });

  it('un usuario sin rol de cliente (403) recibe el motivo y no se le ofrece reintentar', () => {
    responderError(403);

    expect(texto('[role="alert"]')).toBe('Solo los clientes pueden guardar métodos de pago.');
    expect(elemento.querySelector('.boton-reintentar')).toBeNull();
  });
});
