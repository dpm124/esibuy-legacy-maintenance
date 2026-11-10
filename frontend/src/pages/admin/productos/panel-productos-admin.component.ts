import { CurrencyPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';

import { ProductoAdminResumen, ProductoService } from '../../../services/tienda/producto';

type FiltroDisponibilidad = 'TODOS' | 'DISPONIBLE' | 'NO_DISPONIBLE';
type CampoOrdenProductos = 'producto' | 'vendedor' | 'precio' | 'stock' | 'disponibilidad' | 'estadoVendedor';
type DireccionOrden = 'ASC' | 'DESC';

@Component({
  selector: 'app-panel-productos-admin',
  imports: [CurrencyPipe],
  templateUrl: './panel-productos-admin.component.html',
  styleUrl: './panel-productos-admin.component.scss'
})
export class PanelProductosAdminComponent implements OnInit {
  private readonly productoService = inject(ProductoService);

  protected readonly productos = signal<ProductoAdminResumen[]>([]);
  protected readonly cargando = signal(true);
  protected readonly mensajeError = signal('');
  protected readonly filtroDisponibilidad = signal<FiltroDisponibilidad>('TODOS');
  protected readonly filtroEstadoVendedor = signal('TODOS');
  protected readonly busqueda = signal('');
  protected readonly orden = signal<{ campo: CampoOrdenProductos; direccion: DireccionOrden }>({
    campo: 'producto',
    direccion: 'ASC'
  });
  protected readonly productosVisibles = computed(() => {
    const texto = normalizar(this.busqueda());
    const disponibilidad = this.filtroDisponibilidad();
    const estadoVendedor = this.filtroEstadoVendedor();
    const ordenActual = this.orden();

    return this.productos().filter((producto) => {
      const coincideTexto = texto.length === 0
        || normalizar(producto.nombre).includes(texto)
        || normalizar(producto.nombreVendedor).includes(texto);
      const coincideDisponibilidad = disponibilidad === 'TODOS'
        || (disponibilidad === 'DISPONIBLE' && producto.disponible)
        || (disponibilidad === 'NO_DISPONIBLE' && !producto.disponible);
      const coincideEstadoVendedor = estadoVendedor === 'TODOS'
        || producto.estadoVendedor === estadoVendedor;

      return coincideTexto && coincideDisponibilidad && coincideEstadoVendedor;
    }).sort((primero, segundo) => compararProductos(primero, segundo, ordenActual));
  });

  ngOnInit(): void {
    this.cargarProductos();
  }

  cargarProductos(): void {
    this.cargando.set(true);
    this.mensajeError.set('');

    this.productoService.obtenerProductosDeVendedores().subscribe({
      next: (productos) => {
        this.productos.set(productos);
        this.cargando.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.mensajeError.set(error.status === 403
          ? 'No tienes permisos para consultar los productos.'
          : 'No se han podido cargar los productos. Inténtalo de nuevo.');
        this.cargando.set(false);
      }
    });
  }

  actualizarBusqueda(evento: Event): void {
    this.busqueda.set((evento.target as HTMLInputElement).value);
  }

  actualizarDisponibilidad(evento: Event): void {
    this.filtroDisponibilidad.set((evento.target as HTMLSelectElement).value as FiltroDisponibilidad);
  }

  actualizarEstadoVendedor(evento: Event): void {
    this.filtroEstadoVendedor.set((evento.target as HTMLSelectElement).value);
  }

  ordenarPor(campo: CampoOrdenProductos): void {
    const ordenActual = this.orden();
    this.orden.set({
      campo,
      direccion: ordenActual.campo === campo && ordenActual.direccion === 'ASC' ? 'DESC' : 'ASC'
    });
  }

  obtenerOrdenAria(campo: CampoOrdenProductos): 'ascending' | 'descending' | 'none' {
    const ordenActual = this.orden();
    if (ordenActual.campo !== campo) {
      return 'none';
    }

    return ordenActual.direccion === 'ASC' ? 'ascending' : 'descending';
  }
}

function normalizar(texto: string): string {
  return texto.trim().toLocaleLowerCase().normalize('NFD').replace(/\p{Diacritic}/gu, '');
}

function compararProductos(
  primero: ProductoAdminResumen,
  segundo: ProductoAdminResumen,
  orden: { campo: CampoOrdenProductos; direccion: DireccionOrden }
): number {
  let comparacion: number;

  switch (orden.campo) {
    case 'vendedor':
      comparacion = primero.nombreVendedor.localeCompare(segundo.nombreVendedor, 'es', { sensitivity: 'base' });
      break;
    case 'precio':
      comparacion = primero.precio - segundo.precio;
      break;
    case 'stock':
      comparacion = primero.stock - segundo.stock;
      break;
    case 'disponibilidad':
      comparacion = Number(primero.disponible) - Number(segundo.disponible);
      break;
    case 'estadoVendedor':
      comparacion = primero.estadoVendedor.localeCompare(segundo.estadoVendedor, 'es', { sensitivity: 'base' });
      break;
    default:
      comparacion = primero.nombre.localeCompare(segundo.nombre, 'es', { sensitivity: 'base' });
  }

  return orden.direccion === 'ASC' ? comparacion : comparacion * -1;
}