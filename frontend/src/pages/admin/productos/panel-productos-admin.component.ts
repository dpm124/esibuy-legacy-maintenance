import { CurrencyPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';

import {
  ProductoAdminResumen,
  ProductoService,
  TAMANO_PAGINA_CATALOGO,
} from '../../../services/tienda/producto';

type FiltroDisponibilidad = 'TODOS' | 'DISPONIBLE' | 'NO_DISPONIBLE';
type CampoOrdenProductos =
  'producto' | 'vendedor' | 'precio' | 'stock' | 'disponibilidad' | 'estadoVendedor';
type DireccionOrden = 'ASC' | 'DESC';

@Component({
  selector: 'app-panel-productos-admin',
  imports: [CurrencyPipe],
  templateUrl: './panel-productos-admin.component.html',
  styleUrl: './panel-productos-admin.component.scss',
})
export class PanelProductosAdminComponent implements OnDestroy, OnInit {
  private readonly productoService = inject(ProductoService);
  private contadorCarga = 0;
  private temporizadorBusqueda: ReturnType<typeof setTimeout> | null = null;

  protected readonly productos = signal<ProductoAdminResumen[]>([]);
  protected readonly cargando = signal(true);
  protected readonly mensajeError = signal('');
  protected readonly filtroDisponibilidad = signal<FiltroDisponibilidad>('TODOS');
  protected readonly filtroEstadoVendedor = signal('TODOS');
  protected readonly busqueda = signal('');
  protected readonly paginaActual = signal(0);
  protected readonly totalProductos = signal(0);
  protected readonly totalPaginas = signal(0);
  protected readonly tamanoPagina = TAMANO_PAGINA_CATALOGO;
  protected readonly orden = signal<{ campo: CampoOrdenProductos; direccion: DireccionOrden }>({
    campo: 'producto',
    direccion: 'ASC',
  });
  protected readonly hayFiltrosActivos = computed(
    () =>
      this.busqueda().trim().length > 0 ||
      this.filtroDisponibilidad() !== 'TODOS' ||
      this.filtroEstadoVendedor() !== 'TODOS',
  );

  ngOnInit(): void {
    this.cargarProductos();
  }

  ngOnDestroy(): void {
    this.cancelarBusquedaPendiente();
  }

  cargarProductos(): void {
    const cargaActual = ++this.contadorCarga;
    const disponibilidad = this.filtroDisponibilidad();
    const estadoVendedor = this.filtroEstadoVendedor();
    const orden = this.orden();

    this.cargando.set(true);
    this.mensajeError.set('');

    this.productoService
      .obtenerProductosDeVendedores(
        {
          disponible: disponibilidad === 'TODOS' ? undefined : disponibilidad === 'DISPONIBLE',
          estadoVendedor: estadoVendedor === 'TODOS' ? undefined : estadoVendedor,
          busqueda: this.busqueda().trim(),
        },
        this.paginaActual(),
        this.tamanoPagina,
        `${orden.campo},${orden.direccion.toLowerCase()}`,
      )
      .subscribe({
        next: (pagina) => {
          if (cargaActual !== this.contadorCarga) {
            return;
          }

          if (pagina.totalPages > 0 && this.paginaActual() >= pagina.totalPages) {
            this.paginaActual.set(pagina.totalPages - 1);
            this.cargarProductos();
            return;
          }

          this.paginaActual.set(pagina.totalPages === 0 ? 0 : this.paginaActual());
          this.productos.set(pagina.content);
          this.totalProductos.set(pagina.totalElements);
          this.totalPaginas.set(pagina.totalPages);
          this.cargando.set(false);
        },
        error: (error: HttpErrorResponse) => {
          if (cargaActual !== this.contadorCarga) {
            return;
          }

          this.mensajeError.set(
            error.status === 403
              ? 'No tienes permisos para consultar los productos.'
              : 'No se han podido cargar los productos. Inténtalo de nuevo.',
          );
          this.cargando.set(false);
        },
      });
  }

  actualizarBusqueda(evento: Event): void {
    this.busqueda.set((evento.target as HTMLInputElement).value);
    this.contadorCarga += 1;
    this.cargando.set(true);
    this.mensajeError.set('');
    this.cancelarBusquedaPendiente();
    this.temporizadorBusqueda = setTimeout(() => {
      this.temporizadorBusqueda = null;
      this.actualizarFiltros();
    }, 250);
  }

  actualizarDisponibilidad(evento: Event): void {
    this.filtroDisponibilidad.set(
      (evento.target as HTMLSelectElement).value as FiltroDisponibilidad,
    );
    this.actualizarFiltros();
  }

  actualizarEstadoVendedor(evento: Event): void {
    this.filtroEstadoVendedor.set((evento.target as HTMLSelectElement).value);
    this.actualizarFiltros();
  }

  ordenarPor(campo: CampoOrdenProductos): void {
    this.cancelarBusquedaPendiente();
    const ordenActual = this.orden();
    this.orden.set({
      campo,
      direccion: ordenActual.campo === campo && ordenActual.direccion === 'ASC' ? 'DESC' : 'ASC',
    });
    this.paginaActual.set(0);
    this.cargarProductos();
  }

  irAPagina(pagina: number): void {
    if (this.temporizadorBusqueda !== null) {
      this.cancelarBusquedaPendiente();
      this.paginaActual.set(0);
      this.cargarProductos();
      return;
    }

    if (pagina < 0 || pagina >= this.totalPaginas() || pagina === this.paginaActual()) {
      return;
    }

    this.paginaActual.set(pagina);
    this.cargarProductos();
  }

  obtenerOrdenAria(campo: CampoOrdenProductos): 'ascending' | 'descending' | 'none' {
    const ordenActual = this.orden();
    if (ordenActual.campo !== campo) {
      return 'none';
    }

    return ordenActual.direccion === 'ASC' ? 'ascending' : 'descending';
  }

  private actualizarFiltros(): void {
    this.cancelarBusquedaPendiente();
    this.paginaActual.set(0);
    this.cargarProductos();
  }

  private cancelarBusquedaPendiente(): void {
    if (this.temporizadorBusqueda !== null) {
      clearTimeout(this.temporizadorBusqueda);
      this.temporizadorBusqueda = null;
    }
  }
}
