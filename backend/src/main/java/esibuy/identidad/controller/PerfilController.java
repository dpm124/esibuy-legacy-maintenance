package esibuy.identidad.controller;

import java.security.Principal;
import java.util.Set;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import esibuy.identidad.dto.ActualizarFactorDto;
import esibuy.identidad.dto.ActualizarSeguridadDto;
import esibuy.identidad.dto.CategoriasFavoritasPeticionDTO;
import esibuy.identidad.dto.ConfiguracionSeguridadDto;
import esibuy.identidad.dto.ModificarPerfilPeticion;
import esibuy.identidad.dto.PerfilClienteDto;
import esibuy.identidad.service.PerfilService;
import jakarta.validation.Valid;

/**
 * HU-03, HU-35 y HDU 48.1: perfil del cliente autenticado. Solo hay rutas "del propio
 * usuario": el id sale de la sesión (token JWT / Principal), de modo que un cliente nunca puede
 * consultar ni cambiar el perfil de otra persona. Restringido exclusivamente al rol CLIENTE.
 */
@RestController
@RequestMapping("/api/perfil")
public class PerfilController {

    private final PerfilService perfilService;

    public PerfilController(PerfilService perfilService) {
        this.perfilService = perfilService;
    }

    /**
     * Qué: Endpoint GET /api/perfil: devuelve el perfil del cliente autenticado.
     * Para qué: Alimentar la página "Mi perfil" (HU-03).
     * Cómo: Exige rol CLIENTE y usa el id de la sesión (Principal), de modo que
     * nadie consulta el perfil de otra persona.
     */
    @GetMapping
    @PreAuthorize("hasRole('CLIENTE')")
    public PerfilClienteDto obtenerPerfil(Principal cliente) {
        return perfilService.obtenerPerfil(cliente.getName());
    }

    /**
     * Qué: Endpoint PUT /api/perfil: modifica el perfil del cliente autenticado.
     * Para qué: Guardar los cambios de la página "Mi perfil" (HU-35).
     * Cómo: Valida el cuerpo con @Valid, exige rol CLIENTE y delega en
     * PerfilService con el id de la
     * sesión.
     */
    @PutMapping
    @PreAuthorize("hasRole('CLIENTE')")
    public PerfilClienteDto modificarPerfil(@Valid @RequestBody ModificarPerfilPeticion peticion,
            Principal cliente) {
        return perfilService.modificarPerfil(cliente.getName(), peticion);
    }

    /**
     * Qué: Endpoint PATCH /api/perfil: modifica parcialmente el perfil del cliente autenticado (HDU 329 / Tarea 330).
     * Para qué: Blindar cualquier vía de edición de perfil contra escalada no autorizada a Premium.
     */
    @PatchMapping
    @PreAuthorize("hasRole('CLIENTE')")
    public PerfilClienteDto modificarPerfilPatch(@Valid @RequestBody ModificarPerfilPeticion peticion,
            Principal cliente) {
        return perfilService.modificarPerfil(cliente.getName(), peticion);
    }

    /**
     * Qué: Endpoint POST /api/perfil/suscripcion: alta oficial en el servicio Premium (HDU 329 / Tarea 330).
     * Para qué: Permitir al cliente activar su suscripción Premium a través del flujo oficial de la tienda.
     * Cómo: Exige rol CLIENTE y delega en perfilService.suscribirPremium con el id de la sesión.
     */
    @PostMapping("/suscripcion")
    @PreAuthorize("hasRole('CLIENTE')")
    public PerfilClienteDto suscribirPremium(Principal cliente) {
        return perfilService.suscribirPremium(cliente.getName());
    }

    /**
     * Qué: Endpoint GET /api/perfil/categorias-favoritas: consulta las categorías favoritas activas (HDU 288 / Tarea 308).
     * Para qué: Permitir al cliente autenticado visualizar sus categorías favoritas activas.
     * Cómo: Exige rol CLIENTE mediante @PreAuthorize("hasRole('CLIENTE')"), extrae el id del cliente del token
     *       mediante @AuthenticationPrincipal y delega en PerfilService.
     */
    @GetMapping("/categorias-favoritas")
    @PreAuthorize("hasRole('CLIENTE')")
    public Set<String> obtenerCategoriasFavoritas(Principal cliente) {
        return perfilService.obtenerCategoriasFavoritas(cliente.getName());
    }

    /**
     * Qué: Endpoint DELETE /api/perfil/categorias-favoritas/{categoria}: elimina una categoría favorita (HDU 48.3).
     * Para qué: Permitir al cliente quitar una categoría de sus favoritas de forma atómica.
     * Cómo: Exige rol CLIENTE mediante @PreAuthorize("hasRole('CLIENTE')"), extrae el id del cliente de la sesión
     *       y delega en PerfilService.
     */
    @DeleteMapping("/categorias-favoritas/{categoria}")
    @PreAuthorize("hasRole('CLIENTE')")
    public Set<String> eliminarCategoriaFavorita(@PathVariable String categoria, Principal cliente) {
        return perfilService.eliminarCategoriaFavorita(cliente.getName(), categoria);
    }

    /**
     * Qué: Endpoint PUT /api/perfil/categorias-favoritas: actualiza las categorías favoritas (HDU 48.1).
     * Para qué: Guardar la selección de categorías de interés para alertas personalizadas.
     * Cómo: Valida el cuerpo, exige rol CLIENTE mediante @PreAuthorize("hasRole('CLIENTE')"),
     *       extrae el usuario directamente del token JWT (@AuthenticationPrincipal) y delega en PerfilService.
     */
    @PutMapping("/categorias-favoritas")
    @PreAuthorize("hasRole('CLIENTE')")
    public Set<String> actualizarCategoriasFavoritasPut(
            @Valid @RequestBody CategoriasFavoritasPeticionDTO peticion,
            @AuthenticationPrincipal String idCliente) {
        return perfilService.actualizarCategoriasFavoritas(idCliente, peticion.categoriasFavoritas());
    }

    /**
     * Qué: Endpoint PATCH /api/perfil/categorias-favoritas: actualiza las categorías favoritas (HDU 48.1).
     * Para qué: Permitir actualización de las categorías favoritas.
     * Cómo: Exige rol CLIENTE mediante @PreAuthorize("hasRole('CLIENTE')") y extrae usuario con @AuthenticationPrincipal.
     */
    @PatchMapping("/categorias-favoritas")
    @PreAuthorize("hasRole('CLIENTE')")
    public Set<String> actualizarCategoriasFavoritasPatch(
            @Valid @RequestBody CategoriasFavoritasPeticionDTO peticion,
            @AuthenticationPrincipal String idCliente) {
        return perfilService.actualizarCategoriasFavoritas(idCliente, peticion.categoriasFavoritas());
    }

    /**
     * Qué: Endpoint GET /api/perfil/seguridad: consulta la configuración de 2FA y 3FA del cliente autenticado.
     * Para qué: Visualizar en "Mi cuenta" el estado de los factores adicionales (HDU 367 / Tarea 372).
     * Cómo: Exige rol CLIENTE mediante @PreAuthorize("hasRole('CLIENTE')"), extrae el id del token/sesión y delega en PerfilService.
     */
    @GetMapping("/seguridad")
    @PreAuthorize("hasRole('CLIENTE')")
    public ConfiguracionSeguridadDto obtenerConfiguracionSeguridad(Principal cliente) {
        return perfilService.obtenerConfiguracionSeguridad(cliente.getName());
    }

    /**
     * Qué: Endpoint PATCH /api/perfil/seguridad/2fa: conmuta el estado de 2FA del cliente.
     * Para qué: Permitir activar o desactivar voluntariamente el segundo factor sin borrado físico.
     * Cómo: Exige rol CLIENTE mediante @PreAuthorize("hasRole('CLIENTE')") y actualiza en MongoDB.
     */
    @PatchMapping("/seguridad/2fa")
    @PreAuthorize("hasRole('CLIENTE')")
    public ConfiguracionSeguridadDto conmutarSegundoFactor(
            @RequestBody ActualizarFactorDto peticion,
            Principal cliente) {
        return perfilService.conmutarSegundoFactor(cliente.getName(), peticion.activo());
    }

