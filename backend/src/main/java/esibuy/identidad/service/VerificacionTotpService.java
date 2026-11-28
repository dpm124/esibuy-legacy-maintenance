
package esibuy.identidad.service;

import java.time.Instant;
import java.util.List;
import java.util.OptionalLong;

import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import esibuy.identidad.model.AutenticacionPendiente;
import esibuy.identidad.model.ConfiguracionTotp;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.repository.ConfiguracionTotpRepository;
import esibuy.security.mfa.CifradoTotpService;
import esibuy.security.mfa.TotpService;

/**
 * Verifica el segundo factor TOTP durante el inicio de sesión.
 *
 * Impide reutilizar periodos TOTP previamente aceptados.
 * No crea sesiones definitivas.
 */
@Service
public class VerificacionTotpService {

    private static final EstadoAutenticacion ESTADO_PENDIENTE =
            EstadoAutenticacion.SEGUNDO_FACTOR_PENDIENTE;

    private final AutenticacionPendienteService procesos;
    private final ConfiguracionTotpRepository configuraciones;
    private final TotpService totpService;
    private final CifradoTotpService cifradoTotpService;
    private final MongoTemplate mongoTemplate;

    private final ControlIntentosAutenticacionService controlIntentos;
    private final PasswordEncoder passwordEncoder;

    public VerificacionTotpService(
            AutenticacionPendienteService procesos,
            ConfiguracionTotpRepository configuraciones,
            TotpService totpService,
            CifradoTotpService cifradoTotpService,
            MongoTemplate mongoTemplate,
            ControlIntentosAutenticacionService controlIntentos,
            PasswordEncoder passwordEncoder) {

        this.procesos = procesos;
        this.configuraciones = configuraciones;
        this.totpService = totpService;
        this.cifradoTotpService = cifradoTotpService;
        this.mongoTemplate = mongoTemplate;
        this.controlIntentos = controlIntentos;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Verifica un código TOTP o código de respaldo y avanza el proceso MFA.
     *
     * Impide reutilizar periodos TOTP previamente aceptados o
     * códigos de respaldo ya consumidos.
     *
     * @param tokenProceso token temporal del proceso
     * @param codigo código de seis dígitos del autenticador o de ocho dígitos de respaldo
     * @return true si se verifica correctamente
     */
    @Transactional(transactionManager = "mfaMongoTransactionManager")
    public boolean verificarSegundoFactor(
            String tokenProceso,
            String codigo) {

        if (tokenProceso == null || tokenProceso.isBlank()) {
            return false;
        }

        AutenticacionPendiente proceso = procesos
                .buscarProcesoVigente(tokenProceso)
                .filter(p -> p.getEstado() == ESTADO_PENDIENTE)
                .orElse(null);

        if (proceso == null) {
            return false;
        }

        if (!controlIntentos.permitirIntento(
                ControlIntentosAutenticacionService.Factor.TOTP,
                proceso.getUsuarioId())) {

            long segundosRestantes = controlIntentos.obtenerSegundosRestantesBloqueo(
                    ControlIntentosAutenticacionService.Factor.TOTP,
                    proceso.getUsuarioId());
            if (segundosRestantes <= 0) {
                segundosRestantes = 30;
            }
            final long finalSegundos = segundosRestantes;

            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Demasiados intentos de verificación. Inténtalo de nuevo en " + finalSegundos + " segundos") {
                @Override
                public HttpHeaders getHeaders() {
                    HttpHeaders headers = new HttpHeaders();
                    headers.set(
                            HttpHeaders.RETRY_AFTER,
                            String.valueOf(finalSegundos));
                    return headers;
                }
            };
        }

        if (codigo == null || (!codigo.matches("\\d{6}") && !codigo.matches("\\d{8}"))) {
            registrarFallo(tokenProceso);
            return false;
        }

        ConfiguracionTotp configuracion = configuraciones
                .findByUsuarioId(proceso.getUsuarioId())
                .filter(ConfiguracionTotp::estaActiva)
                .orElse(null);

        if (configuracion == null) {
            return false;
        }

        // Si el código tiene 8 dígitos, verificar como código de respaldo
        if (codigo.matches("\\d{8}")) {
            if (verificarYConsumirCodigoRespaldo(tokenProceso, proceso, configuracion, codigo)) {
                return true;
            }
            registrarFallo(tokenProceso);
            return false;
        }

        // Si tiene 6 dígitos, verificar primero como código TOTP
        String secreto = cifradoTotpService.descifrar(
                proceso.getUsuarioId(),
                configuracion.getSecretoCifrado(),
                configuracion.getVectorInicializacion());

        Instant ahora = Instant.now();

        OptionalLong periodoValido =
                totpService.buscarPeriodoValido(
                        secreto, codigo, ahora);

        if (periodoValido.isPresent()) {
            long periodo = periodoValido.getAsLong();
            if (reservarPeriodoTotp(proceso, periodo)) {
                controlIntentos.reiniciarIntentos(
                        ControlIntentosAutenticacionService.Factor.TOTP,
                        proceso.getUsuarioId());
                return avanzarProcesoASegundoFactorVerificado(proceso);
            }
        }

        // Si no fue válido como TOTP, comprobar si coincide con algún código de respaldo
        if (verificarYConsumirCodigoRespaldo(tokenProceso, proceso, configuracion, codigo)) {
            return true;
        }

        registrarFallo(tokenProceso);
        return false;
    }

