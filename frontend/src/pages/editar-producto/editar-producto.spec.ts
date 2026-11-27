import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { URL_CATEGORIAS } from '../../services/tienda/categoria.service';
import { EditarProducto } from './editar-producto';

const CABECERA_PNG = [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a];

describe('EditarProducto', () => {
  const idProducto = 'producto-1';
  const idCategoria = 'abcdef0123456789abcdef01';

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [EditarProducto],
      providers: [
        provideRouter([{ path: 'vendedor/productos/:id/editar', component: EditarProducto }]),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    }).compileComponents();
  });

  afterEach(() => TestBed.inject(HttpTestingController).verify());

  async function abrirFormulario() {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl(`/vendedor/productos/${idProducto}/editar`, EditarProducto);
    TestBed.inject(HttpTestingController)
      .expectOne(`https://localhost:8081/api/productos/mis-productos/${idProducto}`)
      .flush({
        id: idProducto,
        nombre: 'Teclado mecánico',
        descripcion: 'Teclado compacto',
        precio: 79.9,
        descuento: 5,
        descuentoPremium: 10,
        imagen: '/imagenes/productos/teclado.jpg',
        categorias: ['Informática'],
        idsCategorias: [idCategoria],
        stock: 7,
        disponible: true,
        soloPremium: true,
        fechaCreacion: '2026-10-22T12:00:00Z',
      });
    TestBed.inject(HttpTestingController)
      .expectOne(`${URL_CATEGORIAS}/publicas`)
      .flush([{ id: idCategoria, nombre: 'Informática' }]);
    harness.detectChanges();
    return harness;
  }

  it('precarga los campos actuales y guarda los cambios en el endpoint vendedor', async () => {
    const harness = await abrirFormulario();
    const elemento = harness.routeNativeElement as HTMLElement;
    const nombre = elemento.querySelector<HTMLInputElement>('[formcontrolname="nombre"]')!;
    expect(nombre.value).toBe('Teclado mecánico');
    expect(elemento.querySelector<HTMLInputElement>('.category-option input')?.checked).toBe(true);
    expect(elemento.querySelector<HTMLInputElement>('[formcontrolname="soloPremium"]')?.checked).toBe(true);

    nombre.value = 'Teclado actualizado';
    nombre.dispatchEvent(new Event('input', { bubbles: true }));
    const exclusivo = elemento.querySelector<HTMLInputElement>('[formcontrolname="soloPremium"]')!;
    exclusivo.checked = false;
    exclusivo.dispatchEvent(new Event('change', { bubbles: true }));
    harness.detectChanges();
    elemento.querySelector<HTMLFormElement>('form')!
      .dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));

    const peticion = TestBed.inject(HttpTestingController)
      .expectOne(`https://localhost:8081/api/productos/mis-productos/${idProducto}`);
    expect(peticion.request.method).toBe('PUT');
    expect(peticion.request.body).toEqual({
      nombre: 'Teclado actualizado',
      categorias: [idCategoria],
      descripcion: 'Teclado compacto',
      precio: 79.9,
      stock: 7,
      descuento: 5,
      descuentoPremium: 10,
      disponible: true,
      soloPremium: false,
    });
    peticion.flush({
      id: idProducto,
      nombre: 'Teclado actualizado',
      descripcion: 'Teclado compacto',
      precio: 79.9,
      descuento: 5,
      descuentoPremium: 10,
      categorias: ['Informática'],
      idsCategorias: [idCategoria],
      stock: 7,
      disponible: true,
      soloPremium: false,
      fechaCreacion: '2026-10-22T12:00:00Z',
    });
    TestBed.inject(HttpTestingController).expectNone(
      `https://localhost:8081/api/productos/mis-productos/${idProducto}/imagen`
    );
    harness.detectChanges();

    expect(elemento.textContent).toContain('Los cambios se han guardado correctamente.');
    expect(elemento.querySelector<HTMLInputElement>('[formcontrolname="soloPremium"]')?.checked).toBe(false);
  });

  it('muestra validaciones de nombre, precio, stock y categorías sin enviar datos inválidos', async () => {
    const harness = await abrirFormulario();
    const elemento = harness.routeNativeElement as HTMLElement;
    const nombre = elemento.querySelector<HTMLInputElement>('[formcontrolname="nombre"]')!;
    nombre.value = '';
    nombre.dispatchEvent(new Event('input', { bubbles: true }));
    const precio = elemento.querySelector<HTMLInputElement>('[formcontrolname="precio"]')!;
    precio.value = '-1';
    precio.dispatchEvent(new Event('input', { bubbles: true }));
    const stock = elemento.querySelector<HTMLInputElement>('[formcontrolname="stock"]')!;
    stock.value = '-1';
    stock.dispatchEvent(new Event('input', { bubbles: true }));
    const categoria = elemento.querySelector<HTMLInputElement>('.category-option input')!;
    categoria.checked = false;
    categoria.dispatchEvent(new Event('change', { bubbles: true }));
    elemento.querySelector<HTMLFormElement>('form')!
      .dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
    harness.detectChanges();

    expect(elemento.textContent).toContain('Introduce un nombre (máximo 200 caracteres).');
    expect(elemento.textContent).toContain('Introduce un precio igual o superior a 0.');
    expect(elemento.textContent).toContain('El stock debe ser un entero no negativo.');
    expect(elemento.textContent).toContain('Selecciona al menos una categoría.');
    TestBed.inject(HttpTestingController)
      .expectNone(`https://localhost:8081/api/productos/mis-productos/${idProducto}`);
  });

  it('informa cuando el producto no existe o no pertenece al vendedor', async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl(`/vendedor/productos/${idProducto}/editar`, EditarProducto);
    const http = TestBed.inject(HttpTestingController);
    const peticionDetalle = http.expectOne(`https://localhost:8081/api/productos/mis-productos/${idProducto}`);
    http.expectOne(`${URL_CATEGORIAS}/publicas`)
      .flush([{ id: idCategoria, nombre: 'Informática' }]);
    peticionDetalle.flush({ mensaje: 'No encontrado' }, { status: 404, statusText: 'Not Found' });
    harness.detectChanges();

    expect(harness.routeNativeElement?.textContent).toContain(
      'No se encontró el producto o no pertenece a tu cuenta.',
    );
  });

  it('sustituye la imagen después de guardar los datos', async () => {
  const harness = await abrirFormulario();
  const elemento = harness.routeNativeElement as HTMLElement;
  const http = TestBed.inject(HttpTestingController);

  const archivo = new File(
    [new Uint8Array(CABECERA_PNG)],
    'nueva.png',
    { type: 'image/png' }
  );

  const entrada = elemento.querySelector<HTMLInputElement>(
    'input[type="file"]'
  )!;

  Object.defineProperty(entrada, 'files', {
    configurable: true,
    value: [archivo],
  });

  entrada.dispatchEvent(new Event('change', { bubbles: true }));
  await vi.waitFor(() => {
    harness.detectChanges();
    expect(elemento.textContent).toContain('Nueva imagen seleccionada: nueva.png');
  });

  elemento.querySelector<HTMLFormElement>('form')!
    .dispatchEvent(new Event('submit', {
      bubbles: true,
      cancelable: true
    }));

  const url = `https://localhost:8081/api/productos/mis-productos/${idProducto}`;

  const respuesta = {
    id: idProducto,
    nombre: 'Teclado mecánico',
    descripcion: 'Teclado compacto',
    precio: 79.9,
    descuento: 5,
    descuentoPremium: 10,
    imagen: '/api/imagenes/productos/antigua.png',
    categorias: ['Informática'],
    idsCategorias: [idCategoria],
    stock: 7,
    disponible: true,
    soloPremium: true,
    fechaCreacion: '2026-10-22T12:00:00Z',
  };

  const peticionDatos = http.expectOne(url);
  expect(peticionDatos.request.method).toBe('PUT');
  peticionDatos.flush(respuesta);

  const peticionImagen = http.expectOne(`${url}/imagen`);
  expect(peticionImagen.request.method).toBe('POST');
  expect(peticionImagen.request.body).toBeInstanceOf(FormData);

  const formData = peticionImagen.request.body as FormData;
  expect((formData.get('imagen') as File).name).toBe('nueva.png');

  peticionImagen.flush({
    ...respuesta,
    imagen: '/api/imagenes/productos/nueva.png',
  });

  harness.detectChanges();

  expect(elemento.textContent).toContain(
    'Los cambios se han guardado correctamente.'
  );

  expect(
    elemento.querySelector<HTMLImageElement>(
      '.imagen-producto-actual img'
    )?.src
  ).toBe('https://localhost:8081/api/imagenes/productos/nueva.png');
});
it('informa si los datos se guardan pero falla la imagen', async () => {
  const harness = await abrirFormulario();
  const elemento = harness.routeNativeElement as HTMLElement;
  const http = TestBed.inject(HttpTestingController);

  const archivo = new File(
    [new Uint8Array(CABECERA_PNG)],
    'nueva.png',
    { type: 'image/png' }
  );

  const entrada = elemento.querySelector<HTMLInputElement>(
    'input[type="file"]'
  )!;

  Object.defineProperty(entrada, 'files', {
    configurable: true,
    value: [archivo],
  });

  entrada.dispatchEvent(new Event('change', { bubbles: true }));
  await vi.waitFor(() => {
    harness.detectChanges();
    expect(elemento.textContent).toContain('Nueva imagen seleccionada: nueva.png');
  });

  elemento.querySelector<HTMLFormElement>('form')!
    .dispatchEvent(new Event('submit', {
      bubbles: true,
      cancelable: true
    }));

  const url = `https://localhost:8081/api/productos/mis-productos/${idProducto}`;

  http.expectOne(url).flush({
    id: idProducto,
    nombre: 'Teclado mecánico',
    descripcion: 'Teclado compacto',
    precio: 79.9,
    descuento: 5,
    descuentoPremium: 10,
    imagen: '/api/imagenes/productos/antigua.png',
    categorias: ['Informática'],
    idsCategorias: [idCategoria],
    stock: 7,
    disponible: true,
    soloPremium: true,
    fechaCreacion: '2026-10-22T12:00:00Z',
  });

  http.expectOne(`${url}/imagen`).flush(
    { mensaje: 'La imagen no es válida' },
    { status: 400, statusText: 'Bad Request' }
  );

  harness.detectChanges();

  expect(elemento.textContent).toContain(
    'Los datos se han guardado, pero no se pudo actualizar la imagen.'
  );

  expect(elemento.textContent).toContain(
    'La imagen no es válida'
  );
});

  it('rechaza un ejecutable renombrado como imagen y conserva la actual', async () => {
    const harness = await abrirFormulario();
    const elemento = harness.routeNativeElement as HTMLElement;

    const entrada = elemento.querySelector<HTMLInputElement>('input[type="file"]')!;

    Object.defineProperty(entrada, 'files', {
      configurable: true,
      value: [
        new File([new Uint8Array([0x4d, 0x5a, 0x90, 0x00])], 'programa.png', { type: 'image/png' }),
      ],
    });

    entrada.dispatchEvent(new Event('change', { bubbles: true }));

    await vi.waitFor(() => {
      harness.detectChanges();
      expect(elemento.textContent).toContain('El archivo no es una imagen JPG o PNG válida.');
    });

    expect(elemento.textContent).not.toContain('Nueva imagen seleccionada');

    elemento.querySelector<HTMLFormElement>('form')!
      .dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
    harness.detectChanges();

    TestBed.inject(HttpTestingController)
      .expectNone(`https://localhost:8081/api/productos/mis-productos/${idProducto}`);
  });

  it('explica el límite de 2 MB cuando el servidor responde 413 al subir la imagen', async () => {
    const harness = await abrirFormulario();
    const elemento = harness.routeNativeElement as HTMLElement;
    const http = TestBed.inject(HttpTestingController);

    const entrada = elemento.querySelector<HTMLInputElement>('input[type="file"]')!;

    Object.defineProperty(entrada, 'files', {
      configurable: true,
      value: [new File([new Uint8Array(CABECERA_PNG)], 'nueva.png', { type: 'image/png' })],
    });

    entrada.dispatchEvent(new Event('change', { bubbles: true }));

    await vi.waitFor(() => {
      harness.detectChanges();
      expect(elemento.textContent).toContain('Nueva imagen seleccionada: nueva.png');
    });

    elemento.querySelector<HTMLFormElement>('form')!
      .dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));

    const url = `https://localhost:8081/api/productos/mis-productos/${idProducto}`;

    http.expectOne(url).flush({
      id: idProducto,
      nombre: 'Teclado mecánico',
      descripcion: 'Teclado compacto',
      precio: 79.9,
      descuento: 5,
      descuentoPremium: 10,
      imagen: '/api/imagenes/productos/antigua.png',
      categorias: ['Informática'],
      idsCategorias: [idCategoria],
      stock: 7,
      disponible: true,
      soloPremium: true,
      fechaCreacion: '2026-10-22T12:00:00Z',
    });

    http.expectOne(`${url}/imagen`).flush(null, { status: 413, statusText: 'Payload Too Large' });
    harness.detectChanges();

    expect(elemento.textContent).toContain('Los datos se han guardado, pero no se pudo actualizar la imagen.');
    expect(elemento.textContent).toContain('La imagen no puede superar los 2 MB.');
  });
});
