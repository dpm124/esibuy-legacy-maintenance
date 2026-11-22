import { CurrencyPipe, DecimalPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CestaService } from '../../services/tienda/cesta.service';
import {
  FiltrosCatalogo,
  ProductoCatalogo,
  ProductoService,
  TAMANO_PAGINA_CATALOGO,
} from '../../services/tienda/producto';
import { SesionService } from '../../services/identidad/sesion.service';
import { URL_BACKEND } from '../../services/comunes/api.config';
import { mensajeErrorCesta } from '../../utils/error-cesta';
import { SelectorListaComponent } from '../../components/selector-lista/selector-lista.component';
import { FavoritosService } from '../../services/tienda/favoritos.service';
import { NotificacionService } from '../../services/comunes/notificacion.service';
import { CategoriaService } from '../../services/tienda/categoria.service';
import { CategoriaOpcion } from '../../types/categoria';

interface AvisoCesta {
  tipo: 'exito' | 'error';
  texto: string;
}

@Component({
  selector: 'app-catalogo',
  imports: [CurrencyPipe, DecimalPipe, RouterLink, SelectorListaComponent],
  templateUrl: './catalogo.html',
  styleUrl: './catalogo.scss',
})
export class Catalogo implements OnInit {
  private readonly productoService = inject(ProductoService);
  private readonly cestaService = inject(CestaService);
  private readonly favoritosService = inject(FavoritosService);
  private readonly notificacionService = inject(NotificacionService);
  private readonly categoriaService = inject(CategoriaService);

  protected readonly sesionService = inject(SesionService);
  protected readonly productos = signal<ProductoCatalogo[]>([]);
  protected readonly cargando = signal(true);
  protected readonly mensajeError = signal<string | null>(null);
  protected readonly productoAnadiendoId = signal<string | null>(null);
  protected readonly avisoCesta = signal<AvisoCesta | null>(null);
  protected readonly productoParaLista = signal<ProductoCatalogo | null>(null);
  protected readonly favoritoGuardando = signal<string | null>(null);

  // --- HU-16: estado de los filtros del catálogo ---
  /** Categorías disponibles para el desplegable (se cargan del endpoint público). */
  protected readonly categorias = signal<CategoriaOpcion[]>([]);
  /** Texto escrito en la caja de búsqueda por nombre. */
  protected readonly busquedaNombre = signal('');
  /** Nombre de la categoría elegida ('' = todas). */
  protected readonly categoriaSeleccionada = signal('');
  /** Precio mínimo introducido (null = sin mínimo). */
  protected readonly precioMin = signal<number | null>(null);
  /** Precio máximo introducido (null = sin máximo). */
  protected readonly precioMax = signal<number | null>(null);
  /** Valoración media mínima en estrellas (null = cualquiera). */
  protected readonly valoracionMin = signal<number | null>(null);
  /** Disponibilidad elegida: 'HOLGADO', 'POCO' o '' (cualquiera). */
  protected readonly disponibilidad = signal<'HOLGADO' | 'POCO' | ''>('');
  /** Si está activo el filtro «solo mis favoritos». */
  protected readonly soloFavoritos = signal(false);

  // --- Estado de paginación del catálogo ---
  protected readonly tamanoPagina = TAMANO_PAGINA_CATALOGO;
  protected readonly paginaActual = signal(0);
  protected readonly totalElementos = signal(0);
  protected readonly totalPaginas = signal(0);

  /**
   * Ventana compacta de páginas visibles para el paginador (evita pintar cientos de botones
   * con catálogos grandes). Incluye siempre la primera, la última y la vecindad de la página actual.
   */
  protected readonly paginasVisibles = computed<(number | 'ellipsis')[]>(() => {
    const total = this.totalPaginas();
    const actual = this.paginaActual();
    if (total <= 7) {
      return Array.from({ length: total }, (_, indice) => indice);
    }

    const indices = new Set<number>([0, total - 1]);
    for (let i = Math.max(0, actual - 1); i <= Math.min(total - 1, actual + 1); i++) {
      indices.add(i);
    }

    const ordenados = Array.from(indices).sort((a, b) => a - b);
    const resultado: (number | 'ellipsis')[] = [];
    for (let i = 0; i < ordenados.length; i++) {
      if (i > 0 && ordenados[i] - ordenados[i - 1] > 1) {
        resultado.push('ellipsis');
      }
      resultado.push(ordenados[i]);
    }
    return resultado;
  });

  /**
   * Número de la última búsqueda lanzada. Al filtrar dinámicamente (una búsqueda por cada letra o cambio),
   * sirve para descartar respuestas que llegan tarde: solo se aplica la respuesta cuya búsqueda sigue
   * siendo la más reciente, para que una petición lenta anterior no pise a una posterior.
   */
  private contadorBusqueda = 0;

