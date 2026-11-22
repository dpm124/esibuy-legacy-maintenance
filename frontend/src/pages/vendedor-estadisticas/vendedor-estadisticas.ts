import { CurrencyPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';

import { EstadisticaVendedorService } from '../../services/tienda/estadistica-vendedor.service';
import { EstadisticaProducto } from '../../types/estadistica-producto';

const ESTADO_SIN_PERMISOS = 403;

@Component({
  selector: 'app-vendedor-estadisticas',
  standalone: true,
  imports: [CurrencyPipe, RouterLink],
  templateUrl: './vendedor-estadisticas.html',
  styleUrl: './vendedor-estadisticas.scss',
})
export class VendedorEstadisticas implements OnInit {
  private readonly estadisticaVendedorService = inject(EstadisticaVendedorService);

  masVendidos = signal<EstadisticaProducto[]>([]);
  menosVendidos = signal<EstadisticaProducto[]>([]);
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
    this.masVendidos.set([]);
    this.menosVendidos.set([]);

    forkJoin({
      masVendidos: this.estadisticaVendedorService.obtenerMasVendidos(),
      menosVendidos: this.estadisticaVendedorService.obtenerMenosVendidos(),
    }).subscribe({
      next: (rankings) => {
        this.masVendidos.set(rankings.masVendidos);
        this.menosVendidos.set(rankings.menosVendidos);
        this.cargando.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.sinPermisos.set(error.status === ESTADO_SIN_PERMISOS);
        if (error.status !== ESTADO_SIN_PERMISOS) {
          this.mensajeError.set('No se pudieron cargar las estadísticas de ventas.');
        }
        this.cargando.set(false);
      },
    });
  }
}
