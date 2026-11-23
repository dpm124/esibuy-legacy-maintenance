import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, ElementRef, OnInit, ViewChild, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidatorFn, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { EMPTY, catchError, forkJoin, map, of, switchMap } from 'rxjs';
import { CategoriaOpcion } from '../../types/categoria';
import { CategoriaService } from '../../services/tienda/categoria.service';
import {
  DatosModificarProducto,
  ProductoDetalleVendedor,
  ProductoService
} from '../../services/tienda/producto';
import { URL_API } from '../../services/comunes/api.config';
import { descuentosNoSuperanElMaximo } from '../../utils/producto.validators';
import { mensajeErrorImagenServidor, validarImagenSeleccionada } from '../../utils/imagen-subida';

const stockEntero: ValidatorFn = (control: AbstractControl) =>
  control.value === null || Number.isInteger(Number(control.value)) ? null : { entero: true };

@Component({
  selector: 'app-editar-producto',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink],
  templateUrl: './editar-producto.html',
  styleUrls: ['./editar-producto.scss', '../vendedor-productos/crear-producto.scss'],
})
export class EditarProducto implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly ruta = inject(ActivatedRoute);
  private readonly destroyRef = inject(DestroyRef);
  private readonly categoriaService = inject(CategoriaService);
  private readonly productoService = inject(ProductoService);

  protected idProducto = '';
  protected categorias: CategoriaOpcion[] = [];
  protected cargando = true;
  protected guardando = false;
  protected productoCargado = false;
  protected enviado = false;
  protected mensajeError = '';
  protected mensajeExito = '';
  @ViewChild('archivoImagen')
  private archivoImagenInput?: ElementRef<HTMLInputElement>;

  protected imagenActual: string | null = null;
  protected urlImagenActual: string | null = null;
  protected imagenSeleccionada: File | null = null;
  protected mensajeErrorImagen = '';

  protected readonly formulario = this.fb.group({
    nombre: ['', [Validators.required, Validators.maxLength(200)]],
    categorias: this.fb.nonNullable.control<string[]>([], Validators.required),
    descripcion: ['', Validators.maxLength(2000)],
    precio: [null as number | null, [Validators.required, Validators.min(0)]],
    stock: [0 as number | null, [Validators.required, Validators.min(0), Validators.max(2147483647), stockEntero]],
    descuento: [null as number | null, [Validators.min(0), Validators.max(100)]],
    descuentoPremium: [null as number | null, [Validators.min(0), Validators.max(100)]],
    disponible: [true],
    soloPremium: [false],
  }, { validators: descuentosNoSuperanElMaximo });

  ngOnInit(): void {
    this.ruta.paramMap.pipe(
      map((parametros) => parametros.get('id')),
      switchMap((id) => {
        if (!id) {
          this.cargando = false;
          this.mensajeError = 'No se ha indicado qué producto modificar.';
          return EMPTY;
        }

        this.idProducto = id;
        this.cargando = true;
        this.mensajeError = '';
        return forkJoin({
          producto: this.productoService.obtenerDetalleVendedor(id),
          categorias: this.categoriaService.listarCategoriasPublicas(),
        }).pipe(
          catchError((error: HttpErrorResponse) => {
            this.mensajeError = this.obtenerMensajeError(error);
            this.cargando = false;
            return EMPTY;
          }),
        );
      }),
      takeUntilDestroyed(this.destroyRef),
    ).subscribe(({ producto, categorias }) => {
      this.inicializarFormulario(producto, categorias);
    });
  }

  protected cambiarCategoria(id: string, evento: Event): void {
    const marcado = (evento.target as HTMLInputElement).checked;
    const control = this.formulario.controls.categorias;
    const seleccionadas = new Set(control.value);

    if (marcado) {
      seleccionadas.add(id);
    } else {
      seleccionadas.delete(id);
    }

    control.setValue([...seleccionadas]);
    control.markAsTouched();
  }

  protected ajustarDisponibilidadPorStock(evento: Event): void {
    const stock = Number((evento.target as HTMLInputElement).value);
    this.actualizarControlDisponibilidad(stock);
  }

  protected campoInvalido(campo: keyof typeof this.formulario.controls): boolean {
    const control = this.formulario.controls[campo];
    return control.invalid && (control.touched || this.enviado);
  }

  protected descuentosExcesivos(): boolean {
    const estandar = this.formulario.controls.descuento;
    const premium = this.formulario.controls.descuentoPremium;
    return this.formulario.hasError('descuentosExcesivos')
      && (estandar.touched || premium.touched || this.enviado);
  }

  protected guardar(): void {
    this.enviado = true;
    this.mensajeError = '';
    this.mensajeExito = '';

    if (
      this.formulario.invalid ||
      this.cargando ||
      this.guardando ||
      this.mensajeErrorImagen
    ) {
      this.formulario.markAllAsTouched();
      return;
    }

    const valores = this.formulario.getRawValue();

    const datos: DatosModificarProducto = {
      nombre: (valores.nombre ?? '').trim(),
      categorias: valores.categorias,
      descripcion: (valores.descripcion ?? '').trim() || null,
      precio: valores.precio!,
      stock: valores.stock!,
      descuento: valores.descuento,
      descuentoPremium: valores.descuentoPremium,
      disponible: valores.stock! > 0 && (valores.disponible ?? false),
      soloPremium: valores.soloPremium ?? false,
    };

    this.guardando = true;
    let datosGuardados = false;

    this.productoService.modificarProducto(this.idProducto, datos).pipe(
      switchMap((producto) => {
        datosGuardados = true;

        const imagen = this.imagenSeleccionada;

        return imagen
          ? this.productoService.cambiarImagenProducto(this.idProducto, imagen)
          : of(producto);
      }),
      takeUntilDestroyed(this.destroyRef)
    ).subscribe({
      next: (producto) => {
        this.guardando = false;
        this.inicializarFormulario(producto, this.categorias);
        this.limpiarImagenSeleccionada();
        this.mensajeExito = 'Los cambios se han guardado correctamente.';
      },
      error: (error: HttpErrorResponse) => {
        this.guardando = false;

        this.mensajeError = datosGuardados
          ? 'Los datos se han guardado, pero no se pudo actualizar la imagen. ' +
            this.obtenerMensajeError(error)
          : this.obtenerMensajeError(error);
      },
    });
  }

  private inicializarFormulario(producto: ProductoDetalleVendedor, categorias: CategoriaOpcion[]): void {
    const idsCategorias = producto.idsCategorias ?? [];
    const nombresPorId = new Map(
      idsCategorias.map((id, indice) => [id, producto.categorias[indice] ?? 'Categoría actual']),
    );
    const categoriasFaltantes = idsCategorias
      .filter((id) => !categorias.some((categoria) => categoria.id === id))
      .map((id) => ({ id, nombre: nombresPorId.get(id) ?? 'Categoría actual' }));

    this.categorias = [...categorias, ...categoriasFaltantes];
    this.imagenActual = producto.imagen;
    this.urlImagenActual = this.resolverUrlImagen(producto.imagen);
    this.formulario.setValue({
      nombre: producto.nombre,
      categorias: idsCategorias,
      descripcion: producto.descripcion ?? '',
      precio: producto.precio,
      stock: producto.stock,
      descuento: producto.descuento,
      descuentoPremium: producto.descuentoPremium,
      disponible: producto.disponible && producto.stock > 0,
      soloPremium: producto.soloPremium,
    });
    this.actualizarControlDisponibilidad(producto.stock);
    this.formulario.markAsPristine();
    this.enviado = false;
    this.productoCargado = true;
    this.cargando = false;
  }

  private actualizarControlDisponibilidad(stock: number): void {
    const disponible = this.formulario.controls.disponible;
    if (stock <= 0) {
      disponible.setValue(false);
      disponible.disable();
    } else {
      disponible.enable();
    }
  }

  private obtenerMensajeError(error: HttpErrorResponse): string {
    if (error.status === 0) {
      return 'No se pudo conectar con ESIBuy. Comprueba que el servidor esté disponible.';
    }
    if (error.status === 403) {
      return 'No tienes permisos para modificar productos.';
    }
    if (error.status === 404) {
      return 'No se encontró el producto o no pertenece a tu cuenta.';
    }

    return mensajeErrorImagenServidor(error)
      ?? error.error?.mensaje
      ?? 'No se pudo guardar el producto. Revisa los datos e inténtalo de nuevo.';
  }

  protected async seleccionarImagen(evento: Event): Promise<void> {
    const entrada = evento.target as HTMLInputElement;
    const archivo = entrada.files?.[0] ?? null;

    this.imagenSeleccionada = null;
    this.mensajeErrorImagen = '';

    if (!archivo) {
      return;
    }

    // Comprueba tipo, tamaño y firma binaria: un ejecutable renombrado a .png no pasa.
    const errorImagen = await validarImagenSeleccionada(archivo);

    if (errorImagen) {
      this.mensajeErrorImagen = errorImagen;
      entrada.value = '';
      return;
    }

    this.imagenSeleccionada = archivo;
  }

  private resolverUrlImagen(ruta: string | null): string | null {
    if (!ruta) {
      return null;
    }

    if (/^https?:\/\//i.test(ruta)) {
      return ruta;
    }

    const origenBackend = URL_API.replace(/\/api\/?$/, '');

    return `${origenBackend}${ruta.startsWith('/') ? '' : '/'}${ruta}`;
  }

  private limpiarImagenSeleccionada(): void {
    this.imagenSeleccionada = null;
    this.mensajeErrorImagen = '';

    if (this.archivoImagenInput) {
      this.archivoImagenInput.nativeElement.value = '';
    }
  }
}
