import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { URL_API } from '../../services/comunes/api.config';
import { NotificacionService } from '../../services/comunes/notificacion.service';
import { ProductoCatalogo } from '../../services/tienda/producto';
import { ListaProductos } from '../../types/lista-productos';
import { SelectorListaComponent } from './selector-lista.component';

const URL_LISTAS = `${URL_API}/listas`;

@Component({
  imports: [SelectorListaComponent],
  template: `<app-selector-lista [producto]="producto" (cerrar)="cerrado = true" />`,
})
class AnfitrionComponent {
  readonly producto: ProductoCatalogo = {
    id: 'producto-1',
    nombre: 'Producto de prueba',
    precio: 10,
    imagen: null,
    categorias: [],
    pocoStock: false,
    requierePremium: false,
    mediaValoracion: null,
  };

  cerrado = false;
}

const FAVORITOS: ListaProductos = {
  id: 'lista-favoritos',
  usuarioId: 'usuario-1',
  nombre: 'Favoritos',
  esFavoritos: true,
  productosId: [],
};

const JUEGOS: ListaProductos = {
  id: 'lista-juegos',
  usuarioId: 'usuario-1',
  nombre: 'Juegos',
  esFavoritos: false,
  productosId: [],
};

describe('SelectorListaComponent', () => {
  let fixture: ComponentFixture<AnfitrionComponent>;
  let elemento: HTMLElement;
  let http: HttpTestingController;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AnfitrionComponent],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(AnfitrionComponent);
    elemento = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  afterEach(() => {
    http.verify();
    TestBed.inject(NotificacionService).ocultar();
  });

  it('muestra las listas del cliente', () => {
    http.expectOne(URL_LISTAS).flush([FAVORITOS, JUEGOS]);
    fixture.detectChanges();

    const listas = elemento.querySelectorAll('.lista');
    expect(listas.length).toBe(2);
    expect(listas[0].textContent).toContain('Favoritos');
    expect(listas[1].textContent).toContain('Juegos');
  });

  it('añade el producto a la lista elegida y lo deja listo para quitar', () => {
    http.expectOne(URL_LISTAS).flush([FAVORITOS, JUEGOS]);
    fixture.detectChanges();

    (elemento.querySelectorAll('.lista')[1] as HTMLButtonElement).click();

    const peticion = http.expectOne(`${URL_LISTAS}/lista-juegos/productos/producto-1`);
    expect(peticion.request.method).toBe('POST');
    peticion.flush({ ...JUEGOS, productosId: ['producto-1'] });
    fixture.detectChanges();

    const botonJuegos = elemento.querySelectorAll('.lista')[1] as HTMLButtonElement;
    expect(botonJuegos.disabled).toBe(false);
    expect(botonJuegos.textContent).toContain('Quitar');
    expect(TestBed.inject(NotificacionService).notificacion()?.mensaje).toContain(
      'se ha añadido a la lista «Juegos»',
    );
  });

  it('quita el producto de una lista en la que ya estaba', () => {
    const juegosConProducto = { ...JUEGOS, productosId: ['producto-1'] };
    http.expectOne(URL_LISTAS).flush([FAVORITOS, juegosConProducto]);
    fixture.detectChanges();

    (elemento.querySelectorAll('.lista')[1] as HTMLButtonElement).click();

    const peticion = http.expectOne(`${URL_LISTAS}/lista-juegos/productos/producto-1`);
    expect(peticion.request.method).toBe('DELETE');
    peticion.flush(JUEGOS);
    fixture.detectChanges();

    const botonJuegos = elemento.querySelectorAll('.lista')[1] as HTMLButtonElement;
    expect(botonJuegos.textContent).toContain('Añadir');
    expect(TestBed.inject(NotificacionService).notificacion()?.mensaje).toContain(
      'se ha quitado de la lista «Juegos»',
    );
  });

  it('muestra un error si no se pueden cargar las listas', () => {
    http.expectOne(URL_LISTAS).flush(null, { status: 500, statusText: 'Server Error' });
    fixture.detectChanges();

    expect(elemento.querySelector('[role="alert"]')?.textContent).toContain(
      'No se han podido cargar tus listas',
    );
  });
});
