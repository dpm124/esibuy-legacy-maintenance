/*
 * HU-05 Añadir dirección — pruebas del formulario (ventana "Añadir dirección").
 *
 * Condición de satisfacción: "El cliente puede registrar una nueva dirección de envío en su cuenta antes de
 * realizar una compra y seleccionarla posteriormente durante el proceso de pago."
 *   → registrar: 'envía la dirección limpia al backend y avisa de que se ha creado'
 *   → reglas de los datos: 'sin rellenar no se envía…', 'los campos de números no aceptan letras…',
 *     'los campos de letras no aceptan números…', 'el código postal tiene que ser de la provincia elegida…'
 * Que después se pueda elegir al pagar depende de GET /api/direcciones (HU-04), que ya devuelve las direcciones nuevas.
 *
 * HU-08 Modificar dirección (al final del archivo): el mismo formulario, abierto con una dirección, sale con sus
 * datos escritos y al guardar envía PUT /api/direcciones/{id}. Condición: "El cliente puede modificar una dirección
 * guardada, excepto si está vinculada a un pedido pagado que todavía no ha finalizado" → si el backend lo impide
 * (409), la ventana explica el motivo.
 *
 * Cómo funcionan: HttpTestingController intercepta el POST (o el PUT) y cada prueba decide qué responde el servidor.
 */
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { URL_DIRECCIONES } from '../../services/identidad/direccion.service';
import { Direccion } from '../../types/direccion';
import { FormularioDireccionComponent } from './formulario-direccion.component';
import { PROVINCIAS, provinciaDelCodigoPostal } from './provincias';

// Respuesta del servidor cuando la dirección se guarda bien
const GUARDADA: Direccion = {
  id: 'd9',
  calle: 'Calle Toledo',
  numero: '12',
  pisoPuerta: null,
  codigoPostal: '13001',
  ciudad: 'Ciudad Real',
  provincia: 'Ciudad Real',
};

