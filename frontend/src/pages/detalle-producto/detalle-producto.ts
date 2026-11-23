import { CurrencyPipe, DatePipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, OnInit, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { catchError, combineLatest, map, Observable, of, startWith, Subject, switchMap } from 'rxjs';
import { URL_BACKEND } from '../../services/comunes/api.config';
import { mensajeErrorCesta } from '../../utils/error-cesta';
import { ValoracionProductoComponent } from '../valoracion-producto/valoracion-producto.component';
import { estaDisponibleParaVenta, ProductoService } from '../../services/tienda/producto';
import { CestaService } from '../../services/tienda/cesta.service';
import { FavoritosService } from '../../services/tienda/favoritos.service';
import { NotificacionService } from '../../services/comunes/notificacion.service';
import { SelectorListaComponent } from '../../components/selector-lista/selector-lista.component';

interface ProductoDetalleVista {
  id: string;
  nombre: string;
  descripcion: string | null;
  precio: number;
  imagen: string | null;
  categorias: string[];
  pocoStock?: boolean;
  requierePremium?: boolean;
  stock?: number;
  disponible?: boolean;
  descuento?: number | null;
  descuentoPremium?: number | null;
  fechaCreacion?: string | null;
}

interface AvisoCesta {
  tipo: 'exito' | 'error';
  texto: string;
}

type ResultadoCarga =
  | { tipo: 'cargado'; producto: ProductoDetalleVista }
  | { tipo: 'fallo'; error: HttpErrorResponse }
  | { tipo: 'sin-id' };

@Component({
  selector: 'app-detalle-producto',
  imports: [CurrencyPipe, DatePipe, DecimalPipe, RouterLink, SelectorListaComponent, ValoracionProductoComponent],
  templateUrl: './detalle-producto.html',
  styleUrl: './detalle-producto.scss',
})
export class DetalleProducto implements OnInit {
  private readonly ruta = inject(ActivatedRoute);
  private readonly productoService = inject(ProductoService);
  private readonly favoritosService = inject(FavoritosService);
  private readonly notificacionService = inject(NotificacionService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly reintentos = new Subject<void>();
  protected idProducto: string | null = null;
  protected readonly esVendedor = signal(false);

  protected readonly producto = signal<ProductoDetalleVista | null>(null);
  protected readonly cargando = signal(true);
  protected readonly mensajeError = signal<string | null>(null);
  protected readonly mostrarSelectorLista = signal(false);
  protected readonly favoritoGuardando = signal(false);

  private readonly cestaService = inject(CestaService);
  protected readonly anadiendoACesta = signal(false);
  protected readonly avisoCesta = signal<AvisoCesta | null>(null);

  ngOnInit(): void {
    combineLatest([
      this.ruta.paramMap,
      this.ruta.data,
      this.reintentos.pipe(startWith(undefined)),
    ]).pipe(
      map(([parametros, datos]) => ({
        id: parametros.get('id'),
        esVendedor: datos['rol'] === 'VENDEDOR',
      })),
      switchMap(({ id, esVendedor }): Observable<ResultadoCarga> => {
        this.idProducto = id;
        this.esVendedor.set(esVendedor);
        this.producto.set(null);
        this.mensajeError.set(null);

        if (!id) {
          return of<ResultadoCarga>({ tipo: 'sin-id' });
        }

        this.cargando.set(true);
        return this.consultarDetalle(id, esVendedor).pipe(
          map((producto): ResultadoCarga => ({ tipo: 'cargado', producto })),
          catchError((error: HttpErrorResponse) => of<ResultadoCarga>({ tipo: 'fallo', error })),
        );
      }),
      takeUntilDestroyed(this.destroyRef),
    ).subscribe((resultado) => {
      if (resultado.tipo === 'cargado') {
        this.producto.set(resultado.producto);

        if (!this.esVendedor()) {
          this.cargarFavoritos();
        }
      } else if (resultado.tipo === 'fallo') {
        this.mensajeError.set(this.obtenerMensajeError(resultado.error));
      } else {
        this.mensajeError.set('No se ha indicado qué producto consultar.');
      }

      this.cargando.set(false);
    });

  }

  protected cargarDetalle(): void {
    this.reintentos.next();
  }

  protected esFavorito(): boolean {
    const producto = this.producto();

    return producto ? this.favoritosService.estaEnFavoritos(producto.id) : false;
  }

  protected favoritosCargados(): boolean {
    return this.favoritosService.favoritos() !== null;
  }

  protected alternarFavorito(): void {
    const producto = this.producto();

    if (!producto || !this.favoritosCargados() || this.favoritoGuardando()) {
      return;
    }

    this.favoritoGuardando.set(true);

    this.favoritosService.alternar(producto.id).subscribe({
      next: ({ anadido }) => {
        this.favoritoGuardando.set(false);
        this.notificacionService.mostrar(
          anadido
            ? `«${producto.nombre}» se ha añadido a Favoritos.`
            : `«${producto.nombre}» se ha quitado de Favoritos.`,
        );
      },
      error: (error: HttpErrorResponse) => {
        this.favoritoGuardando.set(false);
        this.notificacionService.mostrar(this.obtenerMensajeErrorFavoritos(error), 'error');
      },
    });
  }

  protected abrirSelectorLista(): void {
    this.mostrarSelectorLista.set(true);
  }

  protected productoDisponible(producto: ProductoDetalleVista): boolean {
    return estaDisponibleParaVenta(producto);
  }

  protected cerrarSelectorLista(): void {
    this.mostrarSelectorLista.set(false);
    this.recargarFavoritos();
  }

  private cargarFavoritos(): void {
    this.favoritosService.cargar().subscribe({
      error: () => {
        // Si falla, el corazón queda deshabilitado y el detalle sigue siendo usable.
      },
    });
  }

  private recargarFavoritos(): void {
    // Es la misma carga: si falla, se conserva el estado local actual
    this.cargarFavoritos();
  }

  private obtenerMensajeErrorFavoritos(error: HttpErrorResponse): string {
    if (error.status === 0) {
      return 'No se pudo conectar con ESIBuy. Comprueba que el servidor esté disponible.';
    }
    if (error.status === 401) {
      return 'Tu sesión ha caducado. Vuelve a iniciar sesión.';
    }

    return error.error?.mensaje ?? 'No se ha podido actualizar Favoritos. Inténtalo de nuevo.';
  }

  private consultarDetalle(id: string, esVendedor: boolean): Observable<ProductoDetalleVista> {
    if (esVendedor) {
      return this.productoService.obtenerDetalleVendedor(id).pipe(
        map((producto) => ({
          id: producto.id,
          nombre: producto.nombre,
          descripcion: producto.descripcion,
          precio: producto.precio,
          imagen: producto.imagen,
          categorias: producto.categorias,
          requierePremium: false,
          stock: producto.stock,
          disponible: producto.disponible,
          descuento: producto.descuento,
          descuentoPremium: producto.descuentoPremium,
          fechaCreacion: producto.fechaCreacion,
        })),
      );
    }

    return this.productoService.obtenerDetalleCatalogo(id);
  }

  protected urlImagen(imagen: string): string {
    if (/^https?:\/\//i.test(imagen)) {
      return imagen;
    }

    const rutaImagen = imagen.startsWith('/')
      ? imagen
      : `/imagenes/productos/${imagen}`;

    return `${URL_BACKEND}${rutaImagen}`;
  }

  private obtenerMensajeError(error: HttpErrorResponse): string {
    if (error.status === 0) {
      return 'No se pudo conectar con ESIBuy. Comprueba que el servidor esté disponible.';
    }
    if (error.status === 403) {
      if (this.esVendedor()) {
        return 'No tienes permisos para consultar este producto.';
      }
      return 'No tienes acceso a este producto. Puede ser exclusivo para clientes Premium.';
    }
    if (error.status === 404) {
      if (this.esVendedor()) {
        return 'No se encontró el producto o no pertenece a tu cuenta.';
      }
      return 'No se encontró el producto o ya no está disponible.';
    }

    return 'No se pudo cargar el detalle del producto. Inténtalo de nuevo.';
  }

    /**
   * Qué: Añade una unidad del producto mostrado a la cesta de su tienda.
   * Para qué: Comprar desde el detalle sin volver al catálogo (HU-39).
   * Cómo: Llama a CestaService, que actualiza el contador de la cabecera; muestra un aviso de éxito o
   *     el motivo del fallo, y bloquea el botón mientras dura la petición.
   */
  protected anadirACesta(producto: ProductoDetalleVista): void {
    if (this.anadiendoACesta() || !this.productoDisponible(producto)) {
      return;
    }

    this.anadiendoACesta.set(true);
    this.avisoCesta.set(null);

    this.cestaService.anadirProducto(producto.id).subscribe({
      next: () => {
        this.avisoCesta.set({ tipo: 'exito', texto: `«${producto.nombre}» se ha añadido a tu cesta.` });
        this.anadiendoACesta.set(false);
      },
      error: (error: HttpErrorResponse) => {
        this.avisoCesta.set({ tipo: 'error', texto: mensajeErrorCesta(error, producto.nombre) });
        if (error.status === 409) {
          this.producto.update((actual) =>
            actual ? { ...actual, stock: 0, disponible: false } : actual
          );
        }
        this.anadiendoACesta.set(false);
      },
    });
  }

}