  /**
   * Qué: indica si hay algún filtro activo.
   * Para qué: distinguir, cuando no hay resultados, entre «el catálogo está vacío» y «ningún producto
   *     coincide con la búsqueda».
   * Cómo: comprueba cada criterio; basta con que uno tenga valor.
   */
  protected readonly hayFiltrosActivos = computed(
    () =>
      this.busquedaNombre().trim() !== '' ||
      this.categoriaSeleccionada() !== '' ||
      this.precioMin() !== null ||
      this.precioMax() !== null ||
      this.valoracionMin() !== null ||
      this.disponibilidad() !== '' ||
      this.soloFavoritos(),
  );

  ngOnInit(): void {
    this.cargarCategorias();
    this.cargarCatalogo();
    this.cargarFavoritos();
  }

  /**
   * Qué: carga las categorías para el desplegable de filtros.
   * Para qué: que el cliente pueda filtrar por categoría (HU-16).
   * Cómo: usa el endpoint público de categorías. Si falla, el desplegable queda vacío y el resto de filtros
   *     siguen funcionando, así que el error se ignora sin romper el catálogo.
   */
  private cargarCategorias(): void {
    this.categoriaService.listarCategoriasPublicas().subscribe({
      next: (categorias) => this.categorias.set(categorias),
      error: () => {
        // Sin categorías no se puede filtrar por categoría, pero el catálogo sigue siendo usable.
      },
    });
  }

  /**
   * Qué: reúne los filtros activos en el objeto que entiende el servicio.
   * Para qué: enviar al backend solo lo que el cliente ha elegido.
   * Cómo: lee cada signal; los valores vacíos se dejan como están y el servicio los omite de la petición.
   */
  private construirFiltros(): FiltrosCatalogo {
    const disponibilidad = this.disponibilidad();
    return {
      nombre: this.busquedaNombre(),
      categoria: this.categoriaSeleccionada(),
      precioMin: this.precioMin(),
      precioMax: this.precioMax(),
      valoracionMin: this.valoracionMin(),
      disponibilidad: disponibilidad === '' ? null : disponibilidad,
      soloFavoritos: this.soloFavoritos(),
    };
  }

  /**
   * Qué: borra todos los filtros y recarga el catálogo completo.
   * Para qué: que el cliente vuelva al catálogo sin filtros con un solo clic (botón «Quitar filtros»).
   * Cómo: reinicia cada signal a su valor vacío y relanza la búsqueda de forma dinámica.
   */
  protected limpiarFiltros(): void {
    this.busquedaNombre.set('');
    this.categoriaSeleccionada.set('');
    this.precioMin.set(null);
    this.precioMax.set(null);
    this.valoracionMin.set(null);
    this.disponibilidad.set('');
    this.soloFavoritos.set(false);
    this.filtrarDinamico();
  }

  // Nota: el filtrado es DINÁMICO. Cada control, al cambiar (incluido escribir una letra en el buscador por
  // nombre), guarda su valor y relanza la búsqueda al momento, sin depender de ningún botón «Buscar».
  // No hace falta rellenar todos los filtros: con uno basta.

  /**
   * Qué: guarda el texto de búsqueda y relanza el filtrado al escribir.
   * Para qué: que el catálogo se filtre por nombre dinámicamente, letra a letra.
   * Cómo: actualiza el signal con el valor del input y lanza una búsqueda dinámica.
   */
  protected alEscribirNombre(valor: string): void {
    this.busquedaNombre.set(valor);
    this.filtrarDinamico();
  }

  /**
   * Qué: guarda la categoría elegida y filtra al momento.
   * Para qué: filtrar el catálogo por categoría en cuanto se selecciona, sin pulsar «Buscar».
   * Cómo: actualiza el signal y lanza una búsqueda dinámica.
   */
  protected alCambiarCategoria(valor: string): void {
    this.categoriaSeleccionada.set(valor);
    this.filtrarDinamico();
  }

  /**
   * Qué: guarda un extremo del rango de precio y filtra al momento.
   * Para qué: filtrar por precio en cuanto se cambia el campo, sin pulsar «Buscar».
   * Cómo: convierte el texto a número (vacío = sin límite), actualiza el signal y lanza la búsqueda.
   */
  protected alCambiarPrecio(extremo: 'min' | 'max', valor: string): void {
    const numero = valor.trim() === '' ? null : Number(valor);
    const limpio = numero !== null && Number.isFinite(numero) ? numero : null;
    if (extremo === 'min') {
      this.precioMin.set(limpio);
    } else {
      this.precioMax.set(limpio);
    }
    this.filtrarDinamico();
  }