    private boolean verificarYConsumirCodigoRespaldo(
            String tokenProceso,
            AutenticacionPendiente proceso,
            ConfiguracionTotp configuracion,
            String codigo) {

        if (passwordEncoder == null) {
            return false;
        }

        List<String> hashes = configuracion.getCodigosRespaldo();
        if (hashes == null || hashes.isEmpty()) {
            return false;
        }

        String hashValido = null;
        for (String hash : hashes) {
            if (passwordEncoder.matches(codigo, hash)) {
                hashValido = hash;
                break;
            }
        }

        if (hashValido == null) {
            return false;
        }

        Query consultaConfig = Query.query(
                Criteria.where(ConfiguracionTotp::getUsuarioId)
                        .is(proceso.getUsuarioId())
                        .and("codigosRespaldo").is(hashValido)
        );
        Update actualizacionConfig = new Update().pull("codigosRespaldo", hashValido);
        ConfiguracionTotp actualizada = mongoTemplate.findAndModify(
                consultaConfig,
                actualizacionConfig,
                FindAndModifyOptions.options().returnNew(true),
                ConfiguracionTotp.class
        );

        if (actualizada == null) {
            return false;
        }

        controlIntentos.reiniciarIntentos(
                ControlIntentosAutenticacionService.Factor.TOTP,
                proceso.getUsuarioId());
        return avanzarProcesoASegundoFactorVerificado(proceso);
    }

    private boolean avanzarProcesoASegundoFactorVerificado(AutenticacionPendiente proceso) {
        Query consultaProceso = Query.query(
                Criteria.where(AutenticacionPendiente::getHashTokenProceso)
                        .is(proceso.getHashTokenProceso())
                        .and(AutenticacionPendiente::getUsuarioId)
                        .is(proceso.getUsuarioId())
                        .and(AutenticacionPendiente::getEstado)
                        .is(ESTADO_PENDIENTE)
                        .and(AutenticacionPendiente::getFechaExpiracion)
                        .gt(Instant.now())
                        .and(AutenticacionPendiente::getIntentosFallidos)
                        .lt(AutenticacionPendiente.MAX_INTENTOS_FALLIDOS));

        Update actualizacionProceso = new Update()
                .set(AutenticacionPendiente::getEstado,
                        EstadoAutenticacion.SEGUNDO_FACTOR_VERIFICADO);

        long modificados = mongoTemplate.updateFirst(
                consultaProceso,
                actualizacionProceso,
                AutenticacionPendiente.class
        ).getModifiedCount();

        if (modificados != 1) {
            throw new IllegalStateException(
                    "No se pudo finalizar la verificación del segundo factor");
        }

        return true;
    }

    /**
     * Reserva un periodo TOTP únicamente si es posterior
     * al último periodo aceptado para este usuario.
     */
    private boolean reservarPeriodoTotp(
            AutenticacionPendiente proceso,
            long periodo) {

        Criteria periodoNoUtilizado = new Criteria().orOperator(
                Criteria.where(ConfiguracionTotp::getUltimoPeriodoAceptado).is(null),
                Criteria.where(ConfiguracionTotp::getUltimoPeriodoAceptado).lt(periodo));

        Query consulta = Query.query(new Criteria().andOperator(
                Criteria.where(ConfiguracionTotp::getUsuarioId).is(proceso.getUsuarioId()),
                Criteria.where(ConfiguracionTotp::getFechaActivacion).ne(null),
                periodoNoUtilizado));

        Update actualizacion = new Update()
                .set(ConfiguracionTotp::getUltimoPeriodoAceptado, periodo);

        ConfiguracionTotp actualizada =
                mongoTemplate.findAndModify(
                        consulta,
                        actualizacion,
                        FindAndModifyOptions.options().returnNew(true),
                        ConfiguracionTotp.class);

        return actualizada != null;
    }

    /**
     * Qué: Registra un intento fallido de verificación.
     * Para qué: Mantener el control de intentos del proceso pendiente.
     * Cómo: Delega el registro usando el token y el estado pendiente.
     */
    private void registrarFallo(String tokenProceso) {
        procesos.registrarIntentoFallido(
                tokenProceso, ESTADO_PENDIENTE);
    }
}
