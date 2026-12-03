# Verificación en dos pasos (2FA) por correo — RF32

## Cómo funciona
1. El usuario ingresa correo/DNI y contraseña (**primer factor**).
2. El sistema genera un código de **6 caracteres** (dígitos y **1, 2 o 3 letras**, sin caracteres
   especiales; p. ej. `4K82B7`) con `SecureRandom` y lo envía al correo registrado.
3. El usuario ingresa el código (**segundo factor**). Solo entonces recibe sus roles / token de acceso.

| Regla | Valor (application.properties) |
|---|---|
| Validez del código | 5 min (`app.seguridad.dos-factores.minutos-validez`) |
| Intentos por código | 5; al 5.º fallo se anula y hay que volver a ingresar la contraseña |
| Espera para reenviar | 60 s |
| Máximo de envíos | 5 cada 15 min por usuario |
| Almacenamiento | solo HMAC-SHA256 del código (nunca el código); comparación en tiempo constante |
| Un código vigente | pedir uno nuevo anula el anterior; cada código es de un solo uso |

Letras usadas: A-Z sin **I** ni **O** (para no confundirlas con 1 y 0). No distingue mayúsculas.

## Dónde está
- **API REST** (frontend HTML/JS): `POST /api/auth/login` → `{requiereSegundoFactor, desafio, correoDestino,...}`
  → `POST /api/auth/2fa/verificar {desafio, codigo}` → token JWT. `POST /api/auth/2fa/reenviar {desafio}`.
  El `desafio` es un JWT de tipo `2fa` (10 min) que el filtro JWT **rechaza** para usar la API.
- El mismo código de 6 caracteres se usa para **verificar el correo al registrarse**: la cuenta no se guarda
  en la base de datos hasta ingresarlo (ver docs/politica-credito.md).
- La versión Thymeleaf se retiró del backend.

## Configurar el correo (Gmail)
1. En la cuenta de Google: **Seguridad → Verificación en dos pasos** (debe estar activa).
2. **Seguridad → Contraseñas de aplicaciones** → crear una para "Correo" → copiar las 16 letras.
3. En IntelliJ → Run → Edit Configurations → Environment variables:
   `MAIL_USERNAME=tucorreo@gmail.com;MAIL_PASSWORD=xxxxxxxxxxxxxxxx`
4. Para la exposición con las cuentas `@demo.com` (que no existen), agregar `CORREO_PRUEBAS=tucorreo@gmail.com`:
   sus códigos llegarán a ese buzón.

Sin `MAIL_USERNAME`, el código se muestra en la **consola de IntelliJ** (modo desarrollo, bloqueado con el
perfil `prod`). Para desactivar el 2FA en pruebas: `DOS_FACTORES=false`.

## Auditoría
`LOGIN_PASO_1`, `2FA_CODIGO_ENVIADO`, `2FA_VERIFICADO`, `2FA_FALLIDO`, `2FA_BLOQUEADO`, `2FA_EXPIRADO`,
`2FA_LIMITE_ENVIOS`, `LOGIN`. Nunca se registra el código.
