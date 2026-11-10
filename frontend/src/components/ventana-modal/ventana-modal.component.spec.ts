import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { VentanaModalComponent } from './ventana-modal.component';

@Component({
  imports: [VentanaModalComponent],
  template: `
    @if (abierta()) {
      <app-ventana-modal titulo="Título de prueba" [cerrarAlPulsarFuera]="cerrarFuera()" (cerrar)="abierta.set(false)">
        <input id="campo" />
      </app-ventana-modal>
    }
  `,
})
class AnfitrionComponent {
  readonly abierta = signal(true);
  readonly cerrarFuera = signal(true);
}

describe('VentanaModalComponent', () => {
  let fixture: ComponentFixture<AnfitrionComponent>;
  let elemento: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [AnfitrionComponent] }).compileComponents();
    fixture = TestBed.createComponent(AnfitrionComponent);
    elemento = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  it('muestra el título y el contenido como un diálogo accesible', () => {
    const dialogo = elemento.querySelector('dialog') as HTMLElement;
    const idTitulo = dialogo.getAttribute('aria-labelledby') ?? '';
    expect(elemento.querySelector(`#${idTitulo}`)?.textContent).toContain('Título de prueba');
    expect(dialogo.querySelector('#campo')).not.toBeNull();
  });

  it('se cierra con la X', () => {
    (elemento.querySelector('.cerrar') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(elemento.querySelector('dialog')).toBeNull();
  });

  it('se cierra con la tecla Escape', () => {
    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    fixture.detectChanges();
    expect(elemento.querySelector('dialog')).toBeNull();
  });

  it('se cierra al pulsar fuera, pero no al pulsar dentro', () => {
    (elemento.querySelector('#campo') as HTMLElement).click();
    fixture.detectChanges();
    expect(elemento.querySelector('dialog')).not.toBeNull();

    (elemento.querySelector('.fondo') as HTMLElement).click();
    fixture.detectChanges();
    expect(elemento.querySelector('dialog')).toBeNull();
  });

  it('con cerrarAlPulsarFuera en false no se cierra al pulsar fuera, pero sí con la X', () => {
    fixture.componentInstance.cerrarFuera.set(false);
    fixture.detectChanges();

    (elemento.querySelector('.fondo') as HTMLElement).click();
    fixture.detectChanges();
    expect(elemento.querySelector('dialog')).not.toBeNull();

    (elemento.querySelector('.cerrar') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(elemento.querySelector('dialog')).toBeNull();
  });
});
