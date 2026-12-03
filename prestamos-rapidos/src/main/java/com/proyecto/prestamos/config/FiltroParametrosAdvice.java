package com.proyecto.prestamos.config;

import org.springframework.beans.propertyeditors.StringTrimmerEditor;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.InitBinder;

/**
 * @InitBinder GLOBAL: en todos los controladores, los textos que llegan por parámetros o formularios
 * (@RequestParam, @ModelAttribute) se recortan y el texto vacío se convierte en null.
 * Así un filtro "?dni=   " se trata como "sin filtro" y no como un DNI inválido.
 */
@ControllerAdvice
public class FiltroParametrosAdvice {

    @InitBinder
    public void recortarTextos(WebDataBinder binder) {
        binder.registerCustomEditor(String.class, new StringTrimmerEditor(true));
    }
}
