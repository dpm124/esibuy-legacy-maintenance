import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { URL_PERFIL_VENDEDOR } from '../../services/identidad/perfil-vendedor.service';
import { SesionService } from '../../services/identidad/sesion.service';
import { URL_CATEGORIAS } from '../../services/tienda/categoria.service';
import { PerfilVendedor } from '../../types/perfil-vendedor';
import { VendedorMiCuenta } from './vendedor-mi-cuenta';

const URL_CATEGORIAS_PUBLICAS = `${URL_CATEGORIAS}/publicas`;

const PERFIL: PerfilVendedor = {
  nombre: 'Carlos',
  apellidos: 'Martínez Ruiz',
  email: 'carlos@esibuy.com',
  nombreComercial: 'TechStore Carlos',
  categoriaId: 'cat-2',
  dni: '20000001C',
  telefono: '698765432',
  imagen: null,
  fechaRegistro: '2026-01-01T00:00:00Z',
};

const CATEGORIAS = [
  { id: 'cat-1', nombre: 'Audio y sonido' },
  { id: 'cat-2', nombre: 'Informática' },
  { id: 'cat-3', nombre: 'Hogar' },
];

describe('VendedorMiCuenta (HDU 332)', () => {
  let fixture: ComponentFixture<VendedorMiCuenta>;
  let http: HttpTestingController;
  let elemento: HTMLElement;

  beforeEach(async () => {
    localStorage.clear();
    await TestBed.configureTestingModule({
      imports: [VendedorMiCuenta],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    TestBed.inject(SesionService).guardarSesion({
      email: PERFIL.email,
      nombre: 'Carlos',
      rol: 'VENDEDOR',
    });
    fixture = TestBed.createComponent(VendedorMiCuenta);
    http = TestBed.inject(HttpTestingController);
    elemento = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  /**
   * Responde a las dos peticiones que lanza la página al abrirse: el perfil y las categorías.
   * Angular escribe el valor de un desplegable "tras el siguiente render" cuando sus opciones llegan después de
   * crearse; en el navegador ese render siempre llega, en el test hay que forzarlo con tick().
   */
  function cargar(): void {
    http.expectOne(URL_PERFIL_VENDEDOR).flush(PERFIL);
    http.expectOne(URL_CATEGORIAS_PUBLICAS).flush(CATEGORIAS);
    fixture.detectChanges();
    TestBed.tick();
  }

  const campo = (selector: string) => elemento.querySelector(selector) as HTMLInputElement;

  function pulsar(selector: string): void {
    campo(selector).click();
    fixture.detectChanges();
  }

  function escribir(selector: string, valor: string): void {
    const control = campo(selector);
    control.value = valor;
    control.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  function elegirCategoria(valor: string): void {
    const select = elemento.querySelector('#vendedor-categoria') as HTMLSelectElement;
    select.value = valor;
    select.dispatchEvent(new Event('change'));
    fixture.detectChanges();
  }

  function enviar(): void {
    (elemento.querySelector('form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  const peticionGuardado = () =>
    http.expectOne((peticion) => peticion.method === 'PUT' && peticion.url === URL_PERFIL_VENDEDOR);

  it('muestra los datos del vendedor en modo consulta, con los campos deshabilitados', () => {
    cargar();

    expect(campo('#vendedor-nombre').value).toBe('Carlos');
    expect(campo('#vendedor-apellidos').value).toBe('Martínez Ruiz');
    expect(campo('#vendedor-nombre-comercial').value).toBe('TechStore Carlos');
    expect(campo('#vendedor-dni').value).toBe('20000001C');
    expect(campo('#vendedor-telefono').value).toBe('698765432');
    expect((elemento.querySelector('#vendedor-categoria') as HTMLSelectElement).value).toBe('cat-2');
    expect(campo('#vendedor-nombre').disabled).toBe(true);
    expect(campo('#vendedor-nombre-comercial').disabled).toBe(true);
    expect(campo('#vendedor-email').value).toBe('carlos@esibuy.com');
    expect(campo('#vendedor-email').disabled).toBe(true);
  });

  it('ofrece como categorías las del catálogo público', () => {
    cargar();

    const opciones = Array.from(
      (elemento.querySelector('#vendedor-categoria') as HTMLSelectElement).options,
    ).map((opcion) => opcion.textContent?.trim());

    expect(opciones).toEqual(['Selecciona una categoría', 'Audio y sonido', 'Informática', 'Hogar']);
  });

  it('al pulsar Editar habilita los campos, salvo el correo, y ofrece Guardar y Cancelar', () => {
    cargar();

    pulsar('.boton-modificar');

    expect(campo('#vendedor-nombre').disabled).toBe(false);
    expect(campo('#vendedor-nombre-comercial').disabled).toBe(false);
    expect(campo('#vendedor-email').disabled).toBe(true);
    expect(elemento.querySelector('.boton-guardar')).not.toBeNull();
    expect(elemento.querySelector('.boton-cancelar')).not.toBeNull();
    expect(elemento.querySelector('.boton-modificar')).toBeNull();
  });

  it('Cancelar descarta los cambios y no llama al backend', () => {
    cargar();
    pulsar('.boton-modificar');
    escribir('#vendedor-nombre-comercial', 'Otra tienda');

    pulsar('.boton-cancelar');

    expect(campo('#vendedor-nombre-comercial').value).toBe('TechStore Carlos');
    expect(campo('#vendedor-nombre-comercial').disabled).toBe(true);
  });

  it('guarda los cambios con un PUT, recortando los espacios del nombre comercial, y vuelve al modo consulta', () => {
    cargar();
    pulsar('.boton-modificar');
    escribir('#vendedor-nombre', 'Carlos Eduardo');
    escribir('#vendedor-nombre-comercial', '  TechStore Plus  ');
    elegirCategoria('cat-3');

    enviar();

    const peticion = peticionGuardado();
    expect(peticion.request.body).toEqual({
      nombre: 'Carlos Eduardo',
      apellidos: 'Martínez Ruiz',
      nombreComercial: 'TechStore Plus',
      categoriaId: 'cat-3',
      dni: '20000001C',
      telefono: '698765432',
    });
    peticion.flush({
      ...PERFIL,
      nombre: 'Carlos Eduardo',
      nombreComercial: 'TechStore Plus',
      categoriaId: 'cat-3',
    });
    fixture.detectChanges();

    expect(elemento.querySelector('.aviso-exito')?.textContent).toContain('se han guardado correctamente');
    expect(campo('#vendedor-nombre').value).toBe('Carlos Eduardo');
    expect(campo('#vendedor-nombre').disabled).toBe(true);
    expect(elemento.querySelector('.boton-modificar')).not.toBeNull();
  });

  it('actualiza el nombre guardado en la sesión cuando cambia', () => {
    cargar();
    pulsar('.boton-modificar');
    escribir('#vendedor-nombre', 'Carlos Eduardo');

    enviar();
    peticionGuardado().flush({ ...PERFIL, nombre: 'Carlos Eduardo' });

    expect(TestBed.inject(SesionService).usuario()?.nombre).toBe('Carlos Eduardo');
  });

  it('no envía nada y avisa si el nombre comercial está vacío', () => {
    cargar();
    pulsar('.boton-modificar');
    escribir('#vendedor-nombre-comercial', '   ');

    enviar();

    expect(elemento.querySelector('.error-campo')?.textContent).toContain('nombre comercial');
  });

  it('no envía nada si el teléfono no tiene 9 dígitos', () => {
    cargar();
    pulsar('.boton-modificar');
    escribir('#vendedor-telefono', '12345');

    enviar();

    expect(elemento.querySelector('.error-campo')?.textContent).toContain('9 dígitos');
  });

  it('avisa bajo el campo si otro vendedor ya usa el nombre comercial (409)', () => {
    cargar();
    pulsar('.boton-modificar');
    escribir('#vendedor-nombre-comercial', 'Hogar Sonia');

    enviar();
    peticionGuardado().flush(
      { mensaje: 'El nombre comercial ya está registrado' },
      { status: 409, statusText: 'Conflict' },
    );
    fixture.detectChanges();

    expect(elemento.querySelector('.error-campo')?.textContent).toContain('Otro vendedor ya usa ese nombre comercial');
    expect(elemento.querySelector('.boton-guardar')).not.toBeNull();
    expect((campo('.boton-guardar') as HTMLButtonElement).disabled).toBe(false);
  });

  it('muestra el mensaje del servidor si falla el guardado', () => {
    cargar();
    pulsar('.boton-modificar');

    enviar();
    peticionGuardado().flush(
      { mensaje: 'La categoría seleccionada no existe' },
      { status: 400, statusText: 'Bad Request' },
    );
    fixture.detectChanges();

    expect(elemento.querySelector('.aviso-error')?.textContent).toContain('La categoría seleccionada no existe');
    expect(elemento.querySelector('.boton-guardar')).not.toBeNull();
  });

  it('permite reintentar si falla la carga del perfil', () => {
    http.expectOne(URL_PERFIL_VENDEDOR).flush({}, { status: 500, statusText: 'Server Error' });
    http.expectOne(URL_CATEGORIAS_PUBLICAS).flush(CATEGORIAS);
    fixture.detectChanges();

    expect(elemento.querySelector('.cuenta-error')?.textContent).toContain('No se han podido cargar tus datos');

    pulsar('.cuenta-error button');
    http.expectOne(URL_PERFIL_VENDEDOR).flush(PERFIL);
    fixture.detectChanges();

    expect(campo('#vendedor-nombre').value).toBe('Carlos');
  });

  it('mantiene la opción de eliminar la cuenta', () => {
    cargar();

    pulsar('.boton-eliminar');

    expect(elemento.querySelector('app-dialogo-confirmacion')).not.toBeNull();
  });
});
