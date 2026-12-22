<p align="center">
  <img src="docs/logo.png" width="96" alt="Logo de Forja">
</p>

<h1 align="center">Forja</h1>

<p align="center"><a href="https://github.com/allan-gomez-creator/Forja/actions/workflows/android.yml"><img src="https://github.com/allan-gomez-creator/Forja/actions/workflows/android.yml/badge.svg" alt="APK de Android"></a> <a href="https://github.com/allan-gomez-creator/Forja/actions/workflows/pruebas.yml"><img src="https://github.com/allan-gomez-creator/Forja/actions/workflows/pruebas.yml/badge.svg" alt="Pruebas"></a><br><a href="https://forja-oficial.netlify.app/"><b>Abrir la versión web</b></a> · <a href="https://github.com/allan-gomez-creator/Forja/releases/latest"><b>Descargar el APK más reciente</b></a></p>

<p align="center">
  App personal de entrenamiento para gimnasio y calistenia, pensada para ser constante.<br>
  Rutinas, temporizador de descanso, progreso por ejercicio, resumen semanal y logros.<br>
  <b>Web</b> (un solo archivo HTML) y <b>Android</b> (Java + WebView).
</p>

<p align="center">
  <img src="docs/capturas/hoy.png" width="200" alt="Pantalla Hoy">
  <img src="docs/capturas/sesion.png" width="200" alt="Sesión con temporizador de descanso">
  <img src="docs/capturas/progreso.png" width="200" alt="Gráfica de progreso por ejercicio">
  <img src="docs/capturas/resumen.png" width="200" alt="Resumen semanal">
</p>

<p align="center"><sub>Las capturas usan datos de ejemplo.</sub></p>

---

## Qué hace

| Área | Funciones |
|---|---|
| **Hoy** | Te dice qué día de la rutina toca, cómo vas en la semana y abre la música del día |
| **Entrenamiento libre** | Arma una sesión con los ejercicios que quieras (buscador agrupado por músculo o un ejercicio propio), añade o quita ejercicios durante la sesión; cuenta para la semana, los récords y el mapa del cuerpo sin cambiar el orden de la rutina |
| **Sesión** | Calentamiento y flexibilidad guiados parte por parte (temporizador y voz), series con kg y repeticiones, variantes por ejercicio, video de técnica, temporizador de descanso con aviso a los 10 s, cuenta 3-2-1 y voz; notas por ejercicio; en Android, el descanso se ve en la pantalla bloqueada y avisa al terminar |
| **Modo gimnasio** | Botones − / + para kg y reps, repetir la serie anterior con un toque y marcar la serie tocando su número |
| **Sobrecarga progresiva** | Según tu sesión anterior te dice si subir, mantener o bajar el peso, con meta de reps por serie; saltos de peso configurables (Auto, 1, 2, 2,5 o 5 kg) |
| **Récords personales** | Mayor peso, más reps con ese peso, 1RM estimado y mejores tiempos por ejercicio; aviso en vivo al romper un récord |
| **Plan** | Los días de tu rutina (de 2 a 6) con editor: nombre, series, objetivo, descanso, tipo, orden y superseries |
| **Mapa del cuerpo** | Silueta de frente y espalda pintada según las series por músculo (esta semana, o promedio semanal de 30 y 90 días); toca un músculo para ver el número. También en el resumen semanal |
| **Constancia** | Racha en semanas, mapa de días entrenados, gráfica por ejercicio o medida, medidas corporales, fotos de progreso (solo en el dispositivo), progresiones de calistenia e historial |
| **Calendario** | Los 12 meses con los días entrenados, totales del año, mejor mes y % de semanas con la meta |
| **Resumen semanal** | Días cumplidos, sesiones, series, kg y minutos comparados con la semana anterior, récords de la semana; se comparte como imagen vertical para historias |
| **Logros** | 20 logros por constancia, récords, volumen y calistenia, con animación al desbloquearlos |
| **Música** | Playlists de Spotify por día que se abren con un toque |
| **Cuenta** | Inicio de sesión con correo, contraseña con mayúsculas, minúsculas, números y símbolos, y sincronización en la nube (Supabase) para usarla en varios dispositivos; también Continuar con Google |
| **Perfil** | Se abre tocando el logo: apodo, foto, estadísticas, cambiar contraseña (pide la actual), bloqueo con huella, respaldo y cierre de sesión. Login obligatorio y recuperación de contraseña con código por correo |
| **Aviso de actualización** | Al abrir el APK revisa los Releases de GitHub; si hay una compilación más nueva muestra un aviso con el botón para descargarla. También hay un botón *Buscar actualización* en el perfil |
| **Notificaciones de amigos** | Aviso en el celular cuando alguien te envía una solicitud o acepta la tuya (Firebase Cloud Messaging + función `forja-push` de Supabase). Al tocarlo se abre la sección Amigos |
| **Amigos** | Código de amigo para agregarse, solicitudes, y comparación lado a lado: semana, racha, récords, mapa del cuerpo y series por músculo. Solo se comparte si cada persona lo activa, y nunca pesos, notas ni fotos |
| **Biblioteca de rutinas** | Cada cuenta elige su rutina entre 8, con filtros por días y para casa: *Mínimo efectivo* (2 días), *Cuerpo completo* y *En casa sin equipo* (3), *Fuerza y calistenia*, *Glúteo y cuerpo completo* y *Torso / Pierna* (4), *Torso, pierna y PPL* (5) y *Push Pull Legs* (6). Días, orden, descansos, calentamiento y consejos cambian según la rutina, y las ediciones de cada una se guardan aparte |
| **Bienvenida** | Cuenta nueva: confirma el correo con un código, elige apodo, rutina y meta semanal, y hace un recorrido guiado por la app y por su primera sesión. Preguntas frecuentes en el perfil |
| **Datos** | Guardado local, respaldo en archivo `.json` para pasar datos entre la web y Android |

