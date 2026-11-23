import { CurrencyPipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';

import { EstadisticaAdminService } from '../../../services/tienda/estadistica-admin.service';
import { EstadisticaProducto } from '../../../types/estadistica-producto';
import { ProductoValorado } from '../../../types/valoracion-vendedor';

@Component({
  selector: 'app-estadisticas-admin',
  imports: [CurrencyPipe, DecimalPipe],
  templateUrl: './estadisticas-admin.component.html',
  styleUrl: './estadisticas-admin.component.scss',
})
export class EstadisticasAdminComponent implements OnInit {
  private readonly estadisticaAdminService = inject(EstadisticaAdminService);

  protected readonly productos = signal<EstadisticaProducto[]>([]);
  protected readonly cargando = signal(true);
  protected readonly mensajeError = signal<string | null>(null);
  protected readonly productosMejorValorados = signal<ProductoValorado[]>([]);
  protected readonly cargandoMejorValorados = signal(true);
  protected readonly mensajeErrorMejorValorados = signal<string | null>(null);

  ngOnInit(): void {
    this.cargar();
    this.cargarMejorValorados();
  }

  cargar(): void {
    this.cargando.set(true);
    this.mensajeError.set(null);
    this.productos.set([]);

    this.estadisticaAdminService.obtenerMasVendidosGlobales().subscribe({
      next: (productos) => {
        this.productos.set(productos);
        this.cargando.set(false);
      },
      error: (_error: HttpErrorResponse) => {
        this.mensajeError.set('No se pudieron cargar las estadísticas. Inténtalo de nuevo.');
        this.cargando.set(false);
      },
    });
  }

  cargarMejorValorados(): void {
    this.cargandoMejorValorados.set(true);
    this.mensajeErrorMejorValorados.set(null);
    this.productosMejorValorados.set([]);

    this.estadisticaAdminService.obtenerMejorValoradosGlobales().subscribe({
      next: (productos) => {
        this.productosMejorValorados.set(productos);
        this.cargandoMejorValorados.set(false);
      },
      error: (_error: HttpErrorResponse) => {
        this.mensajeErrorMejorValorados.set(
          'No se pudieron cargar los productos mejor valorados. Inténtalo de nuevo.',
        );
        this.cargandoMejorValorados.set(false);
      },
    });
  }
}
