import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { URL_CATEGORIAS } from '../../../services/tienda/categoria.service';
import { Categoria } from '../../../types/categoria';
import { CategoriasComponent } from './categorias.component';

function categoria(id: string, nombre: string, descripcion: string): Categoria {
  return { id, nombre, descripcion, fechaCreacion: '2026-10-05T12:00:00Z', fechaModificacion: null };
}

const INICIALES: Categoria[] = [
  categoria('1', 'Hogar', 'Muebles y decoración'),
  categoria('2', 'Deportes', 'Zapatillas y balones'),
  categoria('3', 'Electrónica', 'Accesorios y móviles'),
];

describe('CategoriasComponent (HU-26)', () => {
  let fixture: ComponentFixture<CategoriasComponent>;
  let http: HttpTestingController;
  let elemento: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CategoriasComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(CategoriasComponent);
    http = TestBed.inject(HttpTestingController);
    elemento = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    http.expectOne(URL_CATEGORIAS).flush(INICIALES);
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  const columna = (n: number) =>
    Array.from(elemento.querySelectorAll(`tbody tr td:nth-child(${n})`)).map((td) => td.textContent?.trim());
  const nombres = () => columna(1);

  function pulsar(selector: string, dentroDe: ParentNode = elemento): void {
    (dentroDe.querySelector(selector) as HTMLElement).click();
    fixture.detectChanges();
  }

  function pulsarAccion(nombreCategoria: string, accion: 'Ver' | 'Editar' | 'Borrar'): void {
    const fila = Array.from(elemento.querySelectorAll('tbody tr')).find((tr) =>
      tr.textContent?.includes(nombreCategoria),
    ) as HTMLElement;
    pulsar(`[title="${accion} categoría"]`, fila);
  }

  function escribir(selector: string, texto: string): void {
    const campo = elemento.querySelector(selector) as HTMLInputElement | HTMLTextAreaElement;
    campo.value = texto;
    campo.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  function enviarFormulario(nombre: string, descripcion: string): void {
    escribir('#nombre-categoria', nombre);
    escribir('#descripcion-categoria', descripcion);
    (elemento.querySelector('app-formulario-categoria form') as HTMLFormElement).dispatchEvent(new Event('submit'));
    fixture.detectChanges();
  }

  it('lista las categorías con nombre y descripción, ordenadas por nombre', () => {
    expect(nombres()).toEqual(['Deportes', 'Electrónica', 'Hogar']);
    expect(columna(2)).toEqual(['Zapatillas y balones', 'Accesorios y móviles', 'Muebles y decoración']);
    expect(elemento.querySelector('.result-count')?.textContent).toContain('3 categorías');
  });

  it('ordena por nombre al revés al pulsar otra vez la columna Nombre', () => {
    pulsar('th:nth-child(1) .sort-button');
    expect(nombres()).toEqual(['Hogar', 'Electrónica', 'Deportes']);
    expect(elemento.querySelector('th:nth-child(1)')?.getAttribute('aria-sort')).toBe('descending');
  });

  it('ordena por descripción al pulsar la columna Descripción', () => {
    pulsar('th:nth-child(2) .sort-button');
    expect(nombres()).toEqual(['Electrónica', 'Hogar', 'Deportes']);
  });

  it('el buscador filtra por nombre sin distinguir mayúsculas ni tildes', () => {
    escribir('.buscador', 'ELECTRONICA');
    expect(nombres()).toEqual(['Electrónica']);
    expect(elemento.querySelector('.result-count')?.textContent).toContain('1 de 3');
  });

  it('avisa cuando ninguna categoría coincide con la búsqueda', () => {
    escribir('.buscador', 'juguetes');
    expect(elemento.querySelector('tbody')).toBeNull();
    expect(elemento.querySelector('.estado-vacio')?.textContent).toContain('Ninguna categoría coincide con «juguetes»');
  });

  it('el botón "Añadir categoría" abre el formulario en una ventana y la crea', () => {
    pulsar('.boton-anadir');
    expect(elemento.querySelector('dialog h2')?.textContent).toContain('Añadir categoría');

    enviarFormulario('  Moda ', ' Ropa y complementos ');

    const peticion = http.expectOne(URL_CATEGORIAS);
    expect(peticion.request.method).toBe('POST');
    expect(peticion.request.body).toEqual({ nombre: 'Moda', descripcion: 'Ropa y complementos' });
    peticion.flush(categoria('4', 'Moda', 'Ropa y complementos'));
    fixture.detectChanges();

    expect(elemento.querySelector('dialog')).toBeNull();
    expect(nombres()).toEqual(['Deportes', 'Electrónica', 'Hogar', 'Moda']);
    expect(elemento.querySelector('.aviso-exito')?.textContent).toContain('Categoría «Moda» creada correctamente');
  });

  it('muestra dentro de la ventana el error del servidor si el nombre ya existe', () => {
    pulsar('.boton-anadir');
    enviarFormulario('hogar', 'Otra descripción');

    http.expectOne(URL_CATEGORIAS).flush(
      { estado: 409, mensaje: 'Ya existe una categoría con el nombre «hogar»' },
      { status: 409, statusText: 'Conflict' },
    );
    fixture.detectChanges();

    expect(elemento.querySelector('dialog .aviso-error')?.textContent).toContain('Ya existe una categoría');
  });

  it('no envía el formulario si faltan el nombre o la descripción', () => {
    pulsar('.boton-anadir');
    enviarFormulario('   ', '');

    http.expectNone(URL_CATEGORIAS);
    const errores = Array.from(elemento.querySelectorAll('.error-campo')).map((p) => p.textContent);
    expect(errores.length).toBe(2);
  });

  it('el lápiz abre el formulario relleno y guarda los cambios', () => {
    pulsarAccion('Hogar', 'Editar');
    expect((elemento.querySelector('#nombre-categoria') as HTMLInputElement).value).toBe('Hogar');
    expect((elemento.querySelector('#descripcion-categoria') as HTMLTextAreaElement).value).toBe('Muebles y decoración');

    enviarFormulario('Hogar y jardín', 'Muebles, decoración y jardín');

    const peticion = http.expectOne(`${URL_CATEGORIAS}/1`);
    expect(peticion.request.method).toBe('PUT');
    peticion.flush({ ...categoria('1', 'Hogar y jardín', 'Muebles, decoración y jardín'), fechaModificacion: '2026-10-05T11:00:00Z' });
    fixture.detectChanges();

    expect(nombres()).toEqual(['Deportes', 'Electrónica', 'Hogar y jardín']);
    expect(elemento.querySelector('.aviso-exito')?.textContent).toContain('actualizada correctamente');
  });

  it('el ojo muestra el detalle de la categoría', () => {
    pulsarAccion('Deportes', 'Ver');
    const detalle = elemento.querySelector('.detalle')?.textContent;
    expect(detalle).toContain('Deportes');
    expect(detalle).toContain('Zapatillas y balones');
    expect(detalle).toContain('05/10/2026');
  });

  it('la papelera pide confirmación y borra la categoría', () => {
    pulsarAccion('Hogar', 'Borrar');
    expect(elemento.querySelector('app-dialogo-confirmacion')?.textContent).toContain('¿Seguro que quieres borrar la categoría «Hogar»?');

    pulsar('.boton-confirmar');

    const peticion = http.expectOne(`${URL_CATEGORIAS}/1`);
    expect(peticion.request.method).toBe('DELETE');
    peticion.flush(null, { status: 204, statusText: 'No Content' });
    fixture.detectChanges();

    expect(nombres()).toEqual(['Deportes', 'Electrónica']);
    expect(elemento.querySelector('.aviso-exito')?.textContent).toContain('Categoría «Hogar» borrada correctamente');
  });

  it('si la categoría está en uso no se borra y se explica el motivo', () => {
    pulsarAccion('Hogar', 'Borrar');
    pulsar('.boton-confirmar');

    http.expectOne(`${URL_CATEGORIAS}/1`).flush(
      { estado: 409, mensaje: 'No se puede borrar la categoría «Hogar» porque la usan productos o vendedores' },
      { status: 409, statusText: 'Conflict' },
    );
    fixture.detectChanges();

    expect(nombres()).toContain('Hogar');
    expect(elemento.querySelector('.aviso-error')?.textContent).toContain('porque la usan productos');
  });
});
