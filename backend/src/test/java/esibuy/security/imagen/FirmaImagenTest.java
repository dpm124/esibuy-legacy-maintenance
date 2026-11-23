package esibuy.security.imagen;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class FirmaImagenTest {

    @Test
    void debeReconocerFirmaPng() {
        byte[] bytes = {
                (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00
        };

        assertEquals("png", FirmaImagen.detectarFormato(bytes));
    }

    @Test
    void debeReconocerFirmaJpeg() {
        byte[] bytes = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};

        assertEquals("jpeg", FirmaImagen.detectarFormato(bytes));
    }

    @Test
    void debeRechazarCabeceraDeEjecutableWindows() {
        byte[] bytes = {0x4D, 0x5A, (byte) 0x90, 0x00, 0x03, 0x00, 0x00, 0x00};

        assertNull(FirmaImagen.detectarFormato(bytes));
    }

    @Test
    void debeRechazarCabeceraDeEjecutableLinux() {
        byte[] bytes = {0x7F, 0x45, 0x4C, 0x46, 0x02, 0x01, 0x01, 0x00};

        assertNull(FirmaImagen.detectarFormato(bytes));
    }

    @Test
    void debeRechazarScriptsPdfYZip() {
        assertNull(FirmaImagen.detectarFormato(
                "#!/bin/sh\nrm -rf /".getBytes(StandardCharsets.UTF_8)));
        assertNull(FirmaImagen.detectarFormato(
                "<?php system($_GET['c']); ?>".getBytes(StandardCharsets.UTF_8)));
        assertNull(FirmaImagen.detectarFormato(
                "%PDF-1.4".getBytes(StandardCharsets.UTF_8)));
        assertNull(FirmaImagen.detectarFormato(
                new byte[] {0x50, 0x4B, 0x03, 0x04, 0x14, 0x00}));
    }

    @Test
    void debeRechazarGifAunqueSeaUnaImagenReal() {
        assertNull(FirmaImagen.detectarFormato(
                "GIF89a".getBytes(StandardCharsets.US_ASCII)));
    }

    @Test
    void debeRechazarContenidoMasCortoQueLaFirma() {
        // Los 4 primeros bytes de PNG, pero faltan los otros 4.
        byte[] pngIncompleto = {(byte) 0x89, 0x50, 0x4E, 0x47};

        assertNull(FirmaImagen.detectarFormato(pngIncompleto));
        assertNull(FirmaImagen.detectarFormato(new byte[] {(byte) 0xFF, (byte) 0xD8}));
        assertNull(FirmaImagen.detectarFormato(new byte[0]));
        assertNull(FirmaImagen.detectarFormato(null));
    }
}
