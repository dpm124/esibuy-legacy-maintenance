package esibuy.identidad.service;

import org.springframework.stereotype.Service;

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
}