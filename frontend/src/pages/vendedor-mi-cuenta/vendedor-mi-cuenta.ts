
import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { Router } from '@angular/router';

import { DialogoConfirmacionComponent } from '../../components/dialogo-confirmacion/dialogo-confirmacion.component';
import { EnlaceVolverComponent } from '../../components/enlace-volver/enlace-volver.component';
import { BajaVendedorService } from '../../services/identidad/baja-vendedor.service';
import { SesionService } from '../../services/identidad/sesion.service';

type FaseBaja = 'ninguna' | 'primer-aviso' | 'segundo-aviso';

@Component({
  selector: 'app-vendedor-mi-cuenta',
  imports: [DialogoConfirmacionComponent, EnlaceVolverComponent],
  templateUrl: './vendedor-mi-cuenta.html',
  styleUrl: './vendedor-mi-cuenta.scss',
})
export class VendedorMiCuenta {
  private readonly bajaService = inject(BajaVendedorService);
  private readonly sesionService = inject(SesionService);
  private readonly router = inject(Router);

  protected readonly fase = signal<FaseBaja>('ninguna');
  protected readonly procesando = signal(false);
  protected readonly mensajeError = signal('');

  protected solicitarBaja(): void {
    this.mensajeError.set('');
    this.fase.set('primer-aviso');
  }

  protected continuarBaja(): void {
    this.fase.set('segundo-aviso');
  }

  protected cancelarBaja(): void {
    this.fase.set('ninguna');
  }

  protected confirmarBaja(): void {
    if (this.procesando() || this.fase() !== 'segundo-aviso') {
      return;
    }

    this.fase.set('ninguna');
    this.procesando.set(true);
    this.mensajeError.set('');

    this.bajaService.darDeBaja().subscribe({
      next: () => {
        // El backend ya ha eliminado la cuenta y revocado sus sesiones.
        this.sesionService.olvidarSesion();
        void this.router.navigateByUrl('/');
      },
      error: (error: HttpErrorResponse) => {
        this.procesando.set(false);

        if (error.status === 409) {
          this.mensajeError.set(
            'No puedes eliminar tu cuenta mientras tengas ' +
            'pedidos pendientes de gestionar.'
          );
        } else if (error.status === 401) {
          this.sesionService.olvidarSesion();
          void this.router.navigateByUrl('/iniciar-sesion');
        } else {
          this.mensajeError.set(
            'No se ha podido eliminar la cuenta. Inténtalo de nuevo.'
          );
        }
      },
    });
  }
}

