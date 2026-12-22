# Seguridad de Forja

Revisión de los 20 puntos de seguridad antes de publicar (13 de diciembre de 2026).

✅ cumple · 🟡 cumple con matices o depende de un ajuste en el panel · ➖ no aplica

| # | Punto | Estado | Cómo lo cumple Forja |
|---|---|---|---|
| 1 | Ocultar API keys | ✅ | En el código solo está la clave **publishable** de Supabase, que es pública por diseño. La clave `service_role` / secret no está en ningún archivo. |
| 2 | Eliminar secretos de Git | ✅ | Se revisó todo el historial con búsquedas de claves privadas, tokens de GitHub/AWS, JWT, contraseñas y archivos `.jks`/`.keystore`/`.env`: no hay ninguno. El `.gitignore` excluye llaves de firma y `local.properties`. |
| 3 | Key pública para la DB | ✅ | La app usa `sb_publishable_…`, no la clave `anon` antigua ni la secreta. |
| 4 | Row Level Security | ✅ | `forja_data` tiene RLS activo con políticas `select`, `insert` y `update` limitadas a `auth.uid() = user_id`. El revisor de seguridad de Supabase no reporta problemas de RLS. |
| 5 | Encriptar datos sensibles | 🟡 | Supabase cifra en reposo y todo viaja por HTTPS. En el celular los datos viven en el almacenamiento privado de la app, al que otras apps no pueden entrar. Las fotos nunca salen del dispositivo. No hay datos de pago ni documentos. |
| 6 | Forzar la autenticación | ✅ | El rol `anon` no tiene ningún permiso sobre la tabla: sin sesión, la API responde vacío o con error. En Android se suma el bloqueo con huella, rostro o PIN. |
| 7 | Restringir acceso a registros | ✅ | Cada usuario solo ve su propia fila: la regla compara el dueño con el usuario del token, no solo que haya sesión (evita IDOR/BOLA). |
| 8 | Bloquear manipulación de campos | ✅ | `WITH CHECK` impide cambiar el `user_id` a otro usuario. `updated_at` lo pone un trigger en el servidor. La tabla exige que `data` sea un objeto JSON. |
| 9 | Proteger session cookies | ✅ | No se usan cookies. Los tokens se guardan en el almacenamiento de la app, duran poco (1 h) y se renuevan; al cerrar sesión se revoca el token en Supabase. La web publicada lleva CSP para frenar scripts externos. |
| 10 | Hashear contraseñas | ✅ | Supabase Auth guarda las contraseñas con bcrypt; la app nunca las guarda. |
| 11 | Rate limiting | 🟡 | Supabase Auth limita los intentos de inicio de sesión, registro y envío de correos. Las consultas a la tabla usan los límites por defecto del plan. |
| 12 | Protección contra bots | 🟡 | Como la app es personal, lo más fuerte es **desactivar los registros nuevos** después de crear la cuenta (panel de Supabase → Auth → Email). Si algún día se abre al público: activar CAPTCHA (Turnstile/hCaptcha) en Supabase Auth. |
| 13 | Parametrizar queries | ✅ | No hay SQL armado en la app. Las consultas van por la API REST de Supabase (PostgREST), que las parametriza; el id de usuario se codifica con `encodeURIComponent`. |
| 14 | Validar inputs | ✅ | Correo y contraseña se validan antes de enviar; números con `parseFloat` y límites; textos con largo máximo; respaldos importados se validan campo por campo. En la base de datos, el JSON tiene un tope de ~5 MB. |
| 15 | Sanitizar contenido | ✅ | Todo texto que viene del usuario o de la nube pasa por `esc()` o `textContent` antes de mostrarse. Los enlaces solo se aceptan con `https://`, y los videos fijados solo si son de YouTube. |
| 16 | Restringir archivos | ✅ | Respaldos: solo `.json`, máximo 5 MB, validados antes de usarse. Fotos: solo imágenes, se reducen a 1080 px y no se suben a ningún servidor. |
| 17 | Devolver datos necesarios | ✅ | La app pide solo `data, updated_at` de la fila propia. No hay listados de usuarios. |
| 18 | Security headers | ✅ | `netlify.toml` define CSP, `X-Frame-Options: DENY`, `nosniff`, `Referrer-Policy`, `Permissions-Policy`, HSTS y COOP. |
| 19 | Forzar HTTPS | ✅ | Supabase y Netlify solo sirven HTTPS (con HSTS). En Android, `usesCleartextTraffic="false"` bloquea cualquier conexión sin cifrar. |
| 20 | Escanear dependencias | ✅ | La web no tiene dependencias. Android usa 4 librerías oficiales de AndroidX/Kotlin con versión fija; Dependabot (`.github/dependabot.yml`) avisa cada semana si hay versiones con fallos. |

