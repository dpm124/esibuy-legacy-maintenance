import { TestBed } from '@angular/core/testing';

import { NotificacionService } from './notificacion.service';

describe('NotificacionService', () => {
  let servicio: NotificacionService;

  beforeEach(() => {
    TestBed.configureTestingModule({});
    servicio = TestBed.inject(NotificacionService);
  });

  afterEach(() => servicio.ocultar());

  it('muestra una notificación de éxito por defecto', () => {
    servicio.mostrar('Producto añadido');

    expect(servicio.notificacion()?.mensaje).toBe('Producto añadido');
    expect(servicio.notificacion()?.tipo).toBe('exito');
  });

  it('permite mostrar errores y cerrar la notificación', () => {
    servicio.mostrar('No se pudo guardar', 'error');

    expect(servicio.notificacion()?.tipo).toBe('error');

    servicio.ocultar();
    expect(servicio.notificacion()).toBeNull();
  });

  it('reemplaza la notificación anterior', () => {
    servicio.mostrar('Primera');
    servicio.mostrar('Segunda', 'info');

    expect(servicio.notificacion()?.mensaje).toBe('Segunda');
    expect(servicio.notificacion()?.tipo).toBe('info');
  });
});
