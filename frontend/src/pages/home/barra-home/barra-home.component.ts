import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

/**
 * HU-00 · Barra superior de la Home (solo para visitantes).
 * La cabecera global de la aplicación no se muestra en la Home, así que la Home lleva esta barra propia
 * con la marca y los accesos a iniciar sesión y registrarse.
 */
@Component({
  selector: 'app-barra-home',
  imports: [RouterLink],
  templateUrl: './barra-home.component.html',
  styleUrl: './barra-home.component.scss',
})
export class BarraHomeComponent {}