## Amigos (versión 1.9)

El esquema está en `supabase/amigos.sql`.

- **Perfil mínimo:** `forja_profiles` guarda el código de amigo, el apodo y, solo si la persona activa *Compartir mi progreso*, un resumen (días de la semana, racha, número de sesiones y récords, nombre de la rutina y series por músculo). Nunca se comparten pesos, notas, fotos, medidas ni el correo.
- **Si no comparte, no se guarda resumen:** `forja_me` guarda `{}` cuando el interruptor está apagado, y al apagarlo borra el resumen anterior.
- **Código difícil de adivinar:** 8 caracteres de un alfabeto de 32 (más de un billón de combinaciones), generado en la base de datos con `gen_random_bytes`.
- **Las tablas solo dejan leer lo propio:** RLS en `forja_profiles` (tu fila) y en `forja_friends` (tus solicitudes). Nadie puede insertar, cambiar ni borrar filas directamente; no hay permisos de escritura para `anon` ni `authenticated`.
- **Todo lo demás pasa por funciones** (`forja_me`, `forja_add_friend`, `forja_answer_friend`, `forja_remove_friend`, `forja_friends_list`), que usan `auth.uid()`, tienen `search_path` vacío y solo las puede ejecutar `authenticated`. La lista de amigos solo devuelve el resumen de alguien si ya son amigos **y** esa persona comparte.
- **Límite de solicitudes:** máximo 30 solicitudes pendientes enviadas por cuenta.
- Al borrar una cuenta en Supabase se borran su perfil y sus amistades (`on delete cascade`).

## Notificaciones push (versión 2.0)

- Los tokens de cada celular se guardan en `forja_push`, sin acceso directo desde la app: solo con `forja_push_register` / `forja_push_unregister` (para tu propia cuenta). Al cerrar sesión se borra el token.
- La función `forja-push` exige sesión y solo avisa por solicitudes reales que todavía no se han notificado (columnas `req_n` y `acc_n`): no sirve para mandar avisos a cualquiera ni para repetirlos.
- La clave de Firebase (`FCM_SERVICE_ACCOUNT`) vive solo en los secretos de Supabase, nunca en la app ni en GitHub.
- En Android, el token solo pasa a la web si tiene un formato seguro, y la notificación solo abre la propia app.

## Ajustes que se hacen en el panel de Supabase

1. **Contraseñas** — Auth → proveedor Email: mínimo 8 caracteres y exigir minúsculas, mayúsculas, números y símbolos. La app ya pide lo mismo al crear la cuenta.
2. **Registros nuevos** — después de crear tu cuenta, desactivar *Allow new users to sign up*.
3. **Contraseñas filtradas** — la protección con HaveIBeenPwned solo está en el plan Pro.
4. **Contraseña actual al cambiarla** — Auth → proveedor Email: exigir la contraseña actual. La app ya la pide y la comprueba; con esto Supabase también la exige.
5. **Google** — solo se aceptan las URL de regreso de *URL Configuration → Redirect URLs* (`com.entreno.app://login-callback` y la web publicada).

## WebView de Android

- Solo carga la app desde `assets/`; cualquier otro enlace se abre fuera.
- Sin acceso a archivos (`setAllowFileAccess(false)`, `setAllowContentAccess(false)`).
- El puente `window.Android` solo existe en la WebView principal; el visor de videos no lo tiene.
- `openAuth()` solo abre direcciones que empiezan por `https://qwtayqwnzugomnobgyxw.supabase.co/auth/v1/authorize?`.
- El regreso de Google (`com.entreno.app://login-callback`) solo acepta un `code` con letras, números y guiones; el código sirve una sola vez y además necesita el `code_verifier` (PKCE) que la app guardó antes de abrir Google, así que otra app que lo intercepte no puede usarlo.
- `shareImage()` solo acepta imágenes PNG y las comparte desde la caché con `FileProvider` (permiso de lectura temporal).
