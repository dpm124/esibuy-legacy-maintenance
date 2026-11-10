
import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject } from '@angular/core';
import { FormsModule, NgForm } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';

import { RecuperacionContrasenaService } from
  '../../services/identidad/recuperacion-contrasena.service';

/**
 * HU-06: formulario público de recuperación de contraseña.
 *
 * No revela si el correo introducido está registrado.
 */
@Component({
  selector: 'app-recuperar-contrasena',
  imports: [FormsModule, RouterLink],
  templateUrl: './recuperar-contrasena.page.html',
  styleUrl: '../inicio-sesion/inicio-sesion.page.scss'
})
export class RecuperarContrasenaPage {

  private readonly recuperacionService =
    inject(RecuperacionContrasenaService);

  correo = '';
  enviado = false;
  cargando = false;
  solicitudEnviada = false;
  mensajeError = '';

  /**
   * Solicita el envío de un enlace de recuperación.
   */
  solicitarRecuperacion(formulario: NgForm): void {

    this.enviado = true;
    this.mensajeError = '';

    if (this.cargando || this.solicitudEnviada) {
      return;
    }

    if (formulario.invalid) {
      formulario.control.markAllAsTouched();
      return;
    }

    this.cargando = true;

    this.recuperacionService
      .solicitarRecuperacion(this.correo.trim())
      .pipe(finalize(() => (this.cargando = false)))
      .subscribe({
        next: () => {
          this.solicitudEnviada = true;
          this.correo = '';
        },
        error: (error: unknown) => {
          this.gestionarError(error);
        }
      });
  }

  /**
   * Gestiona los errores sin revelar información
   * sobre la existencia de una cuenta.
   */
  private gestionarError(error: unknown): void {

    if (error instanceof HttpErrorResponse
        && error.status === 0) {

      this.mensajeError =
        'No se pudo conectar con ESIBuy. '
        + 'Comprueba tu conexión e inténtalo de nuevo.';

      return;
    }

    this.mensajeError =
      'No se pudo procesar la solicitud. '
      + 'Inténtalo de nuevo más tarde.';
  }
}
