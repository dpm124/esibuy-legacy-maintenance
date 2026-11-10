import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

const MENSAJE_POR_DEFECTO =
  'Tu usuario está inactivo. Te llegará un correo cuando el administrador ya te haya verificado.';

/**
 * Pantalla informativa a la que lleva el login cuando las credenciales son correctas pero el usuario
 * todavía no está activo (pendiente de que un administrador lo valide) o está bloqueado.
 */
@Component({
  selector: 'app-cuenta-inactiva',
  imports: [RouterLink],
  templateUrl: './cuenta-inactiva.html',
  styleUrl: './cuenta-inactiva.scss',
})
export class CuentaInactiva {
  /** El login pasa aquí el mensaje del backend (pendiente de verificación o bloqueado) en el estado de la navegación. */
  protected readonly mensaje: string = leerMensaje();

  protected readonly bloqueada = this.mensaje.toLowerCase().includes('bloquead');
}

function leerMensaje(): string {
  const mensaje: unknown = globalThis.history?.state?.mensaje;
  return typeof mensaje === 'string' && mensaje.trim() !== '' ? mensaje : MENSAJE_POR_DEFECTO;
}
