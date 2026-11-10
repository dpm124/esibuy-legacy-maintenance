package esibuy.identidad.repository;

public interface UsuarioRepositoryOperaciones {

    /**
     * Qué: Define la actualización del estado de un usuario.
     * Para qué: Cambiar ese campo sin sustituir el documento completo.
     * Cómo: La implementación busca por identificador y devuelve si encontró el usuario.
     */
    boolean actualizarEstado(String idUsuario, String estado);

    /**
     * Qué: Cambia el nombre, los apellidos y el email de un usuario y dice si el
     * usuario existía.
     * Para qué: Guardar las ediciones del administrador (HU-25) y del cliente
     * (HU-35) sin reescribir
     * el documento entero.
     * Cómo: Contrato de la operación personalizada; la implementa
     * UsuarioRepositoryOperacionesImpl con
     * MongoTemplate.
     */
    boolean actualizarDatosBasicos(String idUsuario, String nombre, String apellidos, String email);

    /**
     * Qué: Registra que se ha realizado una operación administrativa (alta o baja de
     * administrador).
     * Para qué: Permitir que la protección de administradores activos detecte carreras de
     * baja y no deje la plataforma sin administradores activos.
     * Cómo: La implementación de la operación personalizada incrementa un contador en un documento
     * de la colección "operacionesAdministrativas" y devuelve si se ha podido hacer.
     */
    void registrarOperacionAdministrativa();
}