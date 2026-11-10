
package esibuy.security.contrasenas;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

class PoliticaContrasenaTest {

    private PoliticaContrasena politica;

    @BeforeEach
    void setUp() {
        politica = new PoliticaContrasena();
    }

    // Comprueba que una validación rechazada produce HTTP 400
    private void comprobarBadRequest(Runnable accion) {
        ResponseStatusException excepcion = assertThrows(
                ResponseStatusException.class,
                accion::run
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                excepcion.getStatusCode()
        );
    }

    // ===== REQUISITOS DE COMPLEJIDAD =====

    @Test
    void aceptaContrasenaValida() {
        assertDoesNotThrow(
                () -> politica.validar("BosqueVerde92!")
        );
    }

    @Test
    void rechazaContrasenaNula() {
        comprobarBadRequest(() -> politica.validar(null));
    }

    @Test
    void rechazaContrasenaDemasiadoCorta() {
        comprobarBadRequest(() -> politica.validar("Ab1!xyz"));
    }

    @Test
    void aceptaContrasenaDeOchoCaracteres() {
        assertDoesNotThrow(() -> politica.validar("Abcdef1!"));
    }

    @Test
    void rechazaContrasenaSinMayuscula() {
        comprobarBadRequest(
                () -> politica.validar("bosqueverde92!")
        );
    }

    @Test
    void rechazaContrasenaSinMinuscula() {
        comprobarBadRequest(
                () -> politica.validar("BOSQUEVERDE92!")
        );
    }

    @Test
    void rechazaContrasenaSinNumero() {
        comprobarBadRequest(
                () -> politica.validar("BosqueVerde!")
        );
    }

    @Test
    void rechazaContrasenaSinCaracterEspecial() {
        comprobarBadRequest(
                () -> politica.validar("BosqueVerde92")
        );
    }

    @Test
    void aceptaCaracteresUnicode() {
        assertDoesNotThrow(
                () -> politica.validar("ÁrbolVerde９€")
        );
    }

    @Test
    void aceptaSimbolosFueraDelConjuntoAnterior() {
        assertDoesNotThrow(
                () -> politica.validar("BosqueVerde92#")
        );
    }

    // ===== DATOS PERSONALES =====

    @Test
    void aceptaContrasenaSinDatosPersonales() {
        assertDoesNotThrow(() ->
                politica.validarDatosPersonales(
                        "BosqueVerde92!",
                        "alejandro@gmail.com",
                        "Alejandro"
                )
        );
    }

    @Test
    void rechazaCorreoCompleto() {
        comprobarBadRequest(() ->
                politica.validarDatosPersonales(
                        "Correo@ejemplo.comA1!",
                        "correo@ejemplo.com",
                        "Pedro"
                )
        );
    }

    @Test
    void rechazaNombreDelUsuario() {
        comprobarBadRequest(() ->
                politica.validarDatosPersonales(
                        "Alejandro123!",
                        "otro@gmail.com",
                        "Alejandro"
                )
        );
    }

    @Test
    void rechazaNombreIgnorandoMayusculas() {
        comprobarBadRequest(() ->
                politica.validarDatosPersonales(
                        "ALEJANDRO123!a",
                        "otro@gmail.com",
                        "Alejandro"
                )
        );
    }

    @Test
    void rechazaIdentificadorDelCorreo() {
        comprobarBadRequest(() ->
                politica.validarDatosPersonales(
                        "AlejandroGarcia123!",
                        "alejandro.garcia@gmail.com",
                        "Pedro"
                )
        );
    }

    // ===== VARIANTES NORMALIZADAS =====

    @Test
    void rechazaIdentificadorConGuionBajo() {
        comprobarBadRequest(() ->
                politica.validarDatosPersonales(
                        "Juan_Garcia123!",
                        "juan.garcia@gmail.com",
                        "Pedro"
                )
        );
    }

    @Test
    void rechazaIdentificadorConGuion() {
        comprobarBadRequest(() ->
                politica.validarDatosPersonales(
                        "Juan-Garcia123!",
                        "juan.garcia@gmail.com",
                        "Pedro"
                )
        );
    }

    @Test
    void rechazaIdentificadorConTildes() {
        comprobarBadRequest(() ->
                politica.validarDatosPersonales(
                        "Juán-García123!",
                        "juan.garcia@gmail.com",
                        "Pedro"
                )
        );
    }

    @Test
    void rechazaIdentificadorIgnorandoMayusculas() {
        comprobarBadRequest(() ->
                politica.validarDatosPersonales(
                        "JUANGARCIA123!a",
                        "Juan.Garcia@gmail.com",
                        "Pedro"
                )
        );
    }

    @Test
    void permiteIdentificadorCorto() {
        assertDoesNotThrow(() ->
                politica.validarDatosPersonales(
                        "AnaBosque92!",
                        "ana@gmail.com",
                        "Lucia"
                )
        );
    }

    @Test
    void admiteCorreoYNombreNoInformados() {
        assertDoesNotThrow(() ->
                politica.validarDatosPersonales(
                        "BosqueVerde92!",
                        null,
                        null
                )
        );
    }

        @Test
        void rechazaContrasenaComunPassword() {
        comprobarBadRequest(() -> politica.validar("Password1!"));
        }

        @Test
        void rechazaContrasenaComunAdmin() {
        comprobarBadRequest(() -> politica.validar("Admin123!"));
        }
}
