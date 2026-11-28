
package esibuy.identidad.service;

import java.time.Instant;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import esibuy.identidad.dto.LoginRespuestaDTO;
import esibuy.identidad.dto.SesionCreada;
import esibuy.identidad.model.AutenticacionPendiente;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.model.Usuario;
import esibuy.identidad.repository.UsuarioRepository;

/**
 * Finaliza un proceso MFA y concede una sesión autenticada.
 *
 * Solo crea la sesión después de verificar todos los
 * factores exigidos y consumir el proceso temporal.
 *
 * El consumo del proceso y la creación de la sesión
 * pertenecen a una única transacción MongoDB.
 */
@Service
public class FinalizacionMfaService {

    private final AutenticacionPendienteService procesos;
    private final UsuarioRepository usuarios;
    private final PoliticaTercerFactorService politica;
    private final SesionService sesiones;
    private final MongoTemplate mongoTemplate;
    private final ControlIntentosAutenticacionService controlIntentos;

    public FinalizacionMfaService(
            AutenticacionPendienteService procesos,
            UsuarioRepository usuarios,
            PoliticaTercerFactorService politica,
            SesionService sesiones,
            MongoTemplate mongoTemplate) {
        this(procesos, usuarios, politica, sesiones, mongoTemplate, null);
    }

    @Autowired
    public FinalizacionMfaService(
            AutenticacionPendienteService procesos,
            UsuarioRepository usuarios,
            PoliticaTercerFactorService politica,
            SesionService sesiones,
            MongoTemplate mongoTemplate,
            @Autowired(required = false) ControlIntentosAutenticacionService controlIntentos) {

        this.procesos = procesos;
        this.usuarios = usuarios;
        this.politica = politica;
        this.sesiones = sesiones;
        this.mongoTemplate = mongoTemplate;
        this.controlIntentos = controlIntentos;
    }

    /**
     * Finaliza un proceso MFA correctamente verificado.
     *
     * Vuelve a comprobar el rol y la configuración del
     * tercer factor antes de conceder acceso.
     *
     * @param tokenProceso token temporal MFA
     * @return datos de la sesión definitiva
     */
    @Transactional(transactionManager = "mfaMongoTransactionManager")
    public LoginRespuestaDTO finalizar(String tokenProceso) {

        if (tokenProceso == null || tokenProceso.isBlank()) {
            throw new IllegalArgumentException(
                    "Token de autenticación inválido");
        }

        AutenticacionPendiente proceso = procesos
                .buscarProcesoVigente(tokenProceso)
                .orElseThrow(() -> new IllegalStateException(
                        "Proceso de autenticación no disponible"));

        EstadoAutenticacion estado = proceso.getEstado();

        boolean segundoFactorSuperado =
                estado == EstadoAutenticacion.SEGUNDO_FACTOR_VERIFICADO
                || estado == EstadoAutenticacion.TERCER_FACTOR_VERIFICADO;

        if (!segundoFactorSuperado) {
            throw new IllegalStateException(
                    "El segundo factor no está verificado");
        }

        Usuario usuario = usuarios
                .findById(proceso.getUsuarioId())
                .orElseThrow(() -> new IllegalStateException(
                        "Usuario no disponible"));

        boolean tercerFactorObligatorio =
                politica.requiereTercerFactor(usuario);

        if (tercerFactorObligatorio
                && estado != EstadoAutenticacion
                        .TERCER_FACTOR_VERIFICADO) {

            throw new IllegalStateException(
                    "El tercer factor no está verificado");
        }

        consumirProceso(proceso);

        if (controlIntentos != null) {
            controlIntentos.reiniciarIntentosCuenta(usuario.getEmail(), usuario.getId());
        }

        // Solo se llega aquí después de consumir
        // correctamente el proceso temporal.
        SesionCreada sesion =
                sesiones.iniciarSesion(usuario.getId());

        String nombre = obtenerNombre(usuario);

        return new LoginRespuestaDTO(
                sesion.token(),
                usuario.getRol().name(),
                usuario.getEmail(),
                nombre,
                usuario.getImagen()
        );
    }

    /**
     * Consume el proceso mediante una actualización
     * condicional y atómica.
     *
     * Si ya ha sido consumido, caducado o bloqueado,
     * la operación no modifica ningún documento.
     */
    private void consumirProceso(
            AutenticacionPendiente proceso) {

        Instant ahora = Instant.now();

        Query consulta = Query.query(
                Criteria.where("hashTokenProceso")
                        .is(proceso.getHashTokenProceso())
                        .and("usuarioId")
                        .is(proceso.getUsuarioId())
                        .and("estado")
                        .is(proceso.getEstado())
                        .and("fechaExpiracion")
                        .gt(ahora)
                        .and("intentosFallidos")
                        .lt(AutenticacionPendiente
                                .MAX_INTENTOS_FALLIDOS));

        Update actualizacion = new Update()
                .set("estado", EstadoAutenticacion.CONSUMIDA);

        long modificados = mongoTemplate.updateFirst(
                consulta,
                actualizacion,
                AutenticacionPendiente.class
        ).getModifiedCount();

        if (modificados != 1) {
            throw new IllegalStateException(
                    "No se pudo consumir el proceso MFA");
        }
    }

    /**
     * Mantiene el formato de nombre utilizado por
     * la respuesta de inicio de sesión existente.
     */
    private static String obtenerNombre(Usuario usuario) {

        if (usuario.getNombre() != null
                && !usuario.getNombre().isBlank()) {
            return usuario.getNombre();
        }

        String email = usuario.getEmail();
        int separador = email.indexOf('@');

        return separador >= 0
                ? email.substring(0, separador)
                : email;
    }
}

