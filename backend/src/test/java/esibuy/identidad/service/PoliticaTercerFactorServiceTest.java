
package esibuy.identidad.service;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import esibuy.identidad.model.EstadoUsuario;
import esibuy.identidad.model.RolUsuario;
import esibuy.identidad.model.Usuario;

/**
 * Pruebas de la política del tercer factor MFA.
 */
class PoliticaTercerFactorServiceTest {

    private PoliticaTercerFactorService servicio;

    @BeforeEach
    void preparar() {
        servicio = new PoliticaTercerFactorService();
    }

    @Test
    void administradorSiempreDebeVerificarCorreo() {
        Usuario usuario = crearUsuario(RolUsuario.ADMIN, false);

        assertTrue(servicio.requiereTercerFactor(usuario));
    }

    @Test
    void administradorNoPuedeDesactivarTercerFactor() {
        Usuario usuario = crearUsuario(RolUsuario.ADMIN, true);

        assertTrue(servicio.requiereTercerFactor(usuario));

        usuario.setTercerFactorCorreoHabilitado(false);

        assertTrue(servicio.requiereTercerFactor(usuario));
    }

    @Test
    void clientePuedeActivarTercerFactor() {
        Usuario usuario = crearUsuario(RolUsuario.CLIENTE, true);

        assertTrue(servicio.requiereTercerFactor(usuario));
    }

    @Test
    void clientePuedeNoTenerTercerFactor() {
        Usuario usuario = crearUsuario(RolUsuario.CLIENTE, false);

        assertFalse(servicio.requiereTercerFactor(usuario));
    }

    @Test
    void vendedorSiempreDebeVerificarCorreo() {
        Usuario usuario = crearUsuario(RolUsuario.VENDEDOR, false);

        assertTrue(servicio.requiereTercerFactor(usuario));
    }

    @Test
    void vendedorNoPuedeDesactivarTercerFactor() {
        Usuario usuario = crearUsuario(RolUsuario.VENDEDOR, true);

        assertTrue(servicio.requiereTercerFactor(usuario));

        usuario.setTercerFactorCorreoHabilitado(false);

        assertTrue(servicio.requiereTercerFactor(usuario));
    }

    @Test
    void debeRechazarUsuarioInactivo() {
        Usuario usuario = crearUsuario(RolUsuario.CLIENTE, false);
        usuario.setEstado(EstadoUsuario.INACTIVO);

        assertThrows(IllegalArgumentException.class,
                () -> servicio.requiereTercerFactor(usuario));
    }

    @Test
    void debeRechazarUsuarioSinRol() {
        Usuario usuario = crearUsuario(RolUsuario.CLIENTE, false);
        usuario.setRol(null);

        assertThrows(IllegalArgumentException.class,
                () -> servicio.requiereTercerFactor(usuario));
    }

    @Test
    void debeRechazarUsuarioNulo() {
        assertThrows(IllegalArgumentException.class,
                () -> servicio.requiereTercerFactor(null));
    }

    private Usuario crearUsuario(
            RolUsuario rol,
            boolean tercerFactorHabilitado) {

        Usuario usuario = new Usuario();

        usuario.setRol(rol);
        usuario.setEstado(EstadoUsuario.ACTIVO);
        usuario.setTercerFactorCorreoHabilitado(
                tercerFactorHabilitado);

        return usuario;
    }
}
