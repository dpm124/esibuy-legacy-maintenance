package esibuy.identidad.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;

import esibuy.identidad.dto.RegistroClientePeticion;
import esibuy.identidad.dto.RegistroVendedorPeticion;
import esibuy.identidad.service.RegistroService;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/registro")
public class RegistroController {

    private final RegistroService servicioRegistro;

    RegistroController(RegistroService servicioRegistro) {
        this.servicioRegistro = servicioRegistro;
    }

    /**
     * Qué: Recibe el registro multipart de un cliente.
     * Para qué: Permitir el alta con una imagen opcional.
     * Cómo: Valida los datos y delega el registro y la imagen en el servicio.
     */
    @PostMapping(value = "/cliente", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public void registrarCliente(
            @Valid @RequestPart("datos") RegistroClientePeticion solicitudCliente,
            @RequestPart(value = "imagen", required = false)
            MultipartFile imagen) {

        servicioRegistro.registrarCliente(solicitudCliente, imagen);
    }

    /**
     * Qué: Recibe el registro multipart de un vendedor.
     * Para qué: Permitir el alta con una imagen opcional.
     * Cómo: Valida los datos y delega el registro y la imagen en el servicio.
     */
    @PostMapping(value = "/vendedor", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public void registrarVendedor(
            @Valid @RequestPart("datos") RegistroVendedorPeticion solicitudVendedor,
            @RequestPart(value = "imagen", required = false)
            MultipartFile imagen) {

        servicioRegistro.registrarVendedor(solicitudVendedor, imagen);
    }

    /**
     * Qué: Recibe el registro de un cliente en JSON.
     * Para qué: Permitir el alta sin adjuntar una imagen.
     * Cómo: Valida el cuerpo y llama al servicio con la imagen ausente.
     */
    @PostMapping(value = "/cliente", consumes = MediaType.APPLICATION_JSON_VALUE)
    public void registrarClienteJson(
            @Valid @RequestBody RegistroClientePeticion solicitudCliente) {

        servicioRegistro.registrarCliente(solicitudCliente, null);
    }

    /**
     * Qué: Recibe el registro de un vendedor en JSON.
     * Para qué: Permitir el alta sin adjuntar una imagen.
     * Cómo: Valida el cuerpo y llama al servicio con la imagen ausente.
     */
    @PostMapping(value = "/vendedor", consumes = MediaType.APPLICATION_JSON_VALUE)
    public void registrarVendedorJson(
            @Valid @RequestBody RegistroVendedorPeticion solicitudVendedor) {

        servicioRegistro.registrarVendedor(solicitudVendedor, null);
    }
}