    /**
     * Qué: Endpoint PUT /api/perfil/seguridad/2fa: conmuta el estado de 2FA del cliente.
     * Para qué: Compatibilidad con PUT para activación/desactivación de 2FA.
     * Cómo: Exige rol CLIENTE mediante @PreAuthorize("hasRole('CLIENTE')") y actualiza en MongoDB.
     */
    @PutMapping("/seguridad/2fa")
    @PreAuthorize("hasRole('CLIENTE')")
    public ConfiguracionSeguridadDto conmutarSegundoFactorPut(
            @RequestBody ActualizarFactorDto peticion,
            Principal cliente) {
        return perfilService.conmutarSegundoFactor(cliente.getName(), peticion.activo());
    }

    /**
     * Qué: Endpoint PATCH /api/perfil/seguridad/3fa: conmuta el estado de 3FA del cliente.
     * Para qué: Permitir activar o desactivar voluntariamente el tercer factor sin borrado físico.
     * Cómo: Exige rol CLIENTE mediante @PreAuthorize("hasRole('CLIENTE')") y actualiza en MongoDB.
     */
    @PatchMapping("/seguridad/3fa")
    @PreAuthorize("hasRole('CLIENTE')")
    public ConfiguracionSeguridadDto conmutarTercerFactor(
            @RequestBody ActualizarFactorDto peticion,
            Principal cliente) {
        return perfilService.conmutarTercerFactor(cliente.getName(), peticion.activo());
    }

    /**
     * Qué: Endpoint PUT /api/perfil/seguridad/3fa: conmuta el estado de 3FA del cliente.
     * Para qué: Compatibilidad con PUT para activación/desactivación de 3FA.
     * Cómo: Exige rol CLIENTE mediante @PreAuthorize("hasRole('CLIENTE')") y actualiza en MongoDB.
     */
    @PutMapping("/seguridad/3fa")
    @PreAuthorize("hasRole('CLIENTE')")
    public ConfiguracionSeguridadDto conmutarTercerFactorPut(
            @RequestBody ActualizarFactorDto peticion,
            Principal cliente) {
        return perfilService.conmutarTercerFactor(cliente.getName(), peticion.activo());
    }

    /**
     * Qué: Endpoint PATCH /api/perfil/seguridad: actualiza la configuración de seguridad.
     * Para qué: Modificar de forma independiente uno o ambos factores (2FA y 3FA).
     * Cómo: Exige rol CLIENTE mediante @PreAuthorize("hasRole('CLIENTE')") y actualiza en MongoDB.
     */
    @PatchMapping("/seguridad")
    @PreAuthorize("hasRole('CLIENTE')")
    public ConfiguracionSeguridadDto actualizarConfiguracionSeguridad(
            @RequestBody ActualizarSeguridadDto peticion,
            Principal cliente) {
        return perfilService.actualizarConfiguracionSeguridad(cliente.getName(), peticion);
    }

    /**
     * Qué: Endpoint PUT /api/perfil/seguridad: actualiza la configuración de seguridad.
     * Para qué: Modificar de forma independiente uno o ambos factores (2FA y 3FA).
     * Cómo: Exige rol CLIENTE mediante @PreAuthorize("hasRole('CLIENTE')") y actualiza en MongoDB.
     */
    @PutMapping("/seguridad")
    @PreAuthorize("hasRole('CLIENTE')")
    public ConfiguracionSeguridadDto actualizarConfiguracionSeguridadPut(
            @RequestBody ActualizarSeguridadDto peticion,
            Principal cliente) {
        return perfilService.actualizarConfiguracionSeguridad(cliente.getName(), peticion);
    }
}
