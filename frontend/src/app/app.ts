import { Component, inject } from '@angular/core';
import { Router, RouterOutlet } from '@angular/router';
import { BarraNavegacionComponent } from '../components/barra-navegacion/barra-navegacion.component';
import { NotificacionComponent } from '../components/notificacion/notificacion.component';
import { SesionService } from '../services/identidad/sesion.service';

@Component({
  selector: 'app-root',
  imports: [BarraNavegacionComponent, RouterOutlet, NotificacionComponent],
  templateUrl: './app.html',
  styleUrl: './app.scss'
})
export class App {
  constructor() {
    // Si la sesión guardada ya no vale (cerrada o caducada), se borra y se vuelve a la Home
    const router = inject(Router);
    inject(SesionService).verificarSesionGuardada(() => router.navigateByUrl('/'));
  }
}
