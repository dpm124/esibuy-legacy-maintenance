
package esibuy.security.mfa;

/**
 * Resultado del cifrado de un secreto TOTP.
 *
 * Contiene el texto cifrado y el vector de inicialización
 * necesarios para recuperarlo posteriormente.
 */
public record SecretoTotpCifrado(
        String secretoCifrado,
        String vectorInicializacion
) {
}
