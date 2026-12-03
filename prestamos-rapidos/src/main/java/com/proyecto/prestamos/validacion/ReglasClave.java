package com.proyecto.prestamos.validacion;

import com.proyecto.prestamos.util.verificacion.NormalizadorTexto;
import org.springframework.validation.Errors;

/** Reglas comunes de contraseña: no puede contener datos personales del propio usuario. */
final class ReglasClave {

    private ReglasClave() {
    }

    static void validar(Errors errors, String campo, String clave, String dni, String nombres,
                        String apellidos, String email) {
        String c = NormalizadorTexto.normalizar(clave).replace(" ", "");
        if (dni != null && dni.length() >= 4 && clave.contains(dni)) {
            Rechazos.campo(errors, campo, null, "clave.contieneDni", "La contraseña no puede contener tu DNI");
            return;
        }
        String usuarioCorreo = email == null || !email.contains("@") ? null
                : NormalizadorTexto.normalizar(email.substring(0, email.indexOf('@'))).replace(" ", "");
        if (usuarioCorreo != null && usuarioCorreo.length() >= 4 && c.contains(usuarioCorreo)) {
            Rechazos.campo(errors, campo, null, "clave.contieneCorreo", "La contraseña no puede contener tu correo");
            return;
        }
        for (String palabra : NormalizadorTexto.normalizar((nombres == null ? "" : nombres) + " "
                + (apellidos == null ? "" : apellidos)).split(" ")) {
            if (palabra.length() >= 4 && c.contains(palabra)) {
                Rechazos.campo(errors, campo, null, "clave.contieneNombre",
                        "La contraseña no puede contener tu nombre o apellido");
                return;
            }
        }
    }
}