### Solo en Android

- Bloqueo con huella, rostro o PIN al abrir la app y después de 1, 5, 10 o 30 minutos fuera de ella
- Recordatorios con alarma exacta los días y la hora que elijas; no suenan si ese día ya entrenaste
- La pantalla se mantiene encendida durante la sesión
- Vibración y voz en español nativas
- Videos de técnica dentro de la app, con pantalla completa y opción de fijar un video por ejercicio
- Botón atrás que pausa la sesión en vez de cerrar la app

<p align="center">
  <img src="docs/capturas/constancia.png" width="200" alt="Constancia">
  <img src="docs/capturas/logros.png" width="200" alt="Logros">
  <img src="docs/capturas/hoy-oscuro.png" width="200" alt="Modo oscuro">
</p>

## Tecnologías

**Web** · HTML, CSS y JavaScript sin librerías ni frameworks
- Gráficas en SVG dibujadas a mano, con tooltip y navegación con teclado
- Web Audio API para los sonidos del temporizador y Speech Synthesis para la voz
- `localStorage` para los datos e `IndexedDB` para las fotos
- Modo claro y oscuro, y animaciones que respetan `prefers-reduced-motion`

**Nube** · Supabase (Auth + Postgres)
- Tabla `forja_data` con una fila por usuario y Row Level Security: cada quien solo lee y escribe lo suyo ([`supabase/esquema.sql`](supabase/esquema.sql))
- Llamadas REST con `fetch`, sin SDK; sincronización que trae, combina y sube los cambios, incluidas las sesiones borradas

**Android** · Java, minSdk 26, targetSdk 35
- `WebView` + `WebViewAssetLoader` para servir la app desde `assets/`
- Puente `@JavascriptInterface` entre la página y el sistema (vibración, voz, pantalla encendida, compartir, recordatorios)
- `AlarmManager` con alarmas exactas, `BroadcastReceiver` para reprogramar al reiniciar y notificaciones con canal propio
- `TextToSpeech` en español y selector de archivos para importar respaldos

```
web/index.html  ──►  android/app/src/main/assets/index.html
                         │
          window.Android │  @JavascriptInterface
                         ▼
   MainActivity ── Reminders ── ReminderReceiver / BootReceiver
        └── VideoDialog (videos de técnica)
```

## Seguridad

Revisión de 20 puntos (claves, RLS, validación, cabeceras, HTTPS, dependencias…) en [`docs/SEGURIDAD.md`](docs/SEGURIDAD.md).

## Estructura

```
forja/
├── web/
│   └── index.html            # La app completa (abre este archivo en el navegador)
├── android/                  # Proyecto de Android Studio
│   ├── app/src/main/
│   │   ├── assets/index.html # Copia de la app web
│   │   ├── java/com/entreno/app/
│   │   │   ├── MainActivity.java
│   │   │   ├── Reminders.java
│   │   │   ├── ReminderReceiver.java
│   │   │   ├── BootReceiver.java
│   │   │   └── VideoDialog.java
│   │   └── res/              # Ícono, colores y textos
│   └── COMO-COMPILAR.md
├── netlify.toml              # Publicación web y cabeceras de seguridad
├── supabase/
│   └── esquema.sql           # Tabla y reglas de seguridad
└── docs/                     # Logo y capturas
```

## Cómo usarla

**Web:** abre `web/index.html` en el navegador.

**Android:**
1. Abre la carpeta `android/` en Android Studio y espera el Gradle Sync.
2. Ve a **Build → Build App Bundle(s) / APK(s) → Build APK(s)**, o conecta el celular y dale **Run ▶**.
3. Si cambias la app web, copia `web/index.html` a `android/app/src/main/assets/index.html`.

Más detalle en [`android/COMO-COMPILAR.md`](android/COMO-COMPILAR.md).

## Autor

**Allan Samuel Gómez Pérez** · Bogotá, Colombia · [@allan-gomez-creator](https://github.com/allan-gomez-creator)

## Pruebas automáticas

En `tests/` hay pruebas con Playwright que abren la app en un celular simulado y revisan el login,
las reglas de contraseña, los récords, las notas, el apodo y la pestaña Constancia, con Supabase simulado.
Corren solas en GitHub en cada push (`.github/workflows/pruebas.yml`). Para correrlas en tu computador:

```
npm ci
npx playwright install chromium
npx playwright test
```