  /**
   * Qué: guarda la valoración mínima elegida y filtra al momento.
   * Para qué: filtrar por valoración en cuanto se selecciona, sin pulsar «Buscar».
   * Cómo: '' = cualquiera (null); en otro caso, el número de estrellas; luego lanza la búsqueda.
   */
  protected alCambiarValoracion(valor: string): void {
    this.valoracionMin.set(valor === '' ? null : Number(valor));
    this.filtrarDinamico();
  }

  /**
   * Qué: guarda la disponibilidad elegida y filtra al momento.
   * Para qué: filtrar por disponibilidad en cuanto se selecciona, sin pulsar «Buscar».
   * Cómo: guarda el valor del desplegable y lanza la búsqueda.
   */
  protected alCambiarDisponibilidad(valor: string): void {
    this.disponibilidad.set(valor === 'HOLGADO' || valor === 'POCO' ? valor : '');
    this.filtrarDinamico();
  }

  /**
   * Qué: guarda el estado del filtro «solo mis favoritos» y filtra al momento.
   * Para qué: filtrar por favoritos en cuanto se marca/desmarca, sin pulsar «Buscar».
   * Cómo: guarda el estado del interruptor y lanza la búsqueda.
   */
  protected alCambiarSoloFavoritos(activo: boolean): void {
    this.soloFavoritos.set(activo);
    this.filtrarDinamico();
  }

  protected abrirSelectorLista(producto: ProductoCatalogo): void {
    this.productoParaLista.set(producto);
  }

  protected cerrarSelectorLista(): void {
    this.productoParaLista.set(null);
    this.recargarFavoritos();
  }

  protected esFavorito(productoId: string): boolean {
    return this.favoritosService.estaEnFavoritos(productoId);
  }

  protected favoritosCargados(): boolean {
    return this.favoritosService.favoritos() !== null;
  }

  protected alternarFavorito(producto: ProductoCatalogo): void {
    if (!this.favoritosCargados() || this.favoritoGuardando()) {
      return;
    }

    this.favoritoGuardando.set(producto.id);

    this.favoritosService.alternar(producto.id).subscribe({
      next: ({ anadido }) => {
        this.favoritoGuardando.set(null);
        this.notificacionService.mostrar(
          anadido
            ? `«${producto.nombre}» se ha añadido a Favoritos.`
            : `«${producto.nombre}» se ha quitado de Favoritos.`,
        );
      },
      error: (error: HttpErrorResponse) => {
        this.favoritoGuardando.set(null);
        this.notificacionService.mostrar(this.obtenerMensajeErrorFavoritos(error), 'error');
      },
    });
  }

  private cargarFavoritos(): void {
    this.favoritosService.cargar().subscribe({
      error: () => {
        // Si falla, el corazón queda deshabilitado y el catálogo sigue siendo usable.
      },
    });
  }

  private recargarFavoritos(): void {
    // Es la misma carga: si falla, se conserva el estado local actual
    this.cargarFavoritos();
  }

  /**
   * Qué: carga el catálogo mostrando el indicador de carga a pantalla completa.
   * Para qué: la primera carga (HU-15) y el botón «Reintentar», cuando aún no hay nada que mostrar.
   * Cómo: enciende «cargando» y delega la búsqueda real en ejecutarBusqueda().
   */
  protected cargarCatalogo(): void {
    this.cargando.set(true);
    this.ejecutarBusqueda();
  }

  /**
   * Qué: relanza la búsqueda al cambiar o limpiar un filtro, volviendo siempre a la primera página (page = 0).
   * Para qué: filtrado dinámico fluido (HU-16); la rejilla actual se mantiene hasta que llegan los nuevos
   *     resultados, y se evita pedir páginas obsoletas tras cambiar criterios.
   * Cómo: reinicia paginaActual a 0 y reutiliza ejecutarBusqueda() sin tocar «cargando».
   */
  private filtrarDinamico(): void {
    this.paginaActual.set(0);
    this.ejecutarBusqueda();
  }

  /**
   * Qué: navega a una página concreta del catálogo manteniendo los filtros activos.
   * Para qué: permitir recorrer el catálogo paginado sin perder los criterios aplicados.
   * Cómo: valida el rango, actualiza paginaActual, lanza la consulta y desplaza la vista arriba.
   */
  protected irAPagina(pagina: number): void {
    if (
      !Number.isFinite(pagina) ||
      pagina < 0 ||
      pagina >= this.totalPaginas() ||
      pagina === this.paginaActual()
    ) {
      return;
    }
    this.paginaActual.set(pagina);
    this.ejecutarBusqueda();
    if (
      typeof window !== 'undefined' &&
      typeof window.scrollTo === 'function' &&
      !navigator.userAgent.includes('jsdom')
    ) {
      window.scrollTo({ top: 0, behavior: 'smooth' });
    }
  }

