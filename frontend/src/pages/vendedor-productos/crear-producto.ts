import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit, inject, output } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { CategoriaOpcion } from '../../types/categoria';
import { CategoriaService } from '../../services/tienda/categoria.service';
import { DatosCrearProducto, ProductoService } from '../../services/tienda/producto';
import { VentanaModalComponent } from '../../components/ventana-modal/ventana-modal.component';
import { descuentosNoSuperanElMaximo } from '../../utils/producto.validators';

@Component({
  selector: 'app-crear-producto',
  standalone: true,
  imports: [ReactiveFormsModule, VentanaModalComponent],
  templateUrl: './crear-producto.html',
  styleUrl: './crear-producto.scss'
})
export class CrearProducto implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly categoriaService = inject(CategoriaService);
  private readonly productoService = inject(ProductoService);

  readonly cerrar = output<void>();
  readonly productoCreado = output<void>();

  protected categorias: CategoriaOpcion[] = [];
  protected cargandoCategorias = true;
  protected cargando = false;
  protected enviado = false;
  protected errorCategorias = '';
  protected mensajeError = '';

  protected imagenSeleccionada: File | null = null;
  protected mensajeErrorImagen = '';

  private readonly TAMANO_MAXIMO_IMAGEN = 2 * 1024 * 1024;

  protected readonly formulario = this.fb.group({
    nombre: ['', [Validators.required, Validators.maxLength(200)]],
    categorias: this.fb.nonNullable.control<string[]>([], Validators.required),
    descripcion: ['', Validators.maxLength(2000)],
    precio: [null as number | null, [Validators.required, Validators.min(0)]],
    stock: [0, [Validators.min(0)]],
    descuento: [null as number | null, [Validators.min(0), Validators.max(100)]],
    descuentoPremium: [null as number | null, [Validators.min(0), Validators.max(100)]],
    disponible: [{ value: 'false', disabled: true }, Validators.required],
    soloPremium: [false]
  }, { validators: descuentosNoSuperanElMaximo });

  ngOnInit(): void {
    this.categoriaService.listarCategoriasPublicas().subscribe({
      next: (categorias) => {
        this.categorias = categorias;
        this.cargandoCategorias = false;
      },
      error: () => {
        this.errorCategorias = 'No se pudieron cargar las categorías. Inténtalo de nuevo.';
        this.cargandoCategorias = false;
      }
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

  protected campoInvalido(campo: keyof typeof this.formulario.controls): boolean {
    const control = this.formulario.controls[campo];
    return control.invalid && (control.touched || this.enviado);
  }

  ajustarDisponibilidadPorStock(evento: Event): void {
    const stock = Number((evento.target as HTMLInputElement).value);
    const disponible = this.formulario.controls.disponible;
    if (stock <= 0) {
      disponible.setValue('false');
      disponible.disable();
    } else {
      disponible.enable();
    }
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

    if (this.formulario.invalid) {
      this.formulario.markAllAsTouched();
      return;
    }

    if (!this.imagenSeleccionada) {
      this.mensajeErrorImagen =
        'Debes seleccionar una imagen del producto.';
      return;
    }

    const valores = this.formulario.getRawValue();
    const datos: DatosCrearProducto = {
      nombre: valores.nombre?.trim() ?? '',
      categorias: valores.categorias,
      descripcion: this.textoOpcional(valores.descripcion),
      precio: valores.precio!,
      stock: valores.stock ?? 0,
      descuento: valores.descuento,
      descuentoPremium: valores.descuentoPremium,
      disponible: valores.disponible === 'true',
      soloPremium: valores.soloPremium ?? false
    };

    this.cargando = true;
    this.productoService.crearProducto(datos, this.imagenSeleccionada).subscribe({
      next: () => {
        this.cargando = false;
        this.productoCreado.emit();
      },
      error: (error: HttpErrorResponse) => {
        this.cargando = false;
        this.mensajeError = this.obtenerMensajeError(error);
      }
    });
  }

  /**
   * Quita los espacios del texto y devuelve null si queda vacío (el campo es opcional).
   * No vale cambiarlo por ??: una cadena vacía no es null ni undefined y se enviaría '' en vez de null.
   */
  private textoOpcional(valor: string | null | undefined): string | null {
    const limpio = valor?.trim();
    if (!limpio) {
      return null;
    }
    return limpio;
  }

  private obtenerMensajeError(error: HttpErrorResponse): string {
    if (error.status === 0) {
      return 'No se pudo conectar con ESIBuy. Comprueba que el servidor esté disponible.';
    }
    if (error.status === 403) {
      return 'No tienes permisos para crear productos.';
    }

    return error.error?.mensaje ?? 'No se pudo crear el producto. Revisa los datos e inténtalo de nuevo.';
  }

  protected seleccionarImagen(evento: Event): void {
    const input = evento.target as HTMLInputElement;
    const archivo = input.files?.[0] ?? null;

    this.imagenSeleccionada = null;
    this.mensajeErrorImagen = '';

    if (!archivo) {
      return;
    }

    const formatosPermitidos = ['image/jpeg', 'image/png'];

    if (!formatosPermitidos.includes(archivo.type)) {
      this.mensajeErrorImagen =
        'Solo se permiten imágenes JPG o PNG.';
      input.value = '';
      return;
    }

    if (archivo.size > this.TAMANO_MAXIMO_IMAGEN) {
      this.mensajeErrorImagen =
        'La imagen no puede superar los 2 MiB.';
      input.value = '';
      return;
    }

    this.imagenSeleccionada = archivo;
  }
}