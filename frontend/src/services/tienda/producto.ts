import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { map, Observable } from 'rxjs';
import type { PaginaRespuesta } from '../../types/pagina-respuesta';
import { URL_API } from '../comunes/api.config';

export type { PaginaRespuesta };

export interface ProductoResumen {
  id: string;
  nombre: string;
  precio: number;
  stock: number;
  disponible: boolean;
  imagen: string | null;
}

export interface ProductoDetalle {
  id: string;
  nombre: string;
  descripcion: string | null;
  precio: number;
  imagen: string | null;
  categorias: string[];
  pocoStock: boolean;
  requierePremium: boolean;
}

export function estaDisponibleParaVenta(producto: { stock?: number; disponible?: boolean }): boolean {
  return producto.disponible !== false && (producto.stock === undefined || producto.stock > 0);
}

export interface ProductoDetalleVendedor {
  id: string;
  nombre: string;
  descripcion: string | null;
  precio: number;
  descuento: number | null;
  descuentoPremium: number | null;
  imagen: string | null;
  categorias: string[];
  idsCategorias: string[];
  stock: number;
  disponible: boolean;
  soloPremium: boolean;
  fechaCreacion: string | null;
}

export interface ProductoCatalogo {
  id: string;
  nombre: string;
  precio: number;
  imagen: string | null;
  categorias: string[];
  pocoStock: boolean;
  requierePremium: boolean;
  /** Media de estrellas (1 decimal); null si todavía no tiene valoraciones. */
  mediaValoracion: number | null;
}

export const TAMANO_PAGINA_CATALOGO = 12;

export interface ProductoAdminResumen extends ProductoResumen {
  vendedorId: string;
  nombreVendedor: string;
  emailVendedor: string;
  estadoVendedor: string;
}

export interface DatosProducto {
  nombre: string;
  categorias: string[];
  descripcion: string | null;
  precio: number;
  stock: number;
  descuento: number | null;
  descuentoPremium: number | null;
  imagen: string | null;
  disponible: boolean;
  soloPremium: boolean;
}

export type DatosCrearProducto = Omit<DatosProducto, 'imagen'>;
export type DatosModificarProducto = Omit<DatosProducto, 'imagen'>;

export interface FiltrosProductosAdmin {
  disponible?: boolean;
  estadoVendedor?: string;
  nombreVendedor?: string;
  busqueda?: string;
}

/**
 * HU-16: criterios con los que el cliente busca y filtra el catálogo.
 * Cualquier campo vacío (undefined, null o cadena en blanco) significa que ese filtro no se aplica.
 */
export interface FiltrosCatalogo {
  /** Texto a buscar dentro del nombre del producto. */
  nombre?: string;
  /** Nombre de la categoría por la que filtrar. */
  categoria?: string;
  /** Precio mínimo incluido. */
  precioMin?: number | null;
  /** Precio máximo incluido. */
  precioMax?: number | null;
  /** Valoración media mínima en estrellas (1 a 5). */
  valoracionMin?: number | null;
  /** 'HOLGADO' (sin aviso de poco stock) o 'POCO' (con el aviso «¡Poco stock!»). */
  disponibilidad?: 'HOLGADO' | 'POCO' | null;
  /** true para mostrar únicamente los favoritos del cliente. */
  soloFavoritos?: boolean;
}

@Injectable({
  providedIn: 'root',
})
export class ProductoService {
  // El vendedor se identifica por el token de su sesión (lo añade el interceptor de autenticación)
  private readonly URL_MIS_PRODUCTOS = `${URL_API}/productos/mis-productos`;
  private readonly URL_PRODUCTOS = `${URL_API}/productos`;

  private readonly URL_PRODUCTOS_ADMIN = `${URL_API}/admin/productos`;

  private readonly http = inject(HttpClient);

  obtenerMisProductos(): Observable<ProductoResumen[]> {
    return this.http.get<ProductoResumen[]>(this.URL_MIS_PRODUCTOS).pipe(
      map((productos) => productos.map((producto) => ({
        ...producto,
        disponible: estaDisponibleParaVenta(producto),
      }))),
    );
  }

  obtenerCatalogo(
    page = 0,
    size = TAMANO_PAGINA_CATALOGO,
  ): Observable<PaginaRespuesta<ProductoCatalogo>> {
    const params = new HttpParams().set('page', page).set('size', size);
    return this.http.get<PaginaRespuesta<ProductoCatalogo>>(`${this.URL_PRODUCTOS}/catalogo`, {
      params,
    });
  }