describe('FormularioDireccionComponent (HU-05)', () => {
  let fixture: ComponentFixture<FormularioDireccionComponent>;
  let http: HttpTestingController;
  let elemento: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [FormularioDireccionComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(FormularioDireccionComponent);
    http = TestBed.inject(HttpTestingController);
    elemento = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  // Ninguna petición sin responder ni de más
  afterEach(() => http.verify());

  /** Escribe en un campo como lo haría el cliente (dispara el evento input). */
  function escribir(campo: string, valor: string): void {
    const control = elemento.querySelector(`[formcontrolname="${campo}"]`) as HTMLInputElement;
    control.value = valor;
    control.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  /** Pulsa "Guardar dirección" (envía el formulario). */
  function guardar(): void {
    (elemento.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  /** Rellena los campos con datos válidos pero "mal tecleados" (espacios de más, letra en minúscula). */
  function rellenarValido(): void {
    escribir('calle', '  Calle   Toledo ');
    escribir('numero', ' 12b');
    escribir('pisoPuerta', '   ');
    escribir('codigoPostal', '13001');
    escribir('ciudad', 'Ciudad  Real ');
  }

  /** Elige una provincia en el desplegable como lo haría el cliente. */
  function elegirProvincia(nombre: string): void {
    const desplegable = elemento.querySelector('[formcontrolname="provincia"]') as HTMLSelectElement;
    desplegable.value = nombre;
    desplegable.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  const errores = () => Array.from(elemento.querySelectorAll('.error-campo')).map((e) => e.textContent?.trim());
  const provincia = () => (elemento.querySelector('[formcontrolname="provincia"]') as HTMLSelectElement).value;

  it('se abre en una ventana titulada "Añadir dirección", con las 52 provincias y sin errores a la vista', () => {
    expect(elemento.querySelector('dialog h2')?.textContent).toContain('Añadir dirección');
    // 52 provincias + la opción "Elige una provincia"
    expect(elemento.querySelectorAll('option')).toHaveLength(PROVINCIAS.length + 1);
    expect(PROVINCIAS).toHaveLength(52);
    expect(errores()).toEqual([]);
  });

  it('sin rellenar no se envía y explica qué falta en cada campo obligatorio', () => {
    guardar();

    expect(errores()).toEqual([
      'Escribe la calle.',
      'Escribe el número o «s/n».',
      'Escribe el código postal.',
      'Escribe la ciudad.',
      'Elige la provincia.',
    ]);
    // Ninguna petición al backend (lo comprueba http.verify())
  });

  it('un código postal que no es español de 5 cifras no se acepta', () => {
    rellenarValido();
    escribir('codigoPostal', '99999');
    guardar();

    expect(errores()).toEqual(['Código postal español no válido. Ej.: 13001']);
  });

  it('los campos de números no aceptan letras, y se avisa mientras se escribe (sin pulsar Guardar)', () => {
    escribir('codigoPostal', '13A01');
    escribir('numero', 'doce');

    expect(errores()).toEqual([
      'Número no válido. Ej.: 12, 12B o s/n',
      'Solo números.',
    ]);
  });

  it('los campos de letras no aceptan números ni símbolos, y un campo con solo espacios cuenta como vacío', () => {
    rellenarValido();
    escribir('calle', '123 Calle');
    escribir('pisoPuerta', '#3');
    escribir('ciudad', 'Ciudad Real 2');
    guardar();

    expect(errores()).toEqual([
      'Calle no válida. Ej.: Calle Toledo',
      'Piso no válido. Ej.: 3º B',
      'Ciudad no válida: solo letras. Ej.: Ciudad Real',
    ]);

    escribir('calle', '   ');
    expect(errores()[0]).toBe('Escribe la calle.');
    // Con errores no se envía nada (lo comprueba http.verify())
  });

  it('el código postal tiene que ser de la provincia elegida', () => {
    rellenarValido();
    // 13001 es de Ciudad Real (se ha elegido sola); el cliente la cambia a mano por Albacete
    elegirProvincia('Albacete');
    guardar();

    expect(errores()).toEqual(['No es de Albacete (sus códigos empiezan por 02).']);
    expect(elemento.querySelector('[formcontrolname="codigoPostal"]')?.getAttribute('aria-invalid')).toBe('true');
  });

  it('al escribir el código postal se elige sola su provincia', () => {
    escribir('codigoPostal', '02001');
    expect(provincia()).toBe('Albacete');

    escribir('codigoPostal', '13500');
    expect(provincia()).toBe('Ciudad Real');
    expect(provinciaDelCodigoPostal('28080')).toBe('Madrid');
    expect(provinciaDelCodigoPostal('123')).toBeNull();
  });

  it('envía la dirección limpia al backend y avisa de que se ha creado', () => {
    const creada = vi.fn();
    fixture.componentInstance.direccionCreada.subscribe(creada);
    rellenarValido();
    guardar();

    // Sin espacios sobrantes, la letra del número en mayúscula, el piso vacío como null
    // y la provincia elegida por el código postal
    const peticion = http.expectOne(URL_DIRECCIONES);
    expect(peticion.request.method).toBe('POST');
    expect(peticion.request.body).toEqual({
      calle: 'Calle Toledo',
      numero: '12B',
      pisoPuerta: null,
      codigoPostal: '13001',
      ciudad: 'Ciudad Real',
      provincia: 'Ciudad Real',
    });

    // Mientras espera la respuesta, el botón está desactivado y lo dice
    const boton = elemento.querySelector('.boton-guardar') as HTMLButtonElement;
    expect(boton.disabled).toBe(true);
    expect(boton.textContent?.trim()).toBe('Guardando…');

    peticion.flush(GUARDADA, { status: 201, statusText: 'Created' });
    expect(creada).toHaveBeenCalledWith(GUARDADA);
  });

  it('si el servidor rechaza los datos, enseña su motivo sin borrar lo escrito', () => {
    rellenarValido();
    guardar();

    http.expectOne(URL_DIRECCIONES).flush(
      { estado: 400, mensaje: 'El código postal debe ser español y tener 5 cifras' },
      { status: 400, statusText: 'Bad Request' },
    );
    fixture.detectChanges();

    expect(elemento.querySelector('.aviso-error')?.textContent?.trim()).toBe(
      'El código postal debe ser español y tener 5 cifras',
    );
    expect((elemento.querySelector('[formcontrolname="calle"]') as HTMLInputElement).value).toBe('  Calle   Toledo ');
    expect((elemento.querySelector('.boton-guardar') as HTMLButtonElement).disabled).toBe(false);
  });

  it('si no hay conexión con el servidor lo dice', () => {
    rellenarValido();
    guardar();

    // Sin conexión, Angular entrega un error de red con status 0
    http.expectOne(URL_DIRECCIONES).error(new ProgressEvent('error'));
    fixture.detectChanges();

    expect(elemento.querySelector('.aviso-error')?.textContent?.trim()).toBe(
      'No se ha podido conectar con el servidor. Inténtalo de nuevo más tarde.',
    );
  });

  it('"Cancelar" y la X de la ventana avisan para cerrarla sin guardar; pulsar fuera no la cierra', () => {
    const cerrar = vi.fn();
    fixture.componentInstance.cerrar.subscribe(cerrar);

    // Un clic en el fondo oscuro no hace nada: así no se pierde lo escrito por un clic sin querer
    (elemento.querySelector('.fondo') as HTMLElement).click();
    expect(cerrar).not.toHaveBeenCalled();

    (elemento.querySelector('.secondary-button') as HTMLButtonElement).click();
    (elemento.querySelector('dialog .cerrar') as HTMLButtonElement).click();

    expect(cerrar).toHaveBeenCalledTimes(2);
  });
});

describe('FormularioDireccionComponent en modo modificar (HU-08)', () => {
  // Dirección guardada que el cliente quiere modificar (sin piso)
  const GUARDADA_ANTES: Direccion = {
    id: 'd2',
    calle: 'Paseo de la Universidad',
    numero: '4',
    pisoPuerta: null,
    codigoPostal: '13071',
    ciudad: 'Ciudad Real',
    provincia: 'Ciudad Real',
  };

  let fixture: ComponentFixture<FormularioDireccionComponent>;
  let http: HttpTestingController;
  let elemento: HTMLElement;

  // La dirección se pasa ANTES de pintar por primera vez, como hace la página con [direccion]="…"
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [FormularioDireccionComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(FormularioDireccionComponent);
    fixture.componentRef.setInput('direccion', GUARDADA_ANTES);
    http = TestBed.inject(HttpTestingController);
    elemento = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  /** Valor de un campo del formulario. */
  const valor = (campo: string) =>
    (elemento.querySelector(`[formcontrolname="${campo}"]`) as HTMLInputElement | HTMLSelectElement).value;

  /** Escribe en un campo como lo haría el cliente. */
  function escribir(campo: string, texto: string): void {
    const control = elemento.querySelector(`[formcontrolname="${campo}"]`) as HTMLInputElement;
    control.value = texto;
    control.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  /** Pulsa "Guardar cambios". */
  function guardar(): void {
    (elemento.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  it('se abre como "Modificar dirección", con los datos de la dirección ya escritos y "Guardar cambios"', () => {
    expect(elemento.querySelector('dialog h2')?.textContent).toContain('Modificar dirección');
    expect(valor('calle')).toBe('Paseo de la Universidad');
    expect(valor('numero')).toBe('4');
    expect(valor('pisoPuerta')).toBe('');
    expect(valor('codigoPostal')).toBe('13071');
    expect(valor('ciudad')).toBe('Ciudad Real');
    expect(valor('provincia')).toBe('Ciudad Real');
    expect(elemento.querySelector('.boton-guardar')?.textContent?.trim()).toBe('Guardar cambios');
    // Nada más abrir no hay errores a la vista
    expect(elemento.querySelectorAll('.error-campo')).toHaveLength(0);
  });

  it('al guardar envía PUT con los datos limpios y avisa con direccionModificada (no crea otra)', () => {
    const creada = vi.fn();
    const modificada = vi.fn();
    fixture.componentInstance.direccionCreada.subscribe(creada);
    fixture.componentInstance.direccionModificada.subscribe(modificada);

    escribir('pisoPuerta', ' 2º  A ');
    guardar();

    const peticion = http.expectOne(`${URL_DIRECCIONES}/d2`);
    expect(peticion.request.method).toBe('PUT');
    expect(peticion.request.body).toEqual({
      calle: 'Paseo de la Universidad',
      numero: '4',
      pisoPuerta: '2º A',
      codigoPostal: '13071',
      ciudad: 'Ciudad Real',
      provincia: 'Ciudad Real',
    });

    const despues: Direccion = { ...GUARDADA_ANTES, pisoPuerta: '2º A' };
    peticion.flush(despues);
    expect(modificada).toHaveBeenCalledWith(despues);
    expect(creada).not.toHaveBeenCalled();
  });

  it('los datos cambiados se comprueban con las mismas reglas que al añadir', () => {
    escribir('calle', '   ');
    escribir('numero', 'doce');
    guardar();

    // Una calle con solo espacios y un número con letras no se envían (lo comprueba http.verify())
    expect(Array.from(elemento.querySelectorAll('.error-campo')).map((e) => e.textContent?.trim())).toEqual([
      'Escribe la calle.',
      'Número no válido. Ej.: 12, 12B o s/n',
    ]);
  });

  it('si la dirección está en un pedido pagado sin finalizar (409), explica el motivo sin cerrar ni borrar lo escrito', () => {
    const modificada = vi.fn();
    fixture.componentInstance.direccionModificada.subscribe(modificada);
    escribir('numero', '6');
    guardar();

    http.expectOne(`${URL_DIRECCIONES}/d2`).flush(
      {
        estado: 409,
        mensaje:
          'No puedes modificar esta dirección: la usa un pedido pagado que todavía no ha finalizado. ' +
          'Podrás hacerlo cuando lo recibas.',
      },
      { status: 409, statusText: 'Conflict' },
    );
    fixture.detectChanges();

    expect(elemento.querySelector('.aviso-error')?.textContent?.trim()).toBe(
      'No puedes modificar esta dirección: la usa un pedido pagado que todavía no ha finalizado. ' +
        'Podrás hacerlo cuando lo recibas.',
    );
    expect(valor('numero')).toBe('6');
    expect(modificada).not.toHaveBeenCalled();
  });
});
