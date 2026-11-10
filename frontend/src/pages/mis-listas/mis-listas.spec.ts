import { registerLocaleData } from '@angular/common';
import localeEs from '@angular/common/locales/es';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { URL_API } from '../../services/comunes/api.config';
import { NotificacionService } from '../../services/comunes/notificacion.service';
import { ProductoDetalle } from '../../services/tienda/producto';
import { CestaService } from '../../services/tienda/cesta.service';
import { ListaProductos } from '../../types/lista-productos';
import { MisListas } from './mis-listas';

const URL_LISTAS = `${URL_API}/listas`;
const URL_DETALLE = `${URL_API}/productos/catalogo/producto-1`;
const URL_VALORACION = `${URL_DETALLE}/valoracion`;

const LISTA: ListaProductos = {
  id: 'lista-1',
  usuarioId: 'usuario-1',
  nombre: 'Favoritos',
  esFavoritos: true,
  productosId: ['producto-1'],
};

const PRODUCTO: ProductoDetalle = {
  id: 'producto-1',
  nombre: 'Producto de prueba',
  descripcion: 'Descripción de prueba',
  precio: 10,
  imagen: 'producto.jpg',
  categorias: ['Hogar'],
  pocoStock: true,
  requierePremium: false,
};

// HU-30: listas sin productos para que no se consulte el catálogo
const FAVORITOS_VACIA: ListaProductos = { ...LISTA, productosId: [] };
const PERSONALIZADA: ListaProductos = {
  id: 'lista-2',
  usuarioId: 'usuario-1',
  nombre: 'Mis juegos',
  esFavoritos: false,
  productosId: [],
};