  /**
   * Qué: busca y filtra el catálogo del cliente de forma paginada (HU-16).
   * Para qué: pedir al backend solo la página solicitada de los productos que cumplen los criterios elegidos.
   * Cómo: añade page, size y únicamente los filtros que tienen valor a la URL y llama a
   *     GET /api/productos/catalogo/buscar. El cliente se identifica por el token de su sesión,
   *     que añade el interceptor de autenticación.
   *
   * @param filtros criterios de búsqueda y filtrado
   * @param page número de página (base 0)
   * @param size tamaño de página
   * @returns página de productos que cumplen los criterios junto con sus metadatos
   */
  buscarEnCatalogo(
    filtros: FiltrosCatalogo,
    page = 0,
    size = TAMANO_PAGINA_CATALOGO,
  ): Observable<PaginaRespuesta<ProductoCatalogo>> {
    const pagina = Number.isFinite(page) ? Math.max(0, Math.trunc(page)) : 0;
    let params = new HttpParams().set('page', pagina).set('size', size);

    if (filtros.nombre?.trim()) {
      params = params.set('nombre', filtros.nombre.trim());
    }
    if (filtros.categoria?.trim()) {
      params = params.set('categoria', filtros.categoria.trim());
    }
    if (filtros.precioMin !== undefined && filtros.precioMin !== null) {
      params = params.set('precioMin', filtros.precioMin);
    }
    if (filtros.precioMax !== undefined && filtros.precioMax !== null) {
      params = params.set('precioMax', filtros.precioMax);
    }
    if (filtros.valoracionMin !== undefined && filtros.valoracionMin !== null) {
      params = params.set('valoracionMin', filtros.valoracionMin);
    }
    if (filtros.disponibilidad) {
      params = params.set('disponibilidad', filtros.disponibilidad);
    }
    if (filtros.soloFavoritos) {
      params = params.set('soloFavoritos', true);
    }

    return this.http.get<PaginaRespuesta<ProductoCatalogo>>(
      `${this.URL_PRODUCTOS}/catalogo/buscar`,
      { params },
    );
  }

  obtenerDetalleCatalogo(id: string): Observable<ProductoDetalle> {
    return this.http.get<ProductoDetalle>(
      `${this.URL_PRODUCTOS}/catalogo/${encodeURIComponent(id)}`,
    );
  }

  obtenerDetalleVendedor(id: string): Observable<ProductoDetalleVendedor> {
    return this.http.get<ProductoDetalleVendedor>(
      `${this.URL_MIS_PRODUCTOS}/${encodeURIComponent(id)}`,
    );
  }

  modificarProducto(
    id: string,
    datos: DatosModificarProducto,
  ): Observable<ProductoDetalleVendedor> {
    return this.http.put<ProductoDetalleVendedor>(
      `${this.URL_MIS_PRODUCTOS}/${encodeURIComponent(id)}`,
      datos,
    );
  }

  cambiarImagenProducto(id: string, imagen: File): Observable<ProductoDetalleVendedor> {
    const formData = new FormData();
    formData.append('imagen', imagen, imagen.name);

    return this.http.post<ProductoDetalleVendedor>(
      `${this.URL_MIS_PRODUCTOS}/${encodeURIComponent(id)}/imagen`,
      formData,
    );
  }

  cambiarDisponibilidad(id: string, disponible: boolean): Observable<void> {
    return this.http.patch<void>(
      `${this.URL_MIS_PRODUCTOS}/${encodeURIComponent(id)}/disponibilidad`,
      { disponible },
    );
  }

  crearProducto(datos: DatosCrearProducto, imagen: File): Observable<{ nombre: string }> {
    const formData = new FormData();

    formData.append(
      'datos',
      new Blob([JSON.stringify(datos)], {
        type: 'application/json',
      }),
    );

    formData.append('imagen', imagen, imagen.name);

    return this.http.post<{ nombre: string }>(this.URL_PRODUCTOS, formData);
  }

  obtenerProductosDeVendedores(
    filtros: FiltrosProductosAdmin = {},
    page = 0,
    size = TAMANO_PAGINA_CATALOGO,
    sort = 'producto,asc',
  ): Observable<PaginaRespuesta<ProductoAdminResumen>> {
    let params = new HttpParams().set('page', page).set('size', size).set('sort', sort);

    if (filtros.disponible !== undefined) {
      params = params.set('disponible', filtros.disponible);
    }

    if (filtros.estadoVendedor?.trim()) {
      params = params.set('estadoVendedor', filtros.estadoVendedor.trim());
    }

    if (filtros.nombreVendedor?.trim()) {
      params = params.set('nombreVendedor', filtros.nombreVendedor.trim());
    }
    if (filtros.busqueda?.trim()) {
      params = params.set('busqueda', filtros.busqueda.trim());
    }

    return this.http.get<PaginaRespuesta<ProductoAdminResumen>>(this.URL_PRODUCTOS_ADMIN, {
      params,
    });
  }
}
