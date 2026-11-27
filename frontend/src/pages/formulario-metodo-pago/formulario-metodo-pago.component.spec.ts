/*
 * HU-11 Añadir método de pago — pruebas del formulario (ventana "Añadir método de pago").
 *
 * Condiciones de satisfacción y pruebas que las comprueban:
 *  1. "El cliente puede elegir un tipo de método de pago entre los disponibles en la plataforma"
 *       → 'ofrece en el desplegable los métodos de la plataforma…' y 'al elegir un método salen los campos…'
 *  2. "El sistema permite introducir y guardar los datos del método de pago". Tras la revisión del equipo,
 *     con su formato comprobado (ya no es texto libre: hay que actualizar la condición en Azure)
 *       → 'las cajas solo dejan escribir lo que vale…', 'avisa si un dato no tiene su formato…' y
 *         'envía solo los datos de la familia elegida…'
 *  3. "El cliente puede guardar varios métodos de pago, incluso varios del mismo tipo"
 *       → nada lo impide en el formulario; el backend lo prueba en MetodoPagoServiceTest
 *  4. "El sistema confirma que el método de pago se ha añadido correctamente"
 *       → este formulario avisa a la página (metodoPagoCreado) y la página enseña el aviso verde
 *         (metodos-pago.component.spec.ts)
 *
 * HU-13 Modificar método de pago (al final del archivo): el mismo formulario, abierto con un método guardado.
 *  1. "El cliente puede seleccionar un método de pago guardado y modificar sus datos"
 *       → 'se abre como "Modificar método de pago"…' (la página lo abre desde el botón "Modificar" de cada método)
 *     La condición dice "sin que el sistema los valide", pero el equipo decidió comprobar el formato igual que en la
 *     HU-11 (hay que actualizar la condición en Azure) → 'si se escribe un número nuevo…', 'la caducidad y el
 *     titular siguen siendo obligatorios…', 'Bizum: el teléfono es opcional…'
 *  2. "El sistema guarda los cambios y confirma la actualización"
 *       → 'si no se cambian los datos ocultos…' (PUT y aviso metodoPagoModificado; el aviso verde lo enseña la página)
 *  3. "Los datos actualizados están disponibles al realizar una compra"
 *       → el PUT cambia el método guardado y la compra elige entre los métodos guardados (lo prueba el backend)
 *
 * Cómo funcionan: HttpTestingController intercepta las peticiones (GET de los tipos y POST o PUT del método)
 * y cada prueba decide qué responde el servidor.
 */
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { URL_METODOS_PAGO, URL_TIPOS_METODO_PAGO } from '../../services/identidad/metodo-pago.service';
import { MetodoPago, TipoMetodoPago } from '../../types/metodo-pago';
import { FormularioMetodoPagoComponent } from './formulario-metodo-pago.component';

// Los métodos que ofrece la plataforma, tal y como los envía el backend (script 008)
const TIPOS: TipoMetodoPago[] = [
  { codigo: 'VISA', nombre: 'Visa', categoria: 'TARJETA', logo: '/imagenes/metodos-pago/visa.svg' },
  { codigo: 'MASTERCARD', nombre: 'Mastercard', categoria: 'TARJETA', logo: '/imagenes/metodos-pago/mastercard.svg' },
  { codigo: 'BIZUM', nombre: 'Bizum', categoria: 'BIZUM', logo: '/imagenes/metodos-pago/bizum.png' },
  { codigo: 'PAYPAL', nombre: 'PayPal', categoria: 'CARTERA_DIGITAL', logo: '/imagenes/metodos-pago/paypal.png' },
  { codigo: 'GOOGLE_PAY', nombre: 'Google Pay', categoria: 'CARTERA_DIGITAL', logo: '/imagenes/metodos-pago/google-pay.png' },
  {
    codigo: 'CUENTA_BANCARIA',
    nombre: 'Cuenta bancaria',
    categoria: 'CUENTA_BANCARIA',
    logo: '/imagenes/metodos-pago/cuenta-bancaria.svg',
  },
];

