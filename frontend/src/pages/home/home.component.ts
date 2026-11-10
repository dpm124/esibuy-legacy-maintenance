import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { BarraHomeComponent } from './barra-home/barra-home.component';
import { IlustracionHeroComponent } from './ilustracion-hero/ilustracion-hero.component';
import { PasosHomeComponent } from './pasos-home/pasos-home.component';

/**
 * HU-00 · Página Home para visitantes.
 * Solo la ven usuarios sin sesión: soloVisitantesGuard lleva a quien ya ha entrado a su página principal.
 * Sprint 2: diseño más visual a partir del boceto del equipo, con la paleta azul de ESIBuy.
 * En PC la portada azul ocupa la primera pantalla y el resto (ventajas y pasos) aparece al bajar.
 */
@Component({
  selector: 'app-home',
  imports: [RouterLink, BarraHomeComponent, IlustracionHeroComponent, PasosHomeComponent],
  templateUrl: './home.component.html',
  styleUrl: './home.component.scss',
})
export class HomeComponent {}