package esibuy.identidad.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import esibuy.exception.RecursoNoEncontradoException;
import esibuy.identidad.model.Cliente;
import esibuy.identidad.model.TipoCliente;
import esibuy.identidad.repository.ClienteRepository;

@Service
public class ClienteService {

    private final ClienteRepository clienteRepository;

    public ClienteService(ClienteRepository clienteRepository) {
        this.clienteRepository = clienteRepository;
    }

    /**
     * Qué: Comprueba si un usuario es cliente Premium.
     * Para qué: Aplicar las condiciones reservadas a ese tipo de cliente.
     * Cómo: Busca su ficha y compara el tipo; si no existe devuelve falso.
     */
    public boolean esPremium(String usuarioId) {
        return clienteRepository.findByUsuarioId(usuarioId)
                .map(cliente -> cliente.getTipoCliente() == TipoCliente.PREMIUM)
                .orElse(false);
    }

    /**
     * Qué: Valida que una actualización de perfil no intente escalar directamente a Premium (HDU 329 / Tarea 330).
     * Para qué: Impedir que un cliente estándar se autoasigne privilegios Premium saltándose el flujo oficial.
     * Cómo: Si el cliente no es Premium y el nuevo tipo solicitado es PREMIUM, rechaza con 403 Forbidden.
     */
    public void validarActualizacionTipoCliente(Cliente cliente, TipoCliente nuevoTipo) {
        if (nuevoTipo == TipoCliente.PREMIUM && cliente.getTipoCliente() != TipoCliente.PREMIUM) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "No está autorizado a modificar directamente el estado Premium. Debe completar el proceso de alta oficial.");
        }
    }

    /**
     * Qué: Ejecuta el alta oficial en la suscripción Premium (HDU 329 / Tarea 330).
     * Para qué: Asegurar que el cambio a cuenta Premium solo se aplique tras superar el flujo oficial previsto en la tienda.
     * Cómo: Busca la ficha del cliente, actualiza su tipo a PREMIUM y persiste el cambio.
     */
    public Cliente darDeAltaPremium(String usuarioId) {
        Cliente cliente = clienteRepository.findByUsuarioId(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("No se encontró el perfil del cliente"));
        cliente.setTipoCliente(TipoCliente.PREMIUM);
        return clienteRepository.save(cliente);
    }
}
