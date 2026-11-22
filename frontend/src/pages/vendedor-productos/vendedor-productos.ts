import { CurrencyPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';

import {
  Component,
  OnInit,
  computed,
  inject,
  signal
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { DialogoConfirmacionComponent } from '../../components/dialogo-confirmacion/dialogo-confirmacion.component';
import { CrearProducto } from './crear-producto';

import {
  estaDisponibleParaVenta,
  ProductoResumen,
  ProductoService
} from '../../services/tienda/producto';
import { URL_BACKEND } from '../../services/comunes/api.config';

const ESTADO_SIN_PERMISOS = 403;
const MAX_CARACTERES_NOMBRE_PRODUCTO = 35;

type FiltroEstado =
  | 'TODOS'
  | 'DISPONIBLE'
  | 'NO_DISPONIBLE';
type CampoOrden = 'producto' | 'precio' | 'stock' | 'estado';
type DireccionOrden = 'ASC' | 'DESC';

@Component({
  selector: 'app-vendedor-productos',
  standalone: true,
  imports: [CurrencyPipe, RouterLink, CrearProducto, DialogoConfirmacionComponent],
  templateUrl: './vendedor-productos.html',
  styleUrl: './vendedor-productos.scss',
})
export class VendedorProductos implements OnInit {

  private readonly productoService = inject(ProductoService);

  productos = signal<ProductoResumen[]>([]);
  cargando = signal(true);
  sinPermisos = signal(false);
  mensajeError = signal<string | null>(null);
  mostrarFormularioCrear = signal(false);
  avisoProductoCreado = signal(false);
  productoPendienteDisponibilidad = signal<ProductoResumen | null>(null);
  productoActualizandoDisponibilidad = signal<string | null>(null);
  mensajeDisponibilidad = signal<string | null>(null);
  errorDisponibilidad = signal<string | null>(null);

  filtroEstado = signal<FiltroEstado>('TODOS');
  busqueda = signal('');
  orden = signal<{ campo: CampoOrden; direccion: DireccionOrden }>({
    campo: 'producto',
    direccion: 'ASC'
  });

  productosFiltrados = computed(() => {
    const estado = this.filtroEstado();
    const texto = this.normalizar(this.busqueda());
    const ordenActual = this.orden();

    return this.productos().filter((producto) => {
      const coincideEstado =
        estado === 'TODOS' ||
        (estado === 'DISPONIBLE' && producto.disponible) ||
        (estado === 'NO_DISPONIBLE' && !producto.disponible);

      const coincideBusqueda =
        texto.length === 0 ||
        this.normalizar(producto.nombre).includes(texto);

      return coincideEstado && coincideBusqueda;
    }).sort((primero, segundo) => compararProductos(primero, segundo, ordenActual));
  });

  ngOnInit(): void {
    this.cargarProductos();
  }

  abrirFormularioCrear(): void {
    this.avisoProductoCreado.set(false);
    this.mostrarFormularioCrear.set(true);
  }

  cerrarFormularioCrear(): void {
    this.mostrarFormularioCrear.set(false);
  }

  productoCreado(): void {
    this.mostrarFormularioCrear.set(false);
    this.avisoProductoCreado.set(true);
    this.cargarProductos();
  }

  solicitarCambioDisponibilidad(producto: ProductoResumen): void {
    this.mensajeDisponibilidad.set(null);
    this.errorDisponibilidad.set(null);
    this.productoPendienteDisponibilidad.set(producto);
  }

  cancelarCambioDisponibilidad(): void {
    if (this.productoActualizandoDisponibilidad() === null) {
      this.productoPendienteDisponibilidad.set(null);
      this.errorDisponibilidad.set(null);
    }
  }

  confirmarCambioDisponibilidad(): void {
    const producto = this.productoPendienteDisponibilidad();
    if (!producto || this.productoActualizandoDisponibilidad() !== null) {
      return;
    }

    const nuevaDisponibilidad = !producto.disponible;
    this.productoActualizandoDisponibilidad.set(producto.id);
    this.errorDisponibilidad.set(null);
    this.mensajeDisponibilidad.set(null);

    this.productoService.cambiarDisponibilidad(producto.id, nuevaDisponibilidad).subscribe({
      next: () => {
        this.productos.update((productos) => productos.map((actual) =>
          actual.id === producto.id
            ? {
                ...actual,
                disponible: estaDisponibleParaVenta({
                  stock: actual.stock,
                  disponible: nuevaDisponibilidad,
                }),
              }
            : actual
        ));
        this.mensajeDisponibilidad.set(
          `Producto «${producto.nombre}» ${nuevaDisponibilidad ? 'activado' : 'desactivado'} correctamente.`
        );
        this.productoPendienteDisponibilidad.set(null);
        this.productoActualizandoDisponibilidad.set(null);
      },
      error: (error: HttpErrorResponse) => {
        this.errorDisponibilidad.set(this.obtenerMensajeErrorDisponibilidad(error));
        this.productoActualizandoDisponibilidad.set(null);
      },
    });
  }

  cargarProductos(): void {
    this.cargando.set(true);
    this.sinPermisos.set(false);
    this.mensajeError.set(null);

    this.productoService.obtenerMisProductos().subscribe({
      next: (productos) => {
        this.productos.set(productos);
        this.cargando.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.sinPermisos.set(
          error.status === ESTADO_SIN_PERMISOS
        );

        this.mensajeError.set(
          'No se pudieron cargar tus productos.'
        );

        this.cargando.set(false);
      }
    });
  }

  cambiarEstado(evento: Event): void {
    const select = evento.target as HTMLSelectElement;

    this.filtroEstado.set(
      select.value as FiltroEstado
    );
  }

  cambiarBusqueda(evento: Event): void {
    const input = evento.target as HTMLInputElement;

    this.busqueda.set(input.value);
  }

  ordenarPor(campo: CampoOrden): void {
    const ordenActual = this.orden();
    this.orden.set({
      campo,
      direccion: ordenActual.campo === campo && ordenActual.direccion === 'ASC' ? 'DESC' : 'ASC'
    });
  }

  obtenerOrdenAria(campo: CampoOrden): 'ascending' | 'descending' | 'none' {
    const ordenActual = this.orden();
    if (ordenActual.campo !== campo) {
      return 'none';
    }

    return ordenActual.direccion === 'ASC' ? 'ascending' : 'descending';
  }

  limpiarFiltros(): void {
    this.filtroEstado.set('TODOS');
    this.busqueda.set('');
  }

  nombreProductoVisible(nombre: string): string {
    const caracteres = Array.from(nombre);
    if (caracteres.length <= MAX_CARACTERES_NOMBRE_PRODUCTO) {
      return nombre;
    }

    return `${caracteres.slice(0, MAX_CARACTERES_NOMBRE_PRODUCTO).join('')}...`;
  }

  private normalizar(valor: string): string {
    return valor
      .trim()
      .toLocaleLowerCase()
      .normalize('NFD')
      .replace(/\p{Diacritic}/gu, '');
  }

  private obtenerMensajeErrorDisponibilidad(error: HttpErrorResponse): string {
    if (error.status === 0) {
      return 'No se pudo conectar con ESIBuy. Comprueba que el servidor esté disponible.';
    }
    if (error.status === ESTADO_SIN_PERMISOS) {
      return 'No tienes permisos para cambiar la disponibilidad de este producto.';
    }
    if (error.status === 404) {
      return 'No se encontró el producto o no pertenece a tu cuenta.';
    }
    if (error.status === 400) {
      return error.error?.message
        ?? error.error?.mensaje
        ?? 'No se puede activar un producto sin stock.';
    }

    return error.error?.mensaje ?? 'No se pudo cambiar la disponibilidad del producto. Inténtalo de nuevo.';
  }

  urlImagen(ruta: string): string {
    if (ruta.startsWith('http')) {
      return ruta;
    }

    // Si apiUrl termina en /api, se quita: las imágenes cuelgan de /imagenes, no de /api/imagenes
    const host = URL_BACKEND;
    return `${host}${ruta}`;
  }
}

function compararProductos(
  primero: ProductoResumen,
  segundo: ProductoResumen,
  orden: { campo: CampoOrden; direccion: DireccionOrden }
): number {
  let comparacion: number;

  switch (orden.campo) {
    case 'precio':
      comparacion = primero.precio - segundo.precio;
      break;
    case 'stock':
      comparacion = primero.stock - segundo.stock;
      break;
    case 'estado':
      comparacion = Number(primero.disponible) - Number(segundo.disponible);
      break;
    default:
      comparacion = primero.nombre.localeCompare(segundo.nombre, 'es', { sensitivity: 'base' });
  }

  return orden.direccion === 'ASC' ? comparacion : comparacion * -1;
}
