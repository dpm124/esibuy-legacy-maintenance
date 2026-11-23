import { CurrencyPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';

import { EstadisticaAdminService } from '../../../services/tienda/estadistica-admin.service';
import { EstadisticaProducto } from '../../../types/estadistica-producto';

@Component({
  selector: 'app-estadisticas-admin',
  imports: [CurrencyPipe],
  templateUrl: './estadisticas-admin.component.html',
  styleUrl: './estadisticas-admin.component.scss',
})
export class EstadisticasAdminComponent implements OnInit {
  private readonly estadisticaAdminService = inject(EstadisticaAdminService);

  protected readonly productos = signal<EstadisticaProducto[]>([]);
  protected readonly cargando = signal(true);
  protected readonly mensajeError = signal<string | null>(null);

  ngOnInit(): void {
    this.cargar();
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
}
