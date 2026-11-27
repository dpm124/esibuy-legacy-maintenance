import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { URL_CATEGORIAS } from '../../services/tienda/categoria.service';
import { CrearProducto } from './crear-producto';

describe('CrearProducto', () => {
  let fixture: ComponentFixture<CrearProducto>;
  let peticiones: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CrearProducto],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()]
    }).compileComponents();

    fixture = TestBed.createComponent(CrearProducto);
    peticiones = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    peticiones.expectOne(`${URL_CATEGORIAS}/publicas`).flush([
      { id: 'abcdef0123456789abcdef01', nombre: 'Informática' }
    ]);
    fixture.detectChanges();
  });

  afterEach(() => peticiones.verify());

  /** Escribe en un campo del formulario como lo haría el vendedor (lo usan varias pruebas). */
  function rellenar(campo: string, valor: string): void {
    const control = (fixture.nativeElement as HTMLElement)
      .querySelector(`[formcontrolname="${campo}"]`) as HTMLInputElement;
    control.value = valor;
    control.dispatchEvent(new Event('input', { bubbles: true }));
    fixture.detectChanges();
  }

  /** Simula la selección de una imagen en el formulario. */
async function seleccionarImagen(): Promise<File> {
  const elemento = fixture.nativeElement as HTMLElement;
  const entrada = elemento.querySelector<HTMLInputElement>('input[type="file"]')!;

  const archivo = new File(
    [new Uint8Array([137, 80, 78, 71, 13, 10, 26, 10])],
    'producto.png',
    { type: 'image/png' }
  );

  Object.defineProperty(entrada, 'files', {
    configurable: true,
    value: [archivo],
  });

  entrada.dispatchEvent(new Event('change', { bubbles: true }));

  // La firma del archivo se comprueba de forma asíncrona: se espera a que aparezca el nombre.
  await vi.waitFor(() => {
    fixture.detectChanges();
    expect(elemento.textContent).toContain(`Archivo seleccionado: ${archivo.name}`);
  });

  return archivo;
}

  /** Lee la parte JSON de una petición multipart. */
  async function leerDatos(formData: FormData): Promise<Record<string, unknown>> {
    const parte = formData.get('datos');

    if (!(parte instanceof Blob)) {
      throw new Error('La petición no contiene los datos JSON.');
    }

    const texto = await new Promise<string>((resolve, reject) => {
      const lector = new FileReader();

      lector.onload = () => resolve(String(lector.result));
      lector.onerror = () => reject(lector.error);

      lector.readAsText(parte);
    });

    return JSON.parse(texto);
  }

  it('envía los campos requeridos y usa stock cero por defecto', async () => {
  const elemento = fixture.nativeElement as HTMLElement;

  rellenar('nombre', 'Teclado mecánico');
  rellenar('precio', '59.99');

  const categoria = elemento.querySelector('.category-option input') as HTMLInputElement;
  categoria.checked = true;
  categoria.dispatchEvent(new Event('change', { bubbles: true }));
  fixture.detectChanges();

  const archivo = await seleccionarImagen();

  const productoCreado = vi.fn();
  fixture.componentInstance.productoCreado.subscribe(productoCreado);

  (elemento.querySelector('form') as HTMLFormElement)
    .dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));

  const peticion = peticiones.expectOne('https://localhost:8081/api/productos');

  expect(peticion.request.method).toBe('POST');
  expect(peticion.request.body).toBeInstanceOf(FormData);

  const formData = peticion.request.body as FormData;

  expect((formData.get('imagen') as File).name).toBe(archivo.name);

  const datos = await leerDatos(formData);

  expect(datos).toEqual({
    nombre: 'Teclado mecánico',
    categorias: ['abcdef0123456789abcdef01'],
    descripcion: null,
    precio: 59.99,
    stock: 0,
    descuento: null,
    descuentoPremium: null,
    disponible: false,
    soloPremium: false,
  });

  peticion.flush({
    id: 'producto-1',
    nombre: 'Teclado mecánico',
    precio: 59.99,
    stock: 0,
    disponible: false,
    imagen: '/api/imagenes/productos/producto.png',
  });

  fixture.detectChanges();

  expect(productoCreado).toHaveBeenCalledOnce();
});

  it('rechaza descuentos que sumen más del 100 % y stock sobre el máximo de la base de datos', () => {
    const elemento = fixture.nativeElement as HTMLElement;
    const rellenarYSalir = (campo: string, valor: string) => {
      const control = elemento.querySelector(`[formcontrolname="${campo}"]`) as HTMLInputElement;
      control.value = valor;
      control.dispatchEvent(new Event('input', { bubbles: true }));
      control.dispatchEvent(new Event('blur'));
      fixture.detectChanges();
    };

    rellenarYSalir('descuento', '80');
    rellenarYSalir('descuentoPremium', '30');
    expect(elemento.textContent).toContain('La suma del descuento estándar y el Premium no puede superar el 100 %.');

    rellenarYSalir('stock', '2147483648');
    expect(elemento.textContent).toContain('El stock supera el máximo admitido.');
  });

  it('no envía el producto si los descuentos suman más del 100 %', async () => {
  const elemento = fixture.nativeElement as HTMLElement;

  const enviar = () => {
    (elemento.querySelector('form') as HTMLFormElement)
      .dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));

    fixture.detectChanges();
  };

  rellenar('nombre', 'Teclado mecánico');
  rellenar('precio', '59.99');

  const categoria = elemento.querySelector('.category-option input') as HTMLInputElement;
  categoria.checked = true;
  categoria.dispatchEvent(new Event('change', { bubbles: true }));
  fixture.detectChanges();

  await seleccionarImagen();

  // 60 % + 50 % = 110 %: no debe enviarse.
  rellenar('descuento', '60');
  rellenar('descuentoPremium', '50');

  enviar();

  peticiones.expectNone('https://localhost:8081/api/productos');

  // 60 % + 40 % = 100 %: sí debe enviarse.
  rellenar('descuentoPremium', '40');

  enviar();

  const peticion = peticiones.expectOne('https://localhost:8081/api/productos');

  expect(peticion.request.method).toBe('POST');
  expect(peticion.request.body).toBeInstanceOf(FormData);

  const datos = await leerDatos(peticion.request.body as FormData);

  expect(datos['descuento']).toBe(60);
  expect(datos['descuentoPremium']).toBe(40);

  peticion.flush({
    id: 'producto-1',
    nombre: 'Teclado mecánico',
    precio: 59.99,
    stock: 0,
    disponible: false,
    imagen: '/api/imagenes/productos/producto.png',
  });
});

  /** Simula que el vendedor elige un archivo cualquiera (sin esperar a que se acepte). */
  function elegirArchivo(archivo: File): HTMLInputElement {
    const entrada = (fixture.nativeElement as HTMLElement)
      .querySelector<HTMLInputElement>('input[type="file"]')!;

    Object.defineProperty(entrada, 'files', { configurable: true, value: [archivo] });
    entrada.dispatchEvent(new Event('change', { bubbles: true }));

    return entrada;
  }

  it('rechaza un ejecutable renombrado como imagen y no lo envía', async () => {
    const elemento = fixture.nativeElement as HTMLElement;

    rellenar('nombre', 'Teclado mecánico');
    rellenar('precio', '59.99');

    const categoria = elemento.querySelector('.category-option input') as HTMLInputElement;
    categoria.checked = true;
    categoria.dispatchEvent(new Event('change', { bubbles: true }));
    fixture.detectChanges();

    const ejecutable = new File(
      [new Uint8Array([0x4d, 0x5a, 0x90, 0x00, 0x03, 0x00, 0x00, 0x00])],
      'programa.png',
      { type: 'image/png' }
    );

    elegirArchivo(ejecutable);

    await vi.waitFor(() => {
      fixture.detectChanges();
      expect(elemento.textContent).toContain('El archivo no es una imagen JPG o PNG válida.');
    });

    expect(elemento.textContent).not.toContain('Archivo seleccionado');

    (elemento.querySelector('form') as HTMLFormElement)
      .dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
    fixture.detectChanges();

    peticiones.expectNone('https://localhost:8081/api/productos');
    expect(elemento.textContent).toContain('Debes seleccionar una imagen del producto.');
  });

  it('avisa si el servidor rechaza la imagen aunque pareciera válida', async () => {
    const elemento = fixture.nativeElement as HTMLElement;

    rellenar('nombre', 'Teclado mecánico');
    rellenar('precio', '59.99');

    const categoria = elemento.querySelector('.category-option input') as HTMLInputElement;
    categoria.checked = true;
    categoria.dispatchEvent(new Event('change', { bubbles: true }));
    fixture.detectChanges();

    await seleccionarImagen();

    (elemento.querySelector('form') as HTMLFormElement)
      .dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));

    peticiones.expectOne('https://localhost:8081/api/productos').flush(
      { codigo: 'IMAGEN_INVALIDA', mensaje: 'El archivo no es una imagen JPG o PNG válida' },
      { status: 400, statusText: 'Bad Request' }
    );
    fixture.detectChanges();

    expect(elemento.textContent).toContain('El archivo no es una imagen JPG o PNG válida');
  });

  it('explica el límite de 2 MB cuando el servidor responde 413', async () => {
    const elemento = fixture.nativeElement as HTMLElement;

    rellenar('nombre', 'Teclado mecánico');
    rellenar('precio', '59.99');

    const categoria = elemento.querySelector('.category-option input') as HTMLInputElement;
    categoria.checked = true;
    categoria.dispatchEvent(new Event('change', { bubbles: true }));
    fixture.detectChanges();

    await seleccionarImagen();

    (elemento.querySelector('form') as HTMLFormElement)
      .dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));

    peticiones.expectOne('https://localhost:8081/api/productos').flush(
      null,
      { status: 413, statusText: 'Payload Too Large' }
    );
    fixture.detectChanges();

    expect(elemento.textContent).toContain('La imagen no puede superar los 2 MB.');
  });

  it('permite introducir descuento estándar sin informar el premium', () => {
    const elemento = fixture.nativeElement as HTMLElement;
    const descuento = elemento.querySelector('[formcontrolname="descuento"]') as HTMLInputElement;
    descuento.value = '10';
    descuento.dispatchEvent(new Event('input', { bubbles: true }));
    descuento.dispatchEvent(new Event('blur'));
    fixture.detectChanges();

    expect(elemento.textContent).not.toContain('no puede superar el 100 %');
  });
});