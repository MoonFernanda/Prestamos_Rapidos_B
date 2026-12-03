package com.proyecto.prestamos.controller;

import com.proyecto.prestamos.validacion.Validadores;
import com.proyecto.prestamos.validacion.VerificacionDocumentoValidator;
import org.springframework.web.bind.WebDataBinder;
import com.proyecto.prestamos.dto.DatosDocumentoRequest;
import com.proyecto.prestamos.dto.DocumentoDto;
import com.proyecto.prestamos.dto.RevisionDocumentoDto;
import com.proyecto.prestamos.dto.VerificacionDocumentoRequest;
import com.proyecto.prestamos.entity.enums.TipoDocumento;
import com.proyecto.prestamos.service.DocumentoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

/** Documentos de sustento: boleta de pago y recibo de luz, agua o gas (RF29-RF31). */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class DocumentoController {

    private final DocumentoService documentoService;
    private final VerificacionDocumentoValidator documentoValidator;

    /**
     * Spring Validator: se registran los validadores de este controlador. Se ejecutan junto con
     * las anotaciones (@NotNull, @Size...) cuando el parámetro lleva @Valid.
     */
    @InitBinder
    protected void initBinder(WebDataBinder binder) {
        Validadores.registrar(binder, documentoValidator);
    }

    /** Documentos de una solicitud con sus reglas evaluadas (el cliente solo ve los suyos). */
    @GetMapping("/solicitudes/{id}/documentos")
    public List<DocumentoDto> listar(@PathVariable Long id) {
        return documentoService.listar(id);
    }

    /** Contenido del archivo. Nunca hay URL pública: siempre pasa por este control de acceso. */
    @GetMapping("/documentos/{id}/archivo")
    public ResponseEntity<byte[]> archivo(@PathVariable Long id) {
        DocumentoService.ArchivoDescarga a = documentoService.descargar(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(a.tipoContenido()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline()
                        .filename(a.nombre(), StandardCharsets.UTF_8).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.noStore())
                .body(a.contenido());
    }

    /** Historial de revisiones del documento. */
    @GetMapping("/documentos/{id}/revisiones")
    public List<RevisionDocumentoDto> revisiones(@PathVariable Long id) {
        return documentoService.revisiones(id);
    }

    /** RF30: el revisor valida, rechaza o pide información (puede corregir los datos del documento). */
    @PutMapping("/documentos/{id}/verificacion")
    @PreAuthorize("hasAnyRole('ANALISTA','ADMIN')")
    public DocumentoDto verificar(@PathVariable Long id, @Valid @RequestBody VerificacionDocumentoRequest request) {
        return documentoService.verificar(id, request);
    }

    /** El cliente declara o corrige los datos que figuran en su documento. */
    @PutMapping("/solicitudes/{id}/documentos/{tipo}/datos")
    @PreAuthorize("hasRole('CLIENTE')")
    public DocumentoDto declararDatos(@PathVariable Long id, @PathVariable TipoDocumento tipo,
                                      @Valid @RequestBody DatosDocumentoRequest request) {
        return documentoService.declararDatos(id, tipo, request);
    }

    /** El cliente sube un archivo nuevo (parte "archivo" y, opcional, "datos" en JSON). */
    @PostMapping(value = "/solicitudes/{id}/documentos/{tipo}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasRole('CLIENTE')")
    public DocumentoDto reemplazar(@PathVariable Long id, @PathVariable TipoDocumento tipo,
                                   @RequestPart("archivo") MultipartFile archivo,
                                   @Valid @RequestPart(value = "datos", required = false) DatosDocumentoRequest datos) {
        return documentoService.reemplazar(id, tipo, archivo, datos);
    }
}
