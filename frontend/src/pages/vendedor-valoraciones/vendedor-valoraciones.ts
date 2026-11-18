import { DecimalPipe, NgTemplateOutlet } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { EnlaceVolverComponent } from '../../components/enlace-volver/enlace-volver.component';
import { URL_BACKEND } from '../../services/comunes/api.config';
import { ValoracionVendedorService } from '../../services/tienda/valoracion-vendedor.service';
import { ValoracionesVendedor } from '../../types/valoracion-vendedor';
import { EstrellasComponent } from '../estrellas/estrellas.component';

const ESTADO_SIN_PERMISOS = 403;

/**
 * Valoraciones de la tienda del vendedor (PBI 286): su nota media y los diez productos mejor y peor valorados.
 * Solo cuentan los productos con valoraciones; el backend ya los entrega ordenados, así que aquí solo se pintan.
 */
@Component({
  selector: 'app-vendedor-valoraciones',
  standalone: true,
  imports: [DecimalPipe, NgTemplateOutlet, RouterLink, EnlaceVolverComponent, EstrellasComponent],
  templateUrl: './vendedor-valoraciones.html',
  styleUrl: './vendedor-valoraciones.scss',
})
export class VendedorValoraciones implements OnInit {

  private readonly valoracionVendedorService = inject(ValoracionVendedorService);

  valoraciones = signal<ValoracionesVendedor | null>(null);
  cargando = signal(true);
  sinPermisos = signal(false);
  mensajeError = signal<string | null>(null);

  ngOnInit(): void {
    this.cargar();
  }

  cargar(): void {
    this.cargando.set(true);
    this.sinPermisos.set(false);
    this.mensajeError.set(null);

    this.valoracionVendedorService.consultarValoraciones().subscribe({
      next: (valoraciones) => {
        this.valoraciones.set(valoraciones);
        this.cargando.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.sinPermisos.set(error.status === ESTADO_SIN_PERMISOS);
        this.mensajeError.set('No se pudieron cargar las valoraciones.');
        this.cargando.set(false);
      },
    });
  }

  textoValoraciones(total: number): string {
    return `${total} ${total === 1 ? 'valoración' : 'valoraciones'}`;
  }

  urlImagen(ruta: string): string {
    return ruta.startsWith('http') ? ruta : `${URL_BACKEND}${ruta}`;
  }
}
