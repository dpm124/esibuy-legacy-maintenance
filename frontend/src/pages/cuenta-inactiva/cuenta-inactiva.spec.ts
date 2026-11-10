import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { CuentaInactiva } from './cuenta-inactiva';

describe('CuentaInactiva', () => {
  let fixture: ComponentFixture<CuentaInactiva>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [CuentaInactiva],
      providers: [provideRouter([])],
    }).compileComponents();

    fixture = TestBed.createComponent(CuentaInactiva);
    fixture.detectChanges();
  });

  it('explica que la cuenta está pendiente de verificación y ofrece volver al inicio', () => {
    const elemento = fixture.nativeElement as HTMLElement;
    expect(elemento.querySelector('h1')?.textContent).toContain('pendiente de verificación');
    expect(elemento.querySelector('a.primary-button')?.getAttribute('href')).toBe('/');
  });
});
