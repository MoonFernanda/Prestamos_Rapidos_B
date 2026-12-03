package com.proyecto.prestamos.exception;

import com.proyecto.prestamos.dto.ErrorResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.List;

/**
 * Manejo centralizado de errores (RNF12): siempre responde
 * {"error": "...", "codigo": "...", "detalles": [...], "fecha": "..."}
 * sin exponer trazas ni detalles internos.
 */
@Slf4j
@RestControllerAdvice(annotations = org.springframework.web.bind.annotation.RestController.class)
public class GlobalExceptionHandler {

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> manejarApi(ApiException ex) {
        return ResponseEntity.status(ex.getStatus()).body(ErrorResponse.de(ex.getMessage(), ex.getCodigo()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> manejarValidacion(MethodArgumentNotValidException ex) {
        // Errores de campo (anotaciones y Validator) y errores globales (errors.reject del Validator)
        List<String> detalles = new java.util.ArrayList<>(ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getField() + ": " + e.getDefaultMessage())
                .toList());
        ex.getBindingResult().getGlobalErrors().forEach(e -> detalles.add(e.getDefaultMessage()));
        return ResponseEntity.badRequest()
                .body(new ErrorResponse("Datos inválidos", "DATOS_INVALIDOS", detalles, java.time.LocalDateTime.now()));
    }

    /** Restricciones en parámetros de métodos (@RequestParam / @PathVariable con @Min, @Pattern...). */
    @ExceptionHandler(org.springframework.web.method.annotation.HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> manejarValidacionParametros(
            org.springframework.web.method.annotation.HandlerMethodValidationException ex) {
        List<String> detalles = ex.getAllErrors().stream()
                .map(org.springframework.context.MessageSourceResolvable::getDefaultMessage).toList();
        return ResponseEntity.badRequest()
                .body(new ErrorResponse("Datos inválidos", "DATOS_INVALIDOS", detalles, java.time.LocalDateTime.now()));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class})
    public ResponseEntity<ErrorResponse> manejarFormato(Exception ex) {
        return ResponseEntity.badRequest()
                .body(ErrorResponse.de("Formato o valor de datos no válido", "DATOS_INVALIDOS"));
    }

    /** Falta la boleta de pago, el recibo de luz o la parte "datos" (RF29). */
    @ExceptionHandler(MissingServletRequestPartException.class)
    public ResponseEntity<ErrorResponse> manejarParteFaltante(MissingServletRequestPartException ex) {
        String mensaje = switch (ex.getRequestPartName()) {
            case "boletaPago" -> "Adjunte su boleta de pago";
            case "reciboServicio" -> "Adjunte su recibo de luz, agua o gas";
            case "archivo" -> "Seleccione el archivo a subir";
            default -> "Faltan datos de la solicitud";
        };
        return ResponseEntity.badRequest().body(ErrorResponse.de(mensaje, "DOCUMENTO_REQUERIDO"));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> manejarArchivoGrande(MaxUploadSizeExceededException ex) {
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                .body(ErrorResponse.de("Cada archivo puede pesar como máximo 5 MB", "DOCUMENTO_DEMASIADO_GRANDE"));
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<ErrorResponse> manejarMultipart(MultipartException ex) {
        return ResponseEntity.badRequest()
                .body(ErrorResponse.de("No se pudieron leer los archivos enviados", "DOCUMENTO_ILEGIBLE"));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> manejarTipoContenido(HttpMediaTypeNotSupportedException ex) {
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .body(ErrorResponse.de("Formato de envío no soportado por este endpoint", "FORMATO_NO_SOPORTADO"));
    }

    @ExceptionHandler(DisabledException.class)
    public ResponseEntity<ErrorResponse> manejarDeshabilitado(DisabledException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ErrorResponse.de("El usuario está inactivo o bloqueado", "USUARIO_INACTIVO"));
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> manejarAutenticacion(AuthenticationException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ErrorResponse.de("Credenciales inválidas", "CREDENCIALES_INVALIDAS"));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> manejarAccesoDenegado(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ErrorResponse.de("No tiene permisos para esta operación", "ACCESO_DENEGADO"));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> manejarIntegridad(DataIntegrityViolationException ex) {
        log.warn("Violación de integridad: {}", ex.getMostSpecificCause().getMessage());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ErrorResponse.de("El registro entra en conflicto con datos existentes", "CONFLICTO_DATOS"));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> manejarRutaInexistente(NoResourceFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ErrorResponse.de("Ruta no encontrada", "RUTA_NO_ENCONTRADA"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> manejarGeneral(Exception ex) {
        log.error("Error no controlado", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ErrorResponse.de("Error interno del servidor", "ERROR_INTERNO"));
    }
}
