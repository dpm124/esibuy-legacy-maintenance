/*
 * Menú de la cuenta de la cabecera (como el de Gmail): botón con la inicial, el nombre y el rol que abre un
 * desplegable con "Gestionar mi perfil" (solo clientes) y "Cerrar sesión".
 * El cierre de sesión en sí (confirmación, token, aviso) se prueba en barra-navegacion.component.spec.ts.
 */
import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { UsuarioSesion } from '../../types/usuario';
import { MenuCuentaComponent } from './menu-cuenta.component';

// Angular exige que cada ruta tenga un componente: para la prueba basta una página vacía
@Component({ template: '' })
class PaginaVacia {}

const LAURA: UsuarioSesion = { email: 'laura.cliente@esibuy.com', nombre: 'Laura', rol: 'CLIENTE' };
const ANA_ADMIN: UsuarioSesion = { email: 'ana.admin@esibuy.com', nombre: 'Ana', rol: 'ADMIN' };
const MARTA_VENDEDORA: UsuarioSesion = { email: 'marta.vendedora@esibuy.com', nombre: 'Marta', rol: 'VENDEDOR' };

describe('MenuCuentaComponent', () => {
  let fixture: ComponentFixture<MenuCuentaComponent>;
  let elemento: HTMLElement;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [MenuCuentaComponent],
      providers: [provideRouter([
        { path: 'perfil', component: PaginaVacia },
        { path: 'vendedor/valoraciones', component: PaginaVacia },
      ])],
    }).compileComponents();
  });

  function crear(usuario: UsuarioSesion): void {
    fixture = TestBed.createComponent(MenuCuentaComponent);
    fixture.componentRef.setInput('usuario', usuario);
    elemento = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  }

  function pulsar(selector: string): void {
    (elemento.querySelector(selector) as HTMLElement).click();
    fixture.detectChanges();
  }

  const boton = () => elemento.querySelector('.boton-cuenta') as HTMLButtonElement;
  const panel = () => elemento.querySelector('.panel-cuenta');

  it('enseña la inicial, el nombre y el rol, con el desplegable cerrado', () => {
    crear(LAURA);

    expect(elemento.querySelector('.inicial')?.textContent?.trim()).toBe('L');
    expect(elemento.querySelector('.datos-usuario')?.textContent).toContain('Laura');
    expect(elemento.querySelector('.rol')?.textContent).toContain('Cliente');
    expect(boton().getAttribute('aria-expanded')).toBe('false');
    expect(boton().getAttribute('aria-label')).toBe('Menú de la cuenta de Laura (Cliente)');
    expect(panel()).toBeNull();
  });

  it('al pulsarlo, a un cliente le enseña su correo, "Gestionar mi perfil" y "Cerrar sesión"', () => {
    crear(LAURA);

    pulsar('.boton-cuenta');

    expect(boton().getAttribute('aria-expanded')).toBe('true');
    expect(elemento.querySelector('.panel-correo')?.textContent).toBe('laura.cliente@esibuy.com');
    expect(elemento.querySelector('.opcion-perfil')?.getAttribute('href')).toBe('/perfil');
    expect(elemento.querySelector('.opcion-perfil')?.textContent).toContain('Gestionar mi perfil');
    expect(elemento.querySelector('.opcion-cerrar-sesion')?.textContent).toContain('Cerrar sesión');
  });

  it('a un administrador (o un vendedor) solo le ofrece "Cerrar sesión": el perfil es de los clientes', () => {
    crear(ANA_ADMIN);

    pulsar('.boton-cuenta');

    expect(elemento.querySelector('.panel-rol')?.textContent).toContain('Administrador');
    expect(elemento.querySelector('.opcion-perfil')).toBeNull();
    expect(elemento.querySelector('.opcion-cerrar-sesion')).not.toBeNull();
  });

  it('a un vendedor le ofrece el acceso a sus valoraciones (PBI 286)', () => {
    crear(MARTA_VENDEDORA);

    pulsar('.boton-cuenta');

    expect(elemento.querySelector('.opcion-valoraciones')?.getAttribute('href')).toBe('/vendedor/valoraciones');
    expect(elemento.querySelector('.opcion-valoraciones')?.textContent).toContain('Valoraciones');
  });

  it('se cierra al volver a pulsar el botón y al pulsar fuera del menú', () => {
    crear(LAURA);
    pulsar('.boton-cuenta');

    pulsar('.boton-cuenta');
    expect(panel()).toBeNull();

    pulsar('.boton-cuenta');
    document.body.click();
    fixture.detectChanges();
    expect(panel()).toBeNull();
  });

  it('un clic dentro del desplegable (en los datos del usuario) no lo cierra', () => {
    crear(LAURA);
    pulsar('.boton-cuenta');

    pulsar('.panel-identidad');

    expect(panel()).not.toBeNull();
  });

  it('Escape lo cierra y devuelve el foco al botón de la cuenta', () => {
    crear(LAURA);
    pulsar('.boton-cuenta');

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    fixture.detectChanges();

    expect(panel()).toBeNull();
    expect(document.activeElement).toBe(boton());
  });

  it('"Cerrar sesión" cierra el desplegable y avisa a la cabecera (que pide confirmación)', () => {
    crear(LAURA);
    let avisos = 0;
    fixture.componentInstance.cerrarSesion.subscribe(() => avisos++);
    pulsar('.boton-cuenta');

    pulsar('.opcion-cerrar-sesion');

    expect(avisos).toBe(1);
    expect(panel()).toBeNull();
  });

  it('"Gestionar mi perfil" cierra el desplegable', async () => {
    crear(LAURA);
    pulsar('.boton-cuenta');

    pulsar('.opcion-perfil');
    await fixture.whenStable();
    fixture.detectChanges();

    expect(panel()).toBeNull();
  });
});
