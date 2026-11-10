import { Component, signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { EstrellasComponent } from './estrellas.component';

@Component({
  imports: [EstrellasComponent],
  template: `
    <app-estrellas
      [valor]="valor()"
      [editable]="editable()"
      (seleccionar)="elegida.set($event)"
    />
  `,
})
class AnfitrionComponent {
  readonly valor = signal<number | null>(null);
  readonly editable = signal(false);
  readonly elegida = signal<number | null>(null);
}

describe('EstrellasComponent (HU-19)', () => {
  let fixture: ComponentFixture<AnfitrionComponent>;
  let elemento: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({ imports: [AnfitrionComponent] }).compileComponents();
    fixture = TestBed.createComponent(AnfitrionComponent);
    elemento = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  });

  const rellenos = () =>
    Array.from(elemento.querySelectorAll<HTMLElement>('.estrella-relleno')).map((e) => e.style.width);

  // La etiqueta accesible va como texto oculto (.solo-lectores) dentro del contenedor de estrellas.
  const etiquetaAccesible = () =>
    elemento.querySelector('.estrellas .solo-lectores')?.textContent?.trim();

  // En modo editable, cada estrella es un <input type="radio" class="estrella-input">.
  const opciones = () =>
    elemento.querySelectorAll<HTMLInputElement>('input.estrella-input');

  it('en lectura rellena las estrellas completas y la parte proporcional de la última', () => {
    fixture.componentInstance.valor.set(3.5);
    fixture.detectChanges();

    expect(rellenos()).toEqual(['100%', '100%', '100%', '50%', '0%']);
    expect(etiquetaAccesible()).toBe('3.5 de 5 estrellas');
  });

  it('sin valoraciones deja todas las estrellas vacías y lo dice a los lectores de pantalla', () => {
    expect(rellenos()).toEqual(['0%', '0%', '0%', '0%', '0%']);
    expect(etiquetaAccesible()).toBe('Sin valoraciones');
  });

  it('en modo editable ofrece cinco opciones y emite la estrella elegida', () => {
    fixture.componentInstance.editable.set(true);
    fixture.detectChanges();

    const radios = opciones();
    expect(radios.length).toBe(5);
    radios[3].click();

    expect(fixture.componentInstance.elegida()).toBe(4);
  });

  it('marca como seleccionada la opción actual y rellena hasta ella', () => {
    fixture.componentInstance.editable.set(true);
    fixture.componentInstance.valor.set(2);
    fixture.detectChanges();

    const radios = opciones();
    expect(radios[1].checked).toBe(true);
    expect(radios[2].checked).toBe(false);
    expect(rellenos()).toEqual(['100%', '100%', '0%', '0%', '0%']);
  });
});
