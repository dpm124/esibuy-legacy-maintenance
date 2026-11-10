import { Component } from '@angular/core';

/**
 * HU-00 · Ilustración de la portada de la Home (bolsa de ESIBuy con etiquetas alrededor).
 * Es solo decorativa: la Home la marca con aria-hidden para que los lectores de pantalla no la lean.
 * Va en su propio componente para que los estilos de la Home no superen el límite de tamaño de angular.json.
 */
@Component({
  selector: 'app-ilustracion-hero',
  templateUrl: './ilustracion-hero.component.html',
  styleUrl: './ilustracion-hero.component.scss',
})
export class IlustracionHeroComponent {}