  /**
   * Qué: lanza la búsqueda paginada con los filtros actuales y vuelca los resultados (HU-16).
   * Para qué: motor común de la carga inicial, el filtrado dinámico y la paginación; consume la
   *     respuesta paginada (content, totalElements, totalPages) del backend.
   * Cómo: numera cada búsqueda y, al responder, solo aplica el resultado si sigue siendo la más reciente,
   *     así una respuesta lenta anterior no pisa a una posterior cuando se teclea rápido.
   */
  private ejecutarBusqueda(): void {
    this.mensajeError.set(null);
    const idBusqueda = ++this.contadorBusqueda;
    const paginaSolicitada = this.paginaActual();

    this.productoService
      .buscarEnCatalogo(this.construirFiltros(), paginaSolicitada, this.tamanoPagina)
      .subscribe({
        next: (respuesta) => {
          if (idBusqueda !== this.contadorBusqueda) {
            return;
          }
          this.productos.set(respuesta.content ?? []);
          this.totalElementos.set(respuesta.totalElements ?? 0);
          this.totalPaginas.set(respuesta.totalPages ?? 0);
          this.paginaActual.set(
            Number.isFinite(respuesta.number) ? respuesta.number : paginaSolicitada,
          );
          this.cargando.set(false);
        },
        error: (error: HttpErrorResponse) => {
          if (idBusqueda !== this.contadorBusqueda) {
            return;
          }
          this.totalElementos.set(0);
          this.totalPaginas.set(0);
          this.mensajeError.set(this.obtenerMensajeError(error));
          this.cargando.set(false);
        },
      });
  }

  /**
   * Qué: Añade una unidad del producto a la cesta de su tienda.
   * Para qué: Comprar desde el catálogo sin pasar por el detalle (HU-39).
   * Cómo: Llama a CestaService, que actualiza el contador de la cabecera; muestra un aviso de éxito o
   *     el motivo del fallo, y bloquea el botón de ese producto mientras dura la petición.
   */
  protected anadirACesta(producto: ProductoCatalogo): void {
    if (this.productoAnadiendoId() !== null) {
      return;
    }

    this.productoAnadiendoId.set(producto.id);
    this.avisoCesta.set(null);

    this.cestaService.anadirProducto(producto.id).subscribe({
      next: () => {
        this.avisoCesta.set({
          tipo: 'exito',
          texto: `«${producto.nombre}» se ha añadido a tu cesta.`,
        });
        this.productoAnadiendoId.set(null);
      },
      error: (error: HttpErrorResponse) => {
        this.avisoCesta.set({ tipo: 'error', texto: mensajeErrorCesta(error, producto.nombre) });
        if (error.status === 409) {
          this.recargarTrasAgotarse(producto.id);
        }
        this.productoAnadiendoId.set(null);
      },
    });
  }

  private recargarTrasAgotarse(productoId: string): void {
    if (!this.productos().some((producto) => producto.id === productoId)) {
      return;
    }

    const totalAnterior = this.totalElementos();
    const totalRestante = Number.isFinite(totalAnterior) ? Math.max(0, totalAnterior - 1) : 0;
    const paginasRestantes = Math.ceil(totalRestante / this.tamanoPagina);
    const ultimaPagina = Math.max(0, paginasRestantes - 1);
    const paginaActual = this.paginaActual();
    this.paginaActual.set(
      Number.isFinite(paginaActual) ? Math.max(0, Math.min(paginaActual, ultimaPagina)) : 0,
    );
    this.cargarCatalogo();
  }

  protected cerrarAviso(): void {
    this.avisoCesta.set(null);
  }

  protected urlImagen(imagen: string): string {
    if (/^https?:\/\//i.test(imagen)) {
      return imagen;
    }

    const rutaImagen = imagen.startsWith('/') ? imagen : `/imagenes/productos/${imagen}`;

    return `${URL_BACKEND}${rutaImagen}`;
  }

  private obtenerMensajeError(error: HttpErrorResponse): string {
    if (error.status === 0) {
      return 'No se pudo conectar con ESIBuy. Comprueba que el servidor esté disponible.';
    }
    if (error.status === 403) {
      return 'No tienes permisos para consultar el catálogo.';
    }

    return 'No se pudo cargar el catálogo. Inténtalo de nuevo.';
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
}