// Respuesta del servidor cuando el método se guarda bien (ya oculto)
const GUARDADO: MetodoPago = {
  id: 'm9',
  codigoTipo: 'VISA',
  tipo: 'Visa',
  categoria: 'TARJETA',
  logo: '/imagenes/metodos-pago/visa.svg',
  titular: 'Laura García',
  detalle: '•••• 4242',
  caducidad: '12/39',
};

/** Escribe en un campo como lo haría el cliente (dispara el evento input). Lo usan los dos bloques de pruebas. */
function escribirEnCampo(fixture: ComponentFixture<FormularioMetodoPagoComponent>, campo: string, valor: string): void {
  const caja = (fixture.nativeElement as HTMLElement).querySelector(`input[name="${campo}"]`) as HTMLInputElement;
  caja.value = valor;
  caja.dispatchEvent(new Event('input'));
  fixture.detectChanges();
}

describe('FormularioMetodoPagoComponent (HU-11)', () => {
  let fixture: ComponentFixture<FormularioMetodoPagoComponent>;
  let http: HttpTestingController;
  let elemento: HTMLElement;

  // Al pintarse por primera vez, el formulario pide los métodos disponibles (queda pendiente de respuesta)
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [FormularioMetodoPagoComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(FormularioMetodoPagoComponent);
    http = TestBed.inject(HttpTestingController);
    elemento = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  // Ninguna petición sin responder ni de más
  afterEach(() => http.verify());

  /** Responde a la petición de los métodos disponibles. */
  function responderTipos(tipos: TipoMetodoPago[] = TIPOS): void {
    const peticion = http.expectOne(URL_TIPOS_METODO_PAGO);
    expect(peticion.request.method).toBe('GET');
    peticion.flush(tipos);
    fixture.detectChanges();
  }

  const desplegable = () => elemento.querySelector('[formcontrolname="codigoTipo"]') as HTMLSelectElement;
  const opciones = () => Array.from(desplegable().options).map((opcion) => opcion.textContent?.trim());
  const etiquetas = () =>
    Array.from(elemento.querySelectorAll('.campo-dinamico > span:first-child')).map((e) =>
      e.textContent?.replace('*', '').trim(),
    );
  const errores = () => Array.from(elemento.querySelectorAll('.error-campo')).map((e) => e.textContent?.trim());
  const texto = (selector: string) => elemento.querySelector(selector)?.textContent?.replaceAll(/\s+/g, ' ').trim();

  /** Elige un método en el desplegable como lo haría el cliente. */
  function elegir(codigo: string): void {
    desplegable().value = codigo;
    desplegable().dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  /** Caja de texto de un campo (cada caja lleva el nombre de su campo en el atributo name). */
  const caja = (campo: string) => elemento.querySelector(`input[name="${campo}"]`) as HTMLInputElement;

  /** Escribe en un campo como lo haría el cliente (dispara el evento input). */
  const escribir = (campo: string, valor: string): void => escribirEnCampo(fixture, campo, valor);

  /** Pulsa "Guardar método de pago" (envía el formulario). */
  function guardar(): void {
    (elemento.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  it('mientras llegan los métodos disponibles, el desplegable está desactivado y lo indica', () => {
    expect(texto('dialog h2')).toBe('Añadir método de pago');
    expect(desplegable().disabled).toBe(true);
    expect(opciones()).toEqual(['Cargando métodos de pago…']);
    responderTipos();
    expect(desplegable().disabled).toBe(false);
  });

  it('ofrece en el desplegable los métodos de la plataforma, en su orden, y enseña sus logos antes de elegir', () => {
    responderTipos();

    expect(opciones()).toEqual([
      'Elige un método de pago',
      'Visa',
      'Mastercard',
      'Bizum',
      'PayPal',
      'Google Pay',
      'Cuenta bancaria',
    ]);
    // Todavía no hay campos de datos: dependen del método que se elija
    expect(elemento.querySelectorAll('.campo-dinamico')).toHaveLength(0);
    const logos = Array.from(elemento.querySelectorAll('.logos-disponibles img'));
    expect(logos.map((logo) => logo.getAttribute('alt'))).toEqual(TIPOS.map((tipo) => tipo.nombre));
  });

  it('al elegir una tarjeta salen titular, número, caducidad y CVC, y su logo aparece en el desplegable', () => {
    responderTipos();
    elegir('VISA');

    expect(etiquetas()).toEqual(['Titular de la tarjeta', 'Número de la tarjeta', 'Caducidad', 'CVC']);
    expect(elemento.querySelector('.logo-elegido img')?.getAttribute('src')).toBe(
      'https://localhost:8081/imagenes/metodos-pago/visa.svg',
    );
    // No se da ninguna pista de qué se guarda de la tarjeta: solo la ayuda del CVC y una nota general
    const ayudas = Array.from(elemento.querySelectorAll('.ayuda-campo')).map((e) => e.textContent?.trim());
    expect(ayudas).toEqual(['Las 3 cifras del dorso de la tarjeta.']);
    expect(texto('.nota-seguridad')).toContain('Tus datos se guardan de forma segura.');
    expect(elemento.querySelector('.logos-disponibles')).toBeNull();
  });

  it('cada familia enseña solo sus propios campos', () => {
    responderTipos();

    elegir('BIZUM');
    expect(etiquetas()).toEqual(['Teléfono de Bizum']);

    elegir('PAYPAL');
    expect(etiquetas()).toEqual(['Correo de tu cuenta de PayPal']);

    elegir('GOOGLE_PAY');
    expect(etiquetas()).toEqual(['Correo de tu cuenta de Google Pay']);
    expect(texto('.ayuda-campo')).toBe('El correo con el que entras en Google Pay.');

    elegir('CUENTA_BANCARIA');
    expect(etiquetas()).toEqual(['Titular de la cuenta', 'IBAN']);
  });

  it('sin elegir método no se envía y lo explica', () => {
    responderTipos();
    guardar();

    expect(errores()).toEqual(['Elige un método de pago.']);
    // Ninguna petición al backend (lo comprueba http.verify())
  });

  it('sin rellenar los datos del método elegido no se envía y explica qué falta', () => {
    responderTipos();
    elegir('VISA');
    // Al elegir todavía no se ve ningún error en rojo
    expect(errores()).toEqual([]);

    guardar();
    expect(errores()).toEqual([
      'Escribe el titular.',
      'Escribe el número de la tarjeta.',
      'Escribe la caducidad.',
      'Escribe el CVC.',
    ]);

    // Un campo con solo espacios cuenta como vacío
    elegir('CUENTA_BANCARIA');
    escribir('titular', '   ');
    guardar();
    expect(errores()).toEqual(['Escribe el titular.', 'Escribe el IBAN.']);
  });

  it('las cajas solo dejan escribir lo que vale y ponen solas los espacios y la barra', () => {
    responderTipos();
    elegir('VISA');

    escribir('titular', 'Laura2 García!');
    escribir('numeroTarjeta', '4242-4242 abc 42424242424299');
    escribir('caducidad', '0830');
    escribir('cvc', '12a3');
    expect(caja('titular').value).toBe('Laura García');
    // Solo cifras, como mucho 16, de 4 en 4
    expect(caja('numeroTarjeta').value).toBe('4242 4242 4242 4242');
    expect(caja('caducidad').value).toBe('08/30');
    expect(caja('cvc').value).toBe('123');

    elegir('BIZUM');
    escribir('telefono', '612-345-678');
    expect(caja('telefono').value).toBe('612 345 678');

    elegir('CUENTA_BANCARIA');
    escribir('iban', 'es91 2100 0418 4502 0005 1332');
    expect(caja('iban').value).toBe('ES91 2100 0418 4502 0005 1332');
  });

  it('avisa si un dato no tiene su formato, si la tarjeta es de otra marca o si está caducada', () => {
    responderTipos();
    elegir('VISA');

    // Mientras se escribe no se avisa (el número está a medio escribir); al salir de la caja, sí
    escribir('numeroTarjeta', '4242 4242');
    expect(errores()).toEqual([]);
    caja('numeroTarjeta').dispatchEvent(new Event('blur'));
    fixture.detectChanges();
    expect(errores()).toEqual(['Número de tarjeta no válido: 16 cifras']);

    escribir('titular', 'Laura García');
    escribir('numeroTarjeta', '5555 5555 5555 4444');
    escribir('caducidad', '01/20');
    escribir('cvc', '12');
    guardar();
    expect(errores()).toEqual(['Una tarjeta Visa empieza por 4', 'La tarjeta está caducada', 'CVC no válido: 3 cifras']);

    // La misma tarjeta sí vale como Mastercard (empieza por 5)
    elegir('MASTERCARD');
    escribir('caducidad', '12/39');
    escribir('cvc', '123');
    guardar();
    expect(errores()).toEqual([]);
    http.expectOne(URL_METODOS_PAGO).flush(GUARDADO);
  });

  it('envía solo los datos de la familia elegida, ya con su forma, y avisa a la página', () => {
    responderTipos();
    let creado: MetodoPago | undefined;
    fixture.componentInstance.metodoPagoCreado.subscribe((metodo) => (creado = metodo));

    // El cliente empieza con Bizum, escribe un teléfono y luego cambia de idea y elige Visa
    elegir('BIZUM');
    escribir('telefono', '612 345 678');
    elegir('VISA');
    escribir('titular', '  Laura   García ');
    escribir('numeroTarjeta', '4242424242424242');
    escribir('caducidad', '1239');
    escribir('cvc', '123');
    guardar();

    const peticion = http.expectOne(URL_METODOS_PAGO);
    expect(peticion.request.method).toBe('POST');
    // Sin espacios sobrantes en el titular, el número de 4 en 4 y sin el teléfono de Bizum
    expect(peticion.request.body).toEqual({
      codigoTipo: 'VISA',
      titular: 'Laura García',
      numeroTarjeta: '4242 4242 4242 4242',
      caducidad: '12/39',
      cvc: '123',
    });
    expect(texto('.boton-guardar')).toBe('Guardando…');

    peticion.flush(GUARDADO);
    fixture.detectChanges();
    expect(creado).toEqual(GUARDADO);
  });

  it('si el servidor rechaza el método, lo explica dentro de la ventana y no borra lo escrito', () => {
    responderTipos();
    elegir('BIZUM');
    escribir('telefono', '612 345 678');
    guardar();

    http
      .expectOne(URL_METODOS_PAGO)
      .flush({ estado: 400, mensaje: 'Elige un método de pago de la lista' }, { status: 400, statusText: 'Bad Request' });
    fixture.detectChanges();

    expect(texto('form [role="alert"]')).toBe('Elige un método de pago de la lista');
    expect(caja('telefono').value).toBe('612 345 678');
    expect(texto('.boton-guardar')).toBe('Guardar método de pago');
  });

  it('si no se pueden cargar los métodos disponibles, lo explica y deja reintentar', () => {
    http.expectOne(URL_TIPOS_METODO_PAGO).flush(null, { status: 500, statusText: 'Error' });
    fixture.detectChanges();

    expect(texto('.aviso-reintentar span')).toBe('No se han podido cargar los métodos de pago disponibles.');
    expect((elemento.querySelector('.boton-guardar') as HTMLButtonElement).disabled).toBe(true);

    (elemento.querySelector('.boton-reintentar') as HTMLButtonElement).click();
    fixture.detectChanges();
    responderTipos();
    expect(opciones()).toHaveLength(TIPOS.length + 1);
    expect(elemento.querySelector('.aviso-reintentar')).toBeNull();
  });

  it('si el logo del método elegido no carga, se ve el icono de su familia y nunca una imagen rota', () => {
    responderTipos();
    elegir('BIZUM');

    elemento.querySelector('.logo-elegido img')?.dispatchEvent(new Event('error'));
    fixture.detectChanges();

    expect(elemento.querySelector('.logo-elegido img')).toBeNull();
    expect(texto('.logo-elegido')).toBe('smartphone');
  });

  it('"Cancelar" avisa a la página de que hay que cerrar la ventana sin guardar; pulsar fuera no la cierra', () => {
    responderTipos();
    let cerrada = false;
    fixture.componentInstance.cerrar.subscribe(() => (cerrada = true));

    // Un clic en el fondo oscuro no hace nada: así no se pierde lo escrito por un clic sin querer
    (elemento.querySelector('.fondo') as HTMLElement).click();
    expect(cerrada).toBe(false);

    (elemento.querySelector('.boton-cancelar') as HTMLButtonElement).click();

    expect(cerrada).toBe(true);
  });
});

describe('FormularioMetodoPagoComponent en modo modificar (HU-13)', () => {
  // Métodos guardados tal y como los envía GET /api/metodos-pago (con los datos sensibles ya ocultos)
  const VISA_GUARDADA: MetodoPago = {
    id: 'm1',
    codigoTipo: 'VISA',
    tipo: 'Visa',
    categoria: 'TARJETA',
    logo: '/imagenes/metodos-pago/visa.svg',
    titular: 'Laura García',
    detalle: '•••• 4242',
    caducidad: '12/39',
  };
  const BIZUM_GUARDADO: MetodoPago = {
    id: 'm2',
    codigoTipo: 'BIZUM',
    tipo: 'Bizum',
    categoria: 'BIZUM',
    logo: '/imagenes/metodos-pago/bizum.png',
    titular: null,
    detalle: '••• ••• 678',
    caducidad: null,
  };
  const CUENTA_GUARDADA: MetodoPago = {
    id: 'm3',
    codigoTipo: 'CUENTA_BANCARIA',
    tipo: 'Cuenta bancaria',
    categoria: 'CUENTA_BANCARIA',
    logo: '/imagenes/metodos-pago/cuenta-bancaria.svg',
    titular: 'Laura García',
    detalle: 'ES•• •••• 1332',
    caducidad: null,
  };

  let fixture: ComponentFixture<FormularioMetodoPagoComponent>;
  let http: HttpTestingController;
  let elemento: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [FormularioMetodoPagoComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  /**
   * Abre la ventana con un método guardado (como hace la página con [metodo]="…") y responde a la petición de
   * los métodos disponibles.
   */
  function abrir(metodo: MetodoPago): void {
    fixture = TestBed.createComponent(FormularioMetodoPagoComponent);
    fixture.componentRef.setInput('metodo', metodo);
    elemento = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    http.expectOne(URL_TIPOS_METODO_PAGO).flush(TIPOS);
    fixture.detectChanges();
  }

  const desplegable = () => elemento.querySelector('[formcontrolname="codigoTipo"]') as HTMLSelectElement;
  const caja = (campo: string) => elemento.querySelector(`input[name="${campo}"]`) as HTMLInputElement;
  const errores = () => Array.from(elemento.querySelectorAll('.error-campo')).map((e) => e.textContent?.trim());
  const texto = (selector: string) => elemento.querySelector(selector)?.textContent?.replaceAll(/\s+/g, ' ').trim();
  /** Etiquetas de los campos que llevan el asterisco de obligatorio. */
  const obligatorios = () =>
    Array.from(elemento.querySelectorAll('.campo-dinamico > span:first-child'))
      .filter((e) => e.querySelector('.obligatorio') !== null)
      .map((e) => e.textContent?.replace('*', '').trim());

  /** Escribe en un campo como lo haría el cliente (dispara el evento input). */
  const escribir = (campo: string, valor: string): void => escribirEnCampo(fixture, campo, valor);

  /** Pulsa "Guardar cambios" (envía el formulario). */
  function guardar(): void {
    (elemento.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  it('se abre como "Modificar método de pago", con su tipo elegido y bloqueado, y el titular y la caducidad ya escritos', () => {
    abrir(VISA_GUARDADA);

    expect(texto('dialog h2')).toBe('Modificar método de pago');
    expect(desplegable().value).toBe('VISA');
    expect(desplegable().disabled).toBe(true);
    expect(texto('#ayuda-codigoTipo')).toBe('El tipo no se puede cambiar: para usar otro, añade un método de pago nuevo.');
    expect(caja('titular').value).toBe('Laura García');
    expect(caja('caducidad').value).toBe('12/39');
    // El número completo nunca llega del backend: la caja está vacía y explica que así se mantiene el actual
    expect(caja('numeroTarjeta').value).toBe('');
    expect(texto('#ayuda-numeroTarjeta')).toBe(
      'Déjalo vacío para mantener el actual (•••• 4242). Si lo cambias, escribe también el CVC.',
    );
    expect(texto('#ayuda-cvc')).toBe('Solo si cambias el número: las 3 cifras del dorso de la tarjeta nueva.');
    expect(obligatorios()).toEqual(['Titular de la tarjeta', 'Caducidad']);
    expect(texto('.boton-guardar')).toBe('Guardar cambios');
    expect(errores()).toEqual([]);
  });

  it('si no se cambian los datos ocultos se mantienen: envía PUT con lo demás y avisa a la página', () => {
    abrir(VISA_GUARDADA);
    let creado: MetodoPago | undefined;
    let modificado: MetodoPago | undefined;
    fixture.componentInstance.metodoPagoCreado.subscribe((metodo) => (creado = metodo));
    fixture.componentInstance.metodoPagoModificado.subscribe((metodo) => (modificado = metodo));

    escribir('titular', '  Laura   García López ');
    guardar();

    const peticion = http.expectOne(`${URL_METODOS_PAGO}/m1`);
    expect(peticion.request.method).toBe('PUT');
    // Número y CVC vacíos: el backend mantiene el número que tenía
    expect(peticion.request.body).toEqual({
      codigoTipo: 'VISA',
      titular: 'Laura García López',
      numeroTarjeta: '',
      caducidad: '12/39',
      cvc: '',
    });
    expect(texto('.boton-guardar')).toBe('Guardando…');

    const despues = { ...VISA_GUARDADA, titular: 'Laura García López' };
    peticion.flush(despues);
    fixture.detectChanges();
    expect(modificado).toEqual(despues);
    expect(creado).toBeUndefined();
  });

  it('si se escribe un número nuevo, el CVC pasa a ser obligatorio y el número tiene que ser de su marca', () => {
    abrir(VISA_GUARDADA);

    escribir('numeroTarjeta', '5555555555554444');
    guardar();
    expect(errores()).toEqual(['Una tarjeta Visa empieza por 4', 'Escribe el CVC.']);
    expect(obligatorios()).toEqual(['Titular de la tarjeta', 'Caducidad', 'CVC']);

    escribir('numeroTarjeta', '4000056655665556');
    escribir('cvc', '123');
    guardar();

    const peticion = http.expectOne(`${URL_METODOS_PAGO}/m1`);
    expect(peticion.request.body).toEqual({
      codigoTipo: 'VISA',
      titular: 'Laura García',
      numeroTarjeta: '4000 0566 5566 5556',
      caducidad: '12/39',
      cvc: '123',
    });
    peticion.flush({ ...VISA_GUARDADA, detalle: '•••• 5556' });
  });

  it('si se borra el número nuevo, el CVC vuelve a ser opcional', () => {
    abrir(VISA_GUARDADA);

    escribir('numeroTarjeta', '4000');
    escribir('numeroTarjeta', '');
    guardar();

    expect(errores()).toEqual([]);
    http.expectOne(`${URL_METODOS_PAGO}/m1`).flush(VISA_GUARDADA);
  });

  it('el titular y la caducidad siguen siendo obligatorios y se comprueban igual que al añadir', () => {
    abrir(VISA_GUARDADA);

    escribir('titular', '   ');
    escribir('caducidad', '0120');
    guardar();

    // Ninguna petición (lo comprueba http.verify())
    expect(errores()).toEqual(['Escribe el titular.', 'La tarjeta está caducada']);
  });

  it('Bizum: el teléfono se puede dejar vacío para mantener el actual; si se escribe, se comprueba', () => {
    abrir(BIZUM_GUARDADO);

    expect(obligatorios()).toEqual([]);
    expect(texto('#ayuda-telefono')).toBe('Déjalo vacío para mantener el actual (••• ••• 678).');

    escribir('telefono', '512345678');
    guardar();
    expect(errores()).toEqual(['Móvil no válido. Ej.: 612 345 678']);

    escribir('telefono', '699111222');
    guardar();
    const peticion = http.expectOne(`${URL_METODOS_PAGO}/m2`);
    expect(peticion.request.body).toEqual({ codigoTipo: 'BIZUM', telefono: '699 111 222' });
    peticion.flush({ ...BIZUM_GUARDADO, detalle: '••• ••• 222' });
  });

  it('cuenta bancaria: el titular sale escrito y es obligatorio; el IBAN se puede dejar vacío', () => {
    abrir(CUENTA_GUARDADA);

    expect(caja('titular').value).toBe('Laura García');
    expect(caja('iban').value).toBe('');
    expect(obligatorios()).toEqual(['Titular de la cuenta']);
    guardar();

    const peticion = http.expectOne(`${URL_METODOS_PAGO}/m3`);
    expect(peticion.request.body).toEqual({ codigoTipo: 'CUENTA_BANCARIA', titular: 'Laura García', iban: '' });
    peticion.flush(CUENTA_GUARDADA);
  });

  it('si su tipo ya no se ofrece, lo explica y no deja guardar', () => {
    abrir({ ...VISA_GUARDADA, codigoTipo: 'AMEX', tipo: 'American Express' });

    expect(texto('form [role="alert"]')).toBe(
      'Este método de pago ya no se ofrece y no se puede modificar. Puedes eliminarlo y añadir otro.',
    );
    expect(texto('[formcontrolname="codigoTipo"] option')).toBe('American Express');
    expect(desplegable().disabled).toBe(true);
    expect(elemento.querySelector('.campo-dinamico')).toBeNull();
    expect(elemento.querySelector('.sin-elegir')).toBeNull();
    expect((elemento.querySelector('.boton-guardar') as HTMLButtonElement).disabled).toBe(true);
  });

  it('si el servidor rechaza los cambios, lo explica dentro de la ventana sin cerrarla', () => {
    abrir(BIZUM_GUARDADO);
    let modificado: MetodoPago | undefined;
    fixture.componentInstance.metodoPagoModificado.subscribe((metodo) => (modificado = metodo));
    escribir('telefono', '699 111 222');
    guardar();

    http
      .expectOne(`${URL_METODOS_PAGO}/m2`)
      .flush({ estado: 404, mensaje: 'El método de pago no existe' }, { status: 404, statusText: 'Not Found' });
    fixture.detectChanges();

    expect(texto('form [role="alert"]')).toBe('El método de pago no existe');
    expect(caja('telefono').value).toBe('699 111 222');
    expect(texto('.boton-guardar')).toBe('Guardar cambios');
    expect(modificado).toBeUndefined();
  });
});
