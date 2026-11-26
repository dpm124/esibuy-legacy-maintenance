
package esibuy.identidad.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;

import esibuy.identidad.dto.ProcesoAutenticacionCreado;
import esibuy.identidad.model.AutenticacionPendiente;
import esibuy.identidad.model.EstadoAutenticacion;
import esibuy.identidad.repository.AutenticacionPendienteRepository;


import esibuy.security.correo.CodigoCorreoService;
import esibuy.security.correo.FinalidadCodigoCorreo;

/**
 * Gestiona los procesos temporales de autenticación multifactor.
 *
 * Estos procesos no representan sesiones autenticadas y no
 * conceden permisos sobre los recursos protegidos de ESIBuy.
 */
@Service
public class AutenticacionPendienteService {
        private static final String CAMPO_HASH_TOKEN_PROCESO = "hashTokenProceso";
        private static final String CAMPO_USUARIO_ID = "usuarioId";
        private static final String CAMPO_ESTADO = "estado";
        private static final String CAMPO_FECHA_EXPIRACION = "fechaExpiracion";
        private static final String CAMPO_INTENTOS_FALLIDOS = "intentosFallidos";
        private static final String CAMPO_CODIGO_CORREO_CONSUMIDO = "codigoCorreoConsumido";
        private static final String CAMPO_VERIFICADOR_CODIGO_CORREO = "verificadorCodigoCorreo";
        private static final String CAMPO_FECHA_EXPIRACION_CODIGO_CORREO = "fechaExpiracionCodigoCorreo";
        

        private final CodigoCorreoService codigoCorreoService;

        private final MongoTemplate mongoTemplate;

        private static final Duration DURACION_PROCESO =
            Duration.ofMinutes(10);

    private static final int BYTES_TOKEN = 32;

    private final AutenticacionPendienteRepository repositorio;
    private final ControlIntentosAutenticacionService controlIntentos;
    private final SecureRandom generadorAleatorio = new SecureRandom();

    public AutenticacionPendienteService(
            MongoTemplate mongoTemplate,
            CodigoCorreoService codigoCorreoService,
            AutenticacionPendienteRepository repositorio) {
        this(mongoTemplate, codigoCorreoService, repositorio, null);
    }

    @Autowired
    public AutenticacionPendienteService(
            MongoTemplate mongoTemplate,
            CodigoCorreoService codigoCorreoService,
            AutenticacionPendienteRepository repositorio,
            @Autowired(required = false) ControlIntentosAutenticacionService controlIntentos) {
        this.mongoTemplate = mongoTemplate;
        this.codigoCorreoService = codigoCorreoService;
        this.repositorio = repositorio;
        this.controlIntentos = controlIntentos;
    }

    /**
     * Inicia un proceso de autenticación parcial.
     *
     * Solo permite estados iniciales válidos.
     *
     * @param usuarioId identificador del usuario
     * @param estadoInicial estado inicial de autenticación
     * @return token temporal, estado y fecha de expiración
     */
    public ProcesoAutenticacionCreado iniciarProceso(
            String usuarioId,
            EstadoAutenticacion estadoInicial) {

        if (usuarioId == null || usuarioId.isBlank()) {
            throw new IllegalArgumentException(
                    "El identificador del usuario es obligatorio");
        }

        if (estadoInicial != EstadoAutenticacion.SEGUNDO_FACTOR_PENDIENTE
                && estadoInicial != EstadoAutenticacion
                        .CONFIRMACION_CORREO_CONFIGURACION_PENDIENTE) {
            throw new IllegalArgumentException(
                    "Estado inicial de autenticación no permitido");
        }

        String token = generarToken();

        Instant ahora = Instant.now();
        Instant expiracion = ahora.plus(DURACION_PROCESO);

        AutenticacionPendiente proceso = new AutenticacionPendiente(
                usuarioId,
                calcularHash(token),
                estadoInicial,
                ahora,
                expiracion
        );

        repositorio.save(proceso);

        return new ProcesoAutenticacionCreado(
                token,
                estadoInicial,
                expiracion
        );
    }

    /**
     * Busca un proceso mediante su token temporal.
     *
     * Solo devuelve procesos vigentes y no consumidos.
     *
     * @param tokenProceso token temporal recibido
     * @return proceso vigente, si existe
     */
    public Optional<AutenticacionPendiente> buscarProcesoVigente(
            String tokenProceso) {

        if (tokenProceso == null || tokenProceso.isBlank()) {
            return Optional.empty();
        }

        return repositorio
                .findByHashTokenProceso(calcularHash(tokenProceso))
                .filter(proceso -> proceso.estaVigente(Instant.now()));
    }

    /**
     * Genera un token aleatorio de 256 bits.
     */
    private String generarToken() {
        byte[] bytes = new byte[BYTES_TOKEN];
        generadorAleatorio.nextBytes(bytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);
    }

    /**
     * Calcula el hash SHA-256 de un token aleatorio.
     *
     * Nunca se almacena el token original en MongoDB.
     */
    private static String calcularHash(String token) {
        try {
            MessageDigest sha256 =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = sha256.digest(
                    token.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException excepcion) {
            throw new IllegalStateException(
                    "SHA-256 no disponible", excepcion);
        }
    }
    
        /**
         * Registra de forma atómica un intento fallido de autenticación.
         *
         * La operación solo se realiza cuando el proceso:
         * - Existe y corresponde al token recibido.
         * - Se encuentra en el estado esperado.
         * - No ha caducado.
         * - No ha alcanzado el límite de intentos.
         *
         * @param tokenProceso token temporal del proceso
         * @param estadoEsperado estado en el que debe encontrarse
         * @return proceso actualizado, si se ha podido registrar el fallo
         */
        public Optional<AutenticacionPendiente> registrarIntentoFallido(
                String tokenProceso,
                EstadoAutenticacion estadoEsperado) {

        if (tokenProceso == null
                || tokenProceso.isBlank()
                || estadoEsperado == null
                || estadoEsperado == EstadoAutenticacion.CONSUMIDA) {
                return Optional.empty();
        }

        Instant ahora = Instant.now();

        Query consulta = new Query(
                Criteria.where(CAMPO_HASH_TOKEN_PROCESO)
                        .is(calcularHash(tokenProceso))
                        .and(CAMPO_ESTADO)
                        .is(estadoEsperado)
                        .and(CAMPO_FECHA_EXPIRACION)
                        .gt(ahora)
                        .and(CAMPO_INTENTOS_FALLIDOS)
                        .lt(AutenticacionPendiente.MAX_INTENTOS_FALLIDOS)
        );

        Update actualizacion = new Update()
                .inc(CAMPO_INTENTOS_FALLIDOS, 1);

        AutenticacionPendiente actualizado = mongoTemplate.findAndModify(
                consulta,
                actualizacion,
                FindAndModifyOptions.options().returnNew(true),
                AutenticacionPendiente.class
        );

        return Optional.ofNullable(actualizado);
        }

        
        /**
         * Reserva atómicamente un proceso para activar TOTP.
         *
         * Solo debe invocarse después de verificar correctamente
         * el código TOTP.
         *
         * Si el proceso ha caducado, agotado sus intentos o cambiado
         * de estado, la reserva se rechaza.
         *
         * @param tokenProceso token temporal del proceso
         * @param usuarioId identificador del propietario
         * @return true si se ha reservado correctamente
         */
        public boolean reservarActivacionTotp(
                String tokenProceso,
                String usuarioId) {

        return cambiarEstadoSiVigente(
                tokenProceso,
                usuarioId,
                EstadoAutenticacion.CONFIGURACION_TOTP_PENDIENTE,
                EstadoAutenticacion.ACTIVACION_TOTP_EN_CURSO);
        }

        /**
         * Confirma que el segundo factor ha sido vinculado.
         *
         * Solo debe invocarse después de activar correctamente
         * la configuración TOTP en MongoDB.
         *
         * @return true si se ha completado la transición
         */
        public boolean finalizarActivacionTotp(
                String tokenProceso,
                String usuarioId) {

        return cambiarEstadoSiVigente(
                tokenProceso,
                usuarioId,
                EstadoAutenticacion.ACTIVACION_TOTP_EN_CURSO,
                EstadoAutenticacion.SEGUNDO_FACTOR_VERIFICADO);
        }

        /**
         * Realiza una transición de estado atómica en MongoDB.
         *
         * Comprueba el token, su propietario, el estado de origen,
         * la fecha de expiración y el límite de intentos.
         *
         * No se expone como operación pública para impedir
         * transiciones arbitrarias entre factores.
         */
        private boolean cambiarEstadoSiVigente(
                String tokenProceso,
                String usuarioId,
                EstadoAutenticacion estadoOrigen,
                EstadoAutenticacion estadoDestino) {

        if (tokenProceso == null || tokenProceso.isBlank()
                || usuarioId == null || usuarioId.isBlank()) {
                return false;
        }

        Query consulta = new Query(
                Criteria.where(CAMPO_HASH_TOKEN_PROCESO)
                        .is(calcularHash(tokenProceso))
                        .and(CAMPO_USUARIO_ID)
                        .is(usuarioId)
                        .and(CAMPO_ESTADO)
                        .is(estadoOrigen)
                        .and(CAMPO_FECHA_EXPIRACION)
                        .gt(Instant.now())
                        .and(CAMPO_INTENTOS_FALLIDOS)
                        .lt(AutenticacionPendiente.MAX_INTENTOS_FALLIDOS)
        );

        Update actualizacion = new Update()
                .set(CAMPO_ESTADO, estadoDestino);

        return mongoTemplate.updateFirst(
                consulta,
                actualizacion,
                AutenticacionPendiente.class
        ).getModifiedCount() == 1;
        }

        
        /**
         * Prepara un código OTP para un proceso de autenticación.
         *
         * El código se genera criptográficamente, pero en MongoDB
         * únicamente se almacena su verificador HMAC-SHA256.
         *
         * Solo se permite emitir un código por proceso.
         * La emisión se registra atómicamente para evitar
         * solicitudes concurrentes.
         *
         * Este método es de uso interno. El código devuelto
         * nunca debe enviarse al frontend ni registrarse en logs.
         *
         * @param tokenProceso identificador temporal del proceso
         * @param finalidad finalidad del código de correo
         * @return código generado si se ha registrado correctamente
         */
        public Optional<String> prepararCodigoCorreo(
                String tokenProceso,
                FinalidadCodigoCorreo finalidad) {

        if (tokenProceso == null || tokenProceso.isBlank()
                || finalidad == null) {
                return Optional.empty();
        }

        EstadoAutenticacion estadoEsperado = switch (finalidad) {
                case VINCULACION_TOTP ->
                        EstadoAutenticacion
                                .CONFIRMACION_CORREO_CONFIGURACION_PENDIENTE;

                case TERCER_FACTOR ->
                        EstadoAutenticacion.TERCER_FACTOR_PENDIENTE;
        };

        AutenticacionPendiente proceso = buscarProcesoVigente(tokenProceso)
                .filter(p -> p.getEstado() == estadoEsperado)
                .orElse(null);

        if (proceso == null) {
                return Optional.empty();
        }

        Instant ahora = Instant.now();
        Instant expiracion = ahora.plus(Duration.ofMinutes(10));

        String codigo = codigoCorreoService.generarCodigo();

        String verificador = codigoCorreoService.generarVerificador(
                proceso.getHashTokenProceso(),
                finalidad,
                codigo);

        Query consulta = new Query(
                Criteria.where(CAMPO_HASH_TOKEN_PROCESO)
                        .is(proceso.getHashTokenProceso())
                        .and(CAMPO_USUARIO_ID)
                        .is(proceso.getUsuarioId())
                        .and(CAMPO_ESTADO)
                        .is(estadoEsperado)
                        .and(CAMPO_FECHA_EXPIRACION)
                        .gt(ahora)
                        .and(CAMPO_INTENTOS_FALLIDOS)
                        .lt(AutenticacionPendiente.MAX_INTENTOS_FALLIDOS)
                        .and(CAMPO_VERIFICADOR_CODIGO_CORREO)
                        .is(null)
                        .and(CAMPO_CODIGO_CORREO_CONSUMIDO)
                        .is(false)
        );

        Update actualizacion = new Update()
                .set(CAMPO_VERIFICADOR_CODIGO_CORREO, verificador)
                .set(CAMPO_FECHA_EXPIRACION_CODIGO_CORREO, expiracion)
                .set(CAMPO_CODIGO_CORREO_CONSUMIDO, false)
                .set(CAMPO_FECHA_EXPIRACION, expiracion);

        AutenticacionPendiente actualizado =
                mongoTemplate.findAndModify(
                        consulta,
                        actualizacion,
                        FindAndModifyOptions.options().returnNew(true),
                        AutenticacionPendiente.class
                );

        return actualizado == null
                ? Optional.empty()
                : Optional.of(codigo);
        }

        
        /**
         * Verifica y consume un OTP de correo de forma atómica.
         *
         * Si el código es válido, marca el OTP como consumido y
         * avanza el proceso a la siguiente fase.
         *
         * Los intentos fallidos se incrementan mediante una
         * actualización condicional independiente.
         *
         * @return true únicamente cuando el código se consume
         *         correctamente por primera vez
         */
        public boolean validarYConsumirCodigoCorreo(
                String tokenProceso,
                FinalidadCodigoCorreo finalidad,
                String codigo) {

        if (tokenProceso == null || tokenProceso.isBlank()
                || finalidad == null) {
                return false;
        }

        EstadoAutenticacion estadoEsperado = switch (finalidad) {
                case VINCULACION_TOTP ->
                        EstadoAutenticacion
                                .CONFIRMACION_CORREO_CONFIGURACION_PENDIENTE;
                case TERCER_FACTOR ->
                        EstadoAutenticacion.TERCER_FACTOR_PENDIENTE;
        };

        EstadoAutenticacion estadoSiguiente = switch (finalidad) {
                case VINCULACION_TOTP ->
                        EstadoAutenticacion.CONFIGURACION_TOTP_PENDIENTE;
                case TERCER_FACTOR ->
                        EstadoAutenticacion.TERCER_FACTOR_VERIFICADO;
        };

        AutenticacionPendiente proceso = buscarProcesoVigente(tokenProceso)
                .filter(p -> p.getEstado() == estadoEsperado)
                .orElse(null);

        if (proceso == null) {
                return false;
        }

        if (controlIntentos != null) {
            if (!controlIntentos.permitirIntento(
                    ControlIntentosAutenticacionService.Factor.CODIGO_CORREO,
                    proceso.getUsuarioId())) {

                long segundosRestantes = controlIntentos.obtenerSegundosRestantesBloqueo(
                        ControlIntentosAutenticacionService.Factor.CODIGO_CORREO,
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
        }

        Instant ahora = Instant.now();

        String verificador = null;

        if (codigo != null && codigo.matches("\\d{6}")) {
                verificador = codigoCorreoService.generarVerificador(
                        proceso.getHashTokenProceso(),
                        finalidad,
                        codigo);

                Query consultaCorrecta = crearConsultaCodigoCorreo(
                        proceso, estadoEsperado, ahora);

                consultaCorrecta.addCriteria(
                        Criteria.where(CAMPO_VERIFICADOR_CODIGO_CORREO)
                                .is(verificador));

                Update actualizacion = new Update()
                        .set(CAMPO_CODIGO_CORREO_CONSUMIDO, true)
                        .set(CAMPO_ESTADO, estadoSiguiente)
                        .unset(CAMPO_VERIFICADOR_CODIGO_CORREO);

                // La confirmación inicial abre una nueva ventana
                // de 10 minutos para configurar el autenticador.
                if (finalidad == FinalidadCodigoCorreo.VINCULACION_TOTP) {
                actualizacion.set(
                        CAMPO_FECHA_EXPIRACION,
                        ahora.plus(Duration.ofMinutes(10)));
                }

                AutenticacionPendiente consumido =
                        mongoTemplate.findAndModify(
                                consultaCorrecta,
                                actualizacion,
                                FindAndModifyOptions.options().returnNew(true),
                                AutenticacionPendiente.class);

                if (consumido != null) {
                    if (controlIntentos != null) {
                        controlIntentos.reiniciarIntentos(
                                ControlIntentosAutenticacionService.Factor.CODIGO_CORREO,
                                proceso.getUsuarioId());
                    }
                    return true;
                }
        }

        // Solo contabilizamos intentos contra un OTP todavía
        // emitido, vigente y no consumido.
        Query consultaFallida = crearConsultaCodigoCorreo(
                proceso, estadoEsperado, ahora);

        Criteria codigoDistinto = Criteria
                .where(CAMPO_VERIFICADOR_CODIGO_CORREO)
                .exists(true)
                .ne(verificador);

        consultaFallida.addCriteria(codigoDistinto);

        mongoTemplate.updateFirst(
                consultaFallida,
                new Update().inc(CAMPO_INTENTOS_FALLIDOS, 1),
                AutenticacionPendiente.class);

        return false;
        }

        /**
         * Construye las condiciones comunes para verificar un OTP.
         */
        private Query crearConsultaCodigoCorreo(
                AutenticacionPendiente proceso,
                EstadoAutenticacion estadoEsperado,
                Instant ahora) {

        return new Query(
                Criteria.where(CAMPO_HASH_TOKEN_PROCESO)
                        .is(proceso.getHashTokenProceso())
                        .and(CAMPO_USUARIO_ID)
                        .is(proceso.getUsuarioId())
                        .and(CAMPO_ESTADO)
                        .is(estadoEsperado)
                        .and(CAMPO_FECHA_EXPIRACION)
                        .gt(ahora)
                        .and(CAMPO_FECHA_EXPIRACION_CODIGO_CORREO)
                        .gt(ahora)
                        .and(CAMPO_CODIGO_CORREO_CONSUMIDO)
                        .is(false)
                        .and(CAMPO_INTENTOS_FALLIDOS)
                        .lt(AutenticacionPendiente.MAX_INTENTOS_FALLIDOS)
        );
        }

        
        /**
         * Anula un OTP cuya operación de envío ha fallado.
         *
         * Solo elimina el verificador si todavía corresponde
         * exactamente al mismo proceso, finalidad y código.
         *
         * La actualización condicional evita eliminar un OTP
         * diferente o uno que ya se haya consumido.
         *
         * @return true si se ha anulado la emisión
         */
        public boolean anularCodigoCorreoNoEnviado(
                String tokenProceso,
                FinalidadCodigoCorreo finalidad,
                String codigo) {

        if (tokenProceso == null || tokenProceso.isBlank()
                || finalidad == null
                || codigo == null
                || !codigo.matches("\\d{6}")) {
                return false;
        }

        EstadoAutenticacion estadoEsperado = switch (finalidad) {
                case VINCULACION_TOTP ->
                        EstadoAutenticacion
                                .CONFIRMACION_CORREO_CONFIGURACION_PENDIENTE;
                case TERCER_FACTOR ->
                        EstadoAutenticacion.TERCER_FACTOR_PENDIENTE;
        };

        AutenticacionPendiente proceso =
                buscarProcesoVigente(tokenProceso)
                        .filter(p -> p.getEstado() == estadoEsperado)
                        .orElse(null);

        if (proceso == null) {
                return false;
        }

        String verificador = codigoCorreoService.generarVerificador(
                proceso.getHashTokenProceso(),
                finalidad,
                codigo);

        Query consulta = Query.query(
                Criteria.where(AutenticacionPendiente::getHashTokenProceso)
                        .is(proceso.getHashTokenProceso())
                        .and(AutenticacionPendiente::getUsuarioId)
                        .is(proceso.getUsuarioId())
                        .and(AutenticacionPendiente::getEstado)
                        .is(estadoEsperado)
                        .and(AutenticacionPendiente::getFechaExpiracion)
                        .gt(Instant.now())
                        .and(AutenticacionPendiente::getVerificadorCodigoCorreo)
                        .is(verificador)
                        .and(AutenticacionPendiente::isCodigoCorreoConsumido)
                        .is(false));

        Update actualizacion = new Update()
                .unset(AutenticacionPendiente::getVerificadorCodigoCorreo)
                .unset(AutenticacionPendiente::getFechaExpiracionCodigoCorreo);

        return mongoTemplate.updateFirst(
                consulta,
                actualizacion,
                AutenticacionPendiente.class
        ).getModifiedCount() == 1;
        }

    
        /**
         * Prepara un proceso para verificar el tercer factor.
         *
         * Solo permite avanzar desde SEGUNDO_FACTOR_VERIFICADO.
         * Reinicializa los datos del OTP anterior para permitir
         * emitir un nuevo código de correo.
         *
         * No reinicia el contador de intentos fallidos.
         *
         * @param tokenProceso token temporal de autenticación
         * @return true si se ha realizado la transición
         */
        public boolean iniciarTercerFactor(String tokenProceso) {

        if (tokenProceso == null || tokenProceso.isBlank()) {
                return false;
        }

        AutenticacionPendiente proceso =
                buscarProcesoVigente(tokenProceso)
                        .filter(p -> p.getEstado()
                                == EstadoAutenticacion
                                        .SEGUNDO_FACTOR_VERIFICADO)
                        .orElse(null);

        if (proceso == null) {
                return false;
        }

        if (controlIntentos != null) {
            if (!controlIntentos.permitirIntento(
                    ControlIntentosAutenticacionService.Factor.CODIGO_CORREO,
                    proceso.getUsuarioId())) {

                long segundosRestantes = controlIntentos.obtenerSegundosRestantesBloqueo(
                        ControlIntentosAutenticacionService.Factor.CODIGO_CORREO,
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
        }

        Instant ahora = Instant.now();

        Query consulta = Query.query(
                Criteria.where(AutenticacionPendiente::getHashTokenProceso)
                        .is(proceso.getHashTokenProceso())
                        .and(AutenticacionPendiente::getUsuarioId)
                        .is(proceso.getUsuarioId())
                        .and(AutenticacionPendiente::getEstado)
                        .is(EstadoAutenticacion
                                .SEGUNDO_FACTOR_VERIFICADO)
                        .and(AutenticacionPendiente::getFechaExpiracion)
                        .gt(ahora)
                        .and(AutenticacionPendiente::getIntentosFallidos)
                        .lt(AutenticacionPendiente.MAX_INTENTOS_FALLIDOS)
        );

        Update actualizacion = new Update()
                .set(AutenticacionPendiente::getEstado,
                        EstadoAutenticacion.TERCER_FACTOR_PENDIENTE)
                .set(AutenticacionPendiente::isCodigoCorreoConsumido, false)
                .set(AutenticacionPendiente::getFechaExpiracion,
                        ahora.plus(Duration.ofMinutes(10)))
                .unset(AutenticacionPendiente::getVerificadorCodigoCorreo)
                .unset(AutenticacionPendiente::getFechaExpiracionCodigoCorreo);

        return mongoTemplate.updateFirst(
                consulta,
                actualizacion,
                AutenticacionPendiente.class
        ).getModifiedCount() == 1;
        }




}
