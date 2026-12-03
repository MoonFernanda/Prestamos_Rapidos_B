# Validaciones y filtro de datos (Spring Validator)

Aplica lo visto en clase (Unidad 3: Spring Validator y Spring Validator en operaciones CRUD).

## 1. Anotaciones de Bean Validation (JSR-380) en los DTO
`@NotNull`, `@NotBlank`, `@Size`, `@Email`, `@Pattern`, `@Min`, `@Max`, `@DecimalMin`, `@DecimalMax`,
`@AssertTrue`, `@PastOrPresent` en `SolicitudRequest`, `RegistroClienteRequest`, `UsuarioRequest`,
`DatosDocumentoRequest`, `VerificacionDocumentoRequest`, `FiltroSolicitudes`, `FiltroUsuarios`.
Se activan con `@Valid` en el controlador.

## 2. Anotaciones personalizadas (ConstraintValidator) — paquete `validacion.anotaciones`
| Anotación | Validador | Regla |
|---|---|---|
| `@DniPeruano` | `DniPeruanoValidator` | 8 dígitos y no trivial (00000000, 11111111…) |
| `@DniUnico` | `DniUnicoValidator` (usa `UsuarioRepository`) | UNIQUE de `usuarios.dni` reflejada en la aplicación |
| `@CorreoUnico` | `CorreoUnicoValidator` (usa `UsuarioRepository`) | UNIQUE de `usuarios.email` (como `@UniqueEmail` de clase) |

La base de datos mantiene sus restricciones UNIQUE / NOT NULL / FOREIGN KEY como respaldo.

## 3. Interfaz `Validator` + `@InitBinder` — paquete `validacion`
| Validador | Operación CRUD | Reglas que relacionan varios campos |
|---|---|---|
| `SolicitudValidator` | Create solicitud | monto entre S/ 300 y S/ 50 000; monto ≤ 12 × ingreso; monto < S/ 1 000 ⇒ plazo ≤ 12 meses; motivo ≥ 5 caracteres |
| `RegistroClienteValidator` | Create cliente | la contraseña no contiene DNI, nombre, apellido ni correo; celular no repetido; dirección completa |
| `UsuarioValidator` | Create / Update usuario | rol existente; si se envía contraseña (opcional al editar) debe ser segura |
| `VerificacionDocumentoValidator` | Update documento | rechazar o pedir información exige motivo; recibo de tercero exige parentesco; periodo no futuro |
| `FiltroSolicitudesValidator` | Read solicitudes | `desde` ≤ `hasta`, rango ≤ 1 año, `montoMin` ≤ `montoMax` |
| `FiltroUsuariosValidator` | Read usuarios | rol existente |

Se registran en cada controlador con `@InitBinder` (`Validadores.registrar(binder, ...)` solo añade los que
soportan el objeto del binder). Los errores se registran con `Rechazos.campo(...)`, equivalente a
`errors.rejectValue(...)` de las diapositivas pero compatible con `record` (que no tienen getters JavaBean).
Los parámetros de configuración están en `application.properties` (`app.prestamo.*`).

**Delete:** el sistema no borra físicamente; desactivar un usuario valida que exista (404) y que el
administrador no se desactive a sí mismo.

## 4. Filtro de datos de entrada
- **JSON** (`FiltroDatosConfig`): todo texto pasa por `FiltroTextoEntrada.limpiar` al deserializarse:
  quita etiquetas HTML/`<script>` (XSS almacenado), caracteres de control, espacios sobrantes y convierte
  "" en null. Las contraseñas y tokens se excluyen.
- **Parámetros y formularios** (`FiltroParametrosAdvice`): `@InitBinder` global con `StringTrimmerEditor`.

## 5. Filtros de búsqueda validados
- `GET /api/solicitudes?estado=&dni=&texto=&desde=&hasta=&montoMin=&montoMax=&riesgo=`
- `GET /api/admin/usuarios?texto=&rol=&activo=`

Primero se aplica la regla de acceso (el cliente solo ve lo suyo) y luego los filtros: un filtro nunca amplía lo visible.
Un filtro inválido responde `400 DATOS_INVALIDOS` con el detalle de cada campo.
