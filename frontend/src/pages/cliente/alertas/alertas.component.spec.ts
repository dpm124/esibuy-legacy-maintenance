/*
 * HDU 292: página "Mis alertas" (/perfil/alertas). El cliente ve los productos nuevos publicados en sus categorías
 * favoritas, con las pendientes destacadas, y puede abrir el producto o marcar la alerta como leída.
 */
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { URL_ALERTAS } from '../../../services/tienda/alerta.service';
import { AlertaProductoNuevo } from '../../../types/alerta';
import { AlertasComponent } from './alertas.component';

// Angular exige que cada ruta tenga un componente (si no, NG04014): para la prueba basta una página vacía
@Component({ template: '' })
class PaginaVacia {}

const ALERTAS: AlertaProductoNuevo[] = [
  {
    id: 'a1',
    productoId: 'p1',
    nombreProducto: 'Auriculares Bluetooth',
    categoria: 'Informática',
    fecha: '2026-11-18T12:00:00Z',
    leida: false,
  },
  {
    id: 'a2',
    productoId: 'p2',
    nombreProducto: 'Teclado mecánico',
    categoria: 'Audio',
    fecha: '2026-11-17T12:00:00Z',
    leida: true,
  },
];

describe('AlertasComponent (HDU 292)', () => {
  let fixture: ComponentFixture<AlertasComponent>;
  let http: HttpTestingController;
  let elemento: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AlertasComponent],
      providers: [
        provideRouter([{ path: 'catalogo/detalle-producto/:id', component: PaginaVacia }]),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    }).compileComponents();

    fixture = TestBed.createComponent(AlertasComponent);
    http = TestBed.inject(HttpTestingController);
    elemento = fixture.nativeElement as HTMLElement;
  });

  afterEach(() => http.verify());

  /** Abre la página y contesta a su petición de alertas con las indicadas. */
  function cargar(alertas: AlertaProductoNuevo[]): void {
    fixture.detectChanges();
    http.expectOne(URL_ALERTAS).flush(alertas);
    fixture.detectChanges();
  }

  function pulsar(selector: string): void {
    (elemento.querySelector(selector) as HTMLElement).click();
    fixture.detectChanges();
  }

  const texto = (selector: string): string => elemento.querySelector(selector)?.textContent?.replace(/\s+/g, ' ').trim() ?? '';

  it('mientras llegan las alertas enseña huecos de carga y un texto para lectores de pantalla', () => {
    fixture.detectChanges();

    const peticion = http.expectOne(URL_ALERTAS);
    expect(peticion.request.method).toBe('GET');
    expect(elemento.querySelectorAll('.tarjeta-cargando').length).toBe(3);
    expect(texto('.visually-hidden')).toBe('Cargando tus alertas…');
    peticion.flush([]);
  });

  it('muestra una tarjeta por alerta con su categoría, el nombre del producto y la fecha', () => {
    cargar(ALERTAS);

    const tarjetas = elemento.querySelectorAll('.tarjeta-alerta');
    expect(tarjetas.length).toBe(2);
    expect(tarjetas[0].textContent).toContain('Producto nuevo en Informática');
    expect(tarjetas[0].querySelector('.enlace-producto')?.textContent).toContain('Auriculares Bluetooth');
    expect(tarjetas[0].querySelector('.fecha-alerta')?.textContent).toContain('18/11/2026');
    expect(tarjetas[1].textContent).toContain('Producto nuevo en Audio');
  });

  it('el nombre del producto lleva a su detalle en el catálogo', () => {
    cargar(ALERTAS);

    expect(elemento.querySelector('.enlace-producto')?.getAttribute('href')).toBe('/catalogo/detalle-producto/p1');
  });

  it('las alertas sin leer llevan la insignia "Nueva" y el botón "Marcar como leída"; las leídas no', () => {
    cargar(ALERTAS);

    const [pendiente, leida] = Array.from(elemento.querySelectorAll('.tarjeta-alerta'));
    expect(pendiente.classList).toContain('alerta-pendiente');
    expect(pendiente.querySelector('.insignia-nueva')?.textContent).toContain('Nueva');
    expect(pendiente.querySelector('.accion-alerta')?.textContent).toContain('Marcar como leída');
    expect(leida.classList).not.toContain('alerta-pendiente');
    expect(leida.querySelector('.insignia-nueva')).toBeNull();
    expect(leida.querySelector('.accion-alerta')).toBeNull();
  });

  it('el contador dice cuántas alertas hay y cuántas están sin leer', () => {
    cargar(ALERTAS);

    expect(texto('.result-count')).toBe('2 alertas, 1 sin leer');
  });

  it('"Marcar como leída" envía el PUT y, al confirmarlo el servidor, la alerta deja de estar pendiente', () => {
    cargar(ALERTAS);

    pulsar('.accion-alerta');

    const peticion = http.expectOne(`${URL_ALERTAS}/a1/leida`);
    expect(peticion.request.method).toBe('PUT');
    peticion.flush(null, { status: 204, statusText: 'No Content' });
    fixture.detectChanges();
    expect(elemento.querySelector('.insignia-nueva')).toBeNull();
    expect(elemento.querySelector('.accion-alerta')).toBeNull();
    expect(texto('.result-count')).toBe('2 alertas, 0 sin leer');
  });

  it('si no se puede marcar como leída, avisa y la alerta sigue pendiente', () => {
    cargar(ALERTAS);

    pulsar('.accion-alerta');
    http.expectOne(`${URL_ALERTAS}/a1/leida`).flush('no existe', { status: 404, statusText: 'Not Found' });
    fixture.detectChanges();

    expect(texto('.aviso-error')).toContain('No se ha podido marcar la alerta como leída');
    expect(elemento.querySelector('.insignia-nueva')).not.toBeNull();

    pulsar('.cerrar-aviso');
    expect(elemento.querySelector('.aviso-error')).toBeNull();
  });

  it('al abrir el producto de una alerta pendiente se marca como leída', async () => {
    cargar(ALERTAS);

    pulsar('.tarjeta-alerta .enlace-producto');
    await fixture.whenStable();

    const peticion = http.expectOne(`${URL_ALERTAS}/a1/leida`);
    expect(peticion.request.method).toBe('PUT');
    peticion.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('al abrir el producto de una alerta ya leída no se envía nada', async () => {
    cargar(ALERTAS);

    (elemento.querySelectorAll('.tarjeta-alerta')[1].querySelector('.enlace-producto') as HTMLElement).click();
    await fixture.whenStable();

    http.expectNone(`${URL_ALERTAS}/a2/leida`);
  });

  it('sin alertas explica cómo recibirlas y enlaza con el perfil para elegir categorías favoritas', () => {
    cargar([]);

    expect(texto('#titulo-vacio')).toBe('Todavía no tienes alertas');
    expect(elemento.querySelector('.enlace-categorias')?.getAttribute('href')).toBe('/perfil');
    expect(elemento.querySelector('.result-count')).toBeNull();
  });

  it('si falla la carga enseña el error y "Reintentar" vuelve a pedir las alertas', () => {
    fixture.detectChanges();
    http.expectOne(URL_ALERTAS).flush('error', { status: 500, statusText: 'Internal Server Error' });
    fixture.detectChanges();

    expect(texto('[role="alert"]')).toBe('No se han podido cargar tus alertas. Inténtalo de nuevo.');

    pulsar('.boton-reintentar');
    http.expectOne(URL_ALERTAS).flush(ALERTAS);
    fixture.detectChanges();

    expect(elemento.querySelectorAll('.tarjeta-alerta').length).toBe(2);
    expect(elemento.querySelector('[role="alert"]')).toBeNull();
  });

  it('sin permisos (403) no se ofrece "Reintentar"', () => {
    fixture.detectChanges();
    http.expectOne(URL_ALERTAS).flush('prohibido', { status: 403, statusText: 'Forbidden' });
    fixture.detectChanges();

    expect(texto('[role="alert"]')).toBe('Solo los clientes pueden consultar sus alertas.');
    expect(elemento.querySelector('.boton-reintentar')).toBeNull();
  });

  it('si no hay conexión con el servidor lo dice', () => {
    fixture.detectChanges();
    http.expectOne(URL_ALERTAS).error(new ProgressEvent('error'));
    fixture.detectChanges();

    expect(texto('[role="alert"]')).toBe('No se ha podido conectar con el servidor. Inténtalo de nuevo más tarde.');
  });
});
