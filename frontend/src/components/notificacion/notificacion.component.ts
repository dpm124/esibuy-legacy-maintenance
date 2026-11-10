import { Component, inject } from '@angular/core';

import { NotificacionService, TipoNotificacion } from '../../services/comunes/notificacion.service';

@Component({
  selector: 'app-notificacion',
  templateUrl: './notificacion.component.html',
  styleUrl: './notificacion.component.scss',
})
export class NotificacionComponent {
  protected readonly notificacionService = inject(NotificacionService);

  protected icono(tipo: TipoNotificacion): string {
    if (tipo === 'error') {
      return 'error';
    }

    return tipo === 'info' ? 'info' : 'check_circle';
  }
}
