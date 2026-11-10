
import { Location } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, OnInit } from '@angular/core';
import { FormsModule, NgForm } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { finalize } from 'rxjs';

import { RecuperacionContrasenaService } from
  '../../services/identidad/recuperacion-contrasena.service';

/**
 * HU-06: formulario público para restablecer contraseña.
 *
 * El token se obtiene del enlace y se conserva
 * exclusivamente en memoria durante el proceso.
 *
 * No genera sesiones ni permite omitir MFA.
 */
type RequisitoContrasena = {
  codigo: 'longitud' | 'mayuscula' | 'minuscula'
    | 'numero' | 'especial';
  texto: string;
};

@Component({
  selector: 'app-restablecer-contrasena',
  imports: [FormsModule, RouterLink],
  templateUrl: './restablecer-contrasena.page.html',
  styleUrl: '../inicio-sesion/inicio-sesion.page.scss'
})
export class RestablecerContrasenaPage implements OnInit {

  private readonly recuperacionService =
    inject(RecuperacionContrasenaService);

  private readonly ruta = inject(ActivatedRoute);
  private readonly location = inject(Location);

  token = '';
  nuevaContrasena = '';
  confirmarContrasena = '';

  mostrarContrasena = false;
  enviado = false;
  cargando = false;
  restablecimientoCorrecto = false;
  mensajeError = '';

  mostrarConfirmacion = false;

  readonly requisitosContrasena: RequisitoContrasena[] = [
    { codigo: 'longitud', texto: 'Al menos 8 caracteres' },
    { codigo: 'mayuscula', texto: 'Una letra mayúscula' },
    { codigo: 'minuscula', texto: 'Una letra minúscula' },
    { codigo: 'numero', texto: 'Un número' },
    { codigo: 'especial', texto: 'Un carácter especial' }
  ];

  cumpleRequisito(requisito: RequisitoContrasena): boolean {
    const contrasena = this.nuevaContrasena;

    switch (requisito.codigo) {
      case 'longitud':
        return Array.from(contrasena).length >= 8;
      case 'mayuscula':
        return /\p{Lu}/u.test(contrasena);
      case 'minuscula':
        return /\p{Ll}/u.test(contrasena);
      case 'numero':
        return /\p{Nd}/u.test(contrasena);
      case 'especial':
        return /[^\p{L}\p{N}\s\p{Cc}]/u.test(contrasena);
    }
  }

  get cumpleTodosRequisitos(): boolean {
    return this.requisitosContrasena.every(
      requisito => this.cumpleRequisito(requisito)
    );
  }

  alternarVisibilidadConfirmacion(): void {
    this.mostrarConfirmacion = !this.mostrarConfirmacion;
  }

  ngOnInit(): void {
    this.token =
      this.ruta.snapshot.queryParamMap.get('token') ?? '';

    // Eliminar el token de la barra de direcciones
    // después de recuperarlo.
    if (this.token) {
      this.location.replaceState(
        '/restablecer-contrasena'
      );
    }
  }

  get tokenValido(): boolean {
    return /^[A-Za-z0-9_-]{43}$/.test(this.token);
  }

  get contrasenasNoCoinciden(): boolean {
    return this.nuevaContrasena.length > 0
      && this.confirmarContrasena.length > 0
      && this.nuevaContrasena !== this.confirmarContrasena;
  }

  alternarVisibilidadContrasena(): void {
    this.mostrarContrasena = !this.mostrarContrasena;
  }

  /**
   * Envía el token y la nueva contraseña al backend.
   *
   * La política completa de seguridad se valida
   * en el servidor.
   */
  restablecerContrasena(formulario: NgForm): void {

    this.enviado = true;
    this.mensajeError = '';

    if (
      this.cargando ||
      this.restablecimientoCorrecto ||
      !this.tokenValido
    ) {
      return;
    }

    if (formulario.invalid ||
        this.contrasenasNoCoinciden ||
        !this.cumpleTodosRequisitos
      ) {
        formulario.control.markAllAsTouched();
        return;
    }

    this.cargando = true;

    this.recuperacionService
      .restablecerContrasena(
        this.token,
        this.nuevaContrasena
      )
      .pipe(finalize(() => (this.cargando = false)))
      .subscribe({
        next: () => {
          this.restablecimientoCorrecto = true;

          // No conservar credenciales ni el token.
          this.token = '';
          this.nuevaContrasena = '';
          this.confirmarContrasena = '';
        },
        error: (error: unknown) => {
          this.gestionarError(error);
        }
      });
  }

  private gestionarError(error: unknown): void {

    if (error instanceof HttpErrorResponse) {

      if (error.status === 400) {
        this.mensajeError =
          'No se pudo restablecer la contraseña. '
          + 'Debe cumplir los requisitos de seguridad '
          + 'y ser diferente de la anterior. '
          + 'Si el enlace ha caducado, solicita uno nuevo.';
        return;
      }

      if (error.status === 409) {
        this.mensajeError =
          'No se pudo completar la operación. '
          + 'Comprueba si tu contraseña ha cambiado '
          + 'antes de solicitar otro enlace.';
        return;
      }

      if (error.status === 0) {
        this.mensajeError =
          'No se pudo conectar con ESIBuy.';
        return;
      }
    }

    this.mensajeError =
      'No se pudo restablecer la contraseña. '
      + 'Inténtalo de nuevo más tarde.';
  }
}