describe('MisListas', () => {
  let fixture: ComponentFixture<MisListas>;
  let elemento: HTMLElement;
  let http: HttpTestingController;

  beforeEach(async () => {
    registerLocaleData(localeEs);
    await TestBed.configureTestingModule({
      imports: [MisListas],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    }).compileComponents();

    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(MisListas);
    elemento = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  afterEach(() => http.verify());

  function abrirLista(): void {
    http.expectOne(URL_LISTAS).flush([LISTA]);
    fixture.detectChanges();
    (elemento.querySelector('.list-card-main') as HTMLButtonElement).click();
    fixture.detectChanges();
  }

  function cargarProducto(producto: ProductoDetalle = PRODUCTO): void {
    http.expectOne(URL_DETALLE).flush(producto);
    http.expectOne(URL_VALORACION).flush({
      media: 4.5, numeroValoraciones: 2, puedeValorar: false, miPuntuacion: null, motivo: null,
    });
    fixture.detectChanges();
  }

  it('muestra el enlace para volver al catálogo', () => {
    http.expectOne(URL_LISTAS).flush([]);
    fixture.detectChanges();
    const enlace = elemento.querySelector<HTMLAnchorElement>('app-enlace-volver a');
    expect(enlace?.getAttribute('href')).toBe('/catalogo');
  });

  it('muestra la ficha resumida y enlaza al detalle del catálogo', () => {
    abrirLista();
    expect(elemento.textContent).toContain('Cargando producto');
    cargarProducto();

    expect(elemento.querySelector('.saved-product-info h3')?.textContent).toContain(PRODUCTO.nombre);
    expect(elemento.textContent).toContain('Descripción de prueba');
    expect(elemento.textContent).toContain('Hogar');
    expect(elemento.textContent).toContain('10,00');
    expect(elemento.textContent).toContain('¡Poco stock!');
    expect(elemento.textContent).toContain('4,5 de 5');
    expect(elemento.textContent).toContain('2 valoraciones');
    expect(elemento.querySelector<HTMLAnchorElement>('.saved-product-actions a')?.getAttribute('href'))
      .toBe('/catalogo/detalle-producto/producto-1');
  });

  it('permite reintentar la valoración sin ocultar el producto', () => {
    abrirLista();
    http.expectOne(URL_DETALLE).flush({ ...PRODUCTO, imagen: null });
    http.expectOne(URL_VALORACION).flush({}, { status: 500, statusText: 'Error' });
    fixture.detectChanges();
    expect(elemento.textContent).toContain(PRODUCTO.nombre);
    expect(elemento.textContent).toContain('No se pudieron cargar las valoraciones');
    (elemento.querySelector('.saved-product-info button') as HTMLButtonElement).click();
    http.expectOne(URL_VALORACION).flush({
      media: null, numeroValoraciones: 0, puedeValorar: false, miPuntuacion: null, motivo: null,
    });
    fixture.detectChanges();
    expect(elemento.textContent).toContain('Todavía no hay valoraciones');
  });

  it('resuelve cada producto de la lista independientemente', () => {
    http.expectOne(URL_LISTAS).flush([{ ...LISTA, productosId: ['producto-1', 'producto-2'] }]);
    fixture.detectChanges();
    (elemento.querySelector('.list-card-main') as HTMLButtonElement).click();
    fixture.detectChanges();
    http.expectOne(`${URL_API}/productos/catalogo/producto-2`)
      .flush({}, { status: 404, statusText: 'Not Found' });
    cargarProducto();
    expect(elemento.querySelectorAll('.saved-product').length).toBe(2);
    expect(elemento.textContent).toContain(PRODUCTO.nombre);
    expect(elemento.textContent).toContain('producto-2');
  });

  it('permite quitar un producto que ya no está disponible', () => {
    abrirLista();
    http.expectOne(URL_DETALLE).flush({}, { status: 404, statusText: 'Not Found' });
    fixture.detectChanges();
    expect(elemento.textContent).toContain('Este producto ya no está disponible');
    expect(elemento.textContent).toContain('producto-1');
    (elemento.querySelector('.remove-button') as HTMLButtonElement).click();
    http.expectOne(`${URL_LISTAS}/lista-1/productos/producto-1`).flush(FAVORITOS_VACIA);
    fixture.detectChanges();
    expect(elemento.textContent).toContain('Esta lista está vacía');
  });

  it('permite reintentar un error de carga', () => {
    abrirLista();
    http.expectOne(URL_DETALLE).flush({}, { status: 500, statusText: 'Error' });
    fixture.detectChanges();
    expect(elemento.textContent).toContain('No se pudo cargar el producto');
    (elemento.querySelector('.saved-product .secondary-button') as HTMLButtonElement).click();
    cargarProducto();
    expect(elemento.textContent).toContain(PRODUCTO.nombre);
  });

  it('añade una unidad a la cesta y actualiza el contador', () => {
    abrirLista();
    cargarProducto();
    const boton = elemento.querySelector<HTMLButtonElement>('.saved-product-actions button')!;
    boton.click();
    fixture.detectChanges();
    expect(boton.disabled).toBe(true);
    const peticion = http.expectOne(`${URL_API}/cesta/lineas`);
    expect(peticion.request.body).toEqual({ productoId: 'producto-1', cantidad: 1 });
    peticion.flush({ tiendas: [], numeroArticulos: 1 });
    fixture.detectChanges();
    expect(boton.disabled).toBe(false);
    expect(TestBed.inject(CestaService).numeroArticulos()).toBe(1);
    expect(TestBed.inject(NotificacionService).notificacion()?.mensaje).toContain('se ha añadido a tu cesta');
  });

  it('informa del error de stock y permite reintentar', () => {
    abrirLista();
    cargarProducto();
    const boton = elemento.querySelector<HTMLButtonElement>('.saved-product-actions button')!;
    boton.click();
    http.expectOne(`${URL_API}/cesta/lineas`).flush({}, { status: 409, statusText: 'Conflict' });
    fixture.detectChanges();
    expect(boton.disabled).toBe(false);
    expect(TestBed.inject(NotificacionService).notificacion()?.mensaje).toContain('No hay stock suficiente');
  });

  it('no permite añadir productos reservados a Premium', () => {
    abrirLista();
    cargarProducto({ ...PRODUCTO, requierePremium: true });
    expect(elemento.textContent).toContain('Exclusivo para clientes Premium');
    expect(elemento.querySelector('.saved-product-actions button')).toBeNull();
    expect(elemento.querySelector('.saved-product-actions a')).not.toBeNull();
    http.expectNone(`${URL_API}/cesta/lineas`);
  });

  describe('HU-30 · eliminar lista personalizada', () => {
    function cargarListas(): void {
      http.expectOne(URL_LISTAS).flush([FAVORITOS_VACIA, PERSONALIZADA]);
      fixture.detectChanges();
    }

    function pulsarEliminarDeLaSegundaLista(): void {
      const botones = elemento.querySelectorAll<HTMLButtonElement>('.delete-list-button');
      botones[0].click();
      fixture.detectChanges();
    }

    it('solo muestra el botón de eliminar en las listas personalizadas', () => {
      cargarListas();

      const tarjetas = elemento.querySelectorAll('.list-card');
      expect(tarjetas[0].querySelector('.delete-list-button')).toBeNull();
      expect(tarjetas[1].querySelector('.delete-list-button')).not.toBeNull();
    });

    it('pide confirmación antes de eliminar', () => {
      cargarListas();
      pulsarEliminarDeLaSegundaLista();

      const dialogo = elemento.querySelector('app-dialogo-confirmacion');
      expect(dialogo).not.toBeNull();
      expect(dialogo?.textContent).toContain('Mis juegos');
      http.expectNone(`${URL_LISTAS}/lista-2`);
    });

    it('al cancelar no elimina la lista', () => {
      cargarListas();
      pulsarEliminarDeLaSegundaLista();

      (elemento.querySelector('app-dialogo-confirmacion .secondary-button') as HTMLButtonElement).click();
      fixture.detectChanges();

      expect(elemento.querySelector('app-dialogo-confirmacion')).toBeNull();
      expect(elemento.textContent).toContain('Mis juegos');
      http.expectNone(`${URL_LISTAS}/lista-2`);
    });

    it('al confirmar elimina la lista y lo notifica', () => {
      const notificaciones = TestBed.inject(NotificacionService);
      cargarListas();
      pulsarEliminarDeLaSegundaLista();

      (elemento.querySelector('app-dialogo-confirmacion .boton-confirmar') as HTMLButtonElement).click();
      const peticion = http.expectOne(`${URL_LISTAS}/lista-2`);
      expect(peticion.request.method).toBe('DELETE');
      peticion.flush(null, { status: 204, statusText: 'No Content' });
      fixture.detectChanges();

      expect(elemento.querySelector('app-dialogo-confirmacion')).toBeNull();
      expect(elemento.querySelectorAll('.list-card').length).toBe(1);
      expect(notificaciones.notificacion()?.tipo).toBe('exito');
      expect(notificaciones.notificacion()?.mensaje).toContain('Se ha eliminado la lista «Mis juegos»');
    });

    it('si el servidor rechaza la eliminación, mantiene la lista y avisa del error', () => {
      const notificaciones = TestBed.inject(NotificacionService);
      cargarListas();
      pulsarEliminarDeLaSegundaLista();

      (elemento.querySelector('app-dialogo-confirmacion .boton-confirmar') as HTMLButtonElement).click();
      http.expectOne(`${URL_LISTAS}/lista-2`).flush(
        { estado: 409, mensaje: 'La lista de Favoritos no se puede eliminar.' },
        { status: 409, statusText: 'Conflict' },
      );
      fixture.detectChanges();

      expect(elemento.querySelectorAll('.list-card').length).toBe(2);
      expect(notificaciones.notificacion()?.tipo).toBe('error');
    });
  });

  describe('Cambiar nombre de una lista', () => {
    const OTRA: ListaProductos = { ...PERSONALIZADA, id: 'lista-3', nombre: 'Regalos' };

    function abrirVentana(): HTMLInputElement {
      http.expectOne(URL_LISTAS).flush([FAVORITOS_VACIA, PERSONALIZADA, OTRA]);
      fixture.detectChanges();
      (elemento.querySelector('.rename-button') as HTMLButtonElement).click();
      fixture.detectChanges();
      return elemento.querySelector('#rename-list-name') as HTMLInputElement;
    }

    function escribir(campo: HTMLInputElement, valor: string): void {
      campo.value = valor;
      campo.dispatchEvent(new Event('input'));
      fixture.detectChanges();
    }

    function botonGuardar(): HTMLButtonElement {
      return elemento.querySelector('.rename-modal .primary-button') as HTMLButtonElement;
    }

    it('abre una ventana con el nombre actual en lugar del prompt del navegador', () => {
      const campo = abrirVentana();

      expect(elemento.querySelector('.rename-modal')).not.toBeNull();
      expect(campo.value).toBe('Mis juegos');
      expect(botonGuardar().disabled).toBe(true);
    });

    it('no deja guardar un nombre vacío ni repetido', () => {
      const campo = abrirVentana();

      escribir(campo, '   ');
      expect(elemento.querySelector('.rename-modal .form-error')?.textContent).toContain('Introduce un nombre');
      expect(botonGuardar().disabled).toBe(true);

      escribir(campo, 'regalos');
      expect(elemento.querySelector('.rename-modal .form-error')?.textContent).toContain('Ya tienes otra lista');
      expect(botonGuardar().disabled).toBe(true);
    });

    it('guarda el nuevo nombre sin espacios sobrantes y lo notifica', () => {
      const notificaciones = TestBed.inject(NotificacionService);
      const campo = abrirVentana();

      escribir(campo, '  Juegos de mesa  ');
      botonGuardar().click();

      const peticion = http.expectOne(`${URL_LISTAS}/lista-2`);
      expect(peticion.request.method).toBe('PUT');
      expect(peticion.request.body).toEqual({ nombre: 'Juegos de mesa' });
      peticion.flush({ ...PERSONALIZADA, nombre: 'Juegos de mesa' });
      fixture.detectChanges();

      expect(elemento.querySelector('.rename-modal')).toBeNull();
      expect(elemento.textContent).toContain('Juegos de mesa');
      expect(notificaciones.notificacion()?.mensaje).toContain('ahora se llama «Juegos de mesa»');
    });
  });
});
