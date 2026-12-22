# Forja (Android)

Esta app Android trae la misma página que la versión web, metida en un WebView.
Pide iniciar sesión con tu cuenta de Forja. Los datos se guardan en el teléfono (localStorage del WebView)
y se sincronizan con tu cuenta, así que sin internet sigue funcionando y se pone al día al reconectar.
Con internet carga la fuente Archivo; sin internet usa la fuente del sistema.

## Generar el APK (Android Studio)

1. Descomprime el .zip y abre la carpeta `Forja-Android` con **File > Open**.
2. Espera a que termine el **Gradle Sync** (la primera vez descarga Gradle 8.9 y el plugin de Android; tarda unos minutos).
   - ⚠ Si Android Studio te pide actualizar el *Android Gradle Plugin*, acepta el **Upgrade Assistant**.
   - ⚠ Si dice que falta el SDK 35, instálalo desde **Tools > SDK Manager > Android 15 (API 35)**.
3. Menú **Build > Build App Bundle(s) / APK(s) > Build APK(s)**.
4. Cuando termine, toca **locate** en el aviso. El archivo es:
   `app/build/outputs/apk/debug/app-debug.apk`

## Instalarlo en tu celular

- **Con cable:** activa *Opciones de desarrollador > Depuración USB*, conecta el celular y dale **Run ▶** en Android Studio.
- **Sin cable:** pásate `app-debug.apk` (Drive, WhatsApp, USB), ábrelo en el celular y permite *Instalar apps desconocidas* para esa app.

## Qué hace distinto a la versión web

| Función | Cómo funciona en el APK |
|---|---|
| Datos | Se guardan en el teléfono (no en tu cuenta de Claude) |
| Spotify | Los enlaces abren la app de Spotify; la música sigue sonando mientras vuelves a entrenar |
| Pantalla | Se queda encendida mientras hay una sesión abierta |
| Vibración y voz | Usa el vibrador y la voz en español del teléfono |
| Botón atrás | Cierra el temporizador o pausa la sesión antes de salir |
| Respaldo | "Compartir respaldo" lo manda a Drive, WhatsApp o donde quieras |
| Recordatorios | En Plan → Ajustes: hora y días; avisa qué día toca y no suena si ese día ya entrenaste |

El identificador de la app es `com.forja.app` (desde la versión 2.0, pensando en Google Play). El código Java sigue en la carpeta `com/entreno/app` y el regreso del login con Google sigue usando `com.entreno.app://login-callback`; eso no cambia nada para quien usa la app.

Las notificaciones push usan Firebase: `app/google-services.json` va en el repositorio (no es secreto; igual queda dentro del APK). La clave privada de la cuenta de servicio **no** va aquí: se guarda como secreto `FCM_SERVICE_ACCOUNT` en Supabase → Edge Functions.

## Pasar tus datos de la web al APK

1. En la versión web: **Plan > Respaldo > Descargar respaldo** (o Copiar respaldo).
2. En el APK: **Plan > Respaldo > Importar archivo** (o pega el texto en "Pegar un respaldo como texto").

## Actualizar la app cuando cambie la página

Reemplaza `app/src/main/assets/index.html` por la versión nueva, sube `versionCode` en
`app/build.gradle` (por ejemplo de 1 a 2) y vuelve a generar el APK. Al instalarlo encima
no se borran tus datos.

## APK automático (GitHub Actions)

Cada push a `main` que toque `android/` o `web/index.html` compila el APK en GitHub
(`.github/workflows/android.yml`) y lo publica en **Releases**:
https://github.com/allan-gomez-creator/Forja/releases/latest

Para que ese APK se instale encima del que ya tienes, GitHub debe firmarlo con tu misma
llave de depuración. Se guarda una sola vez como secreto `DEBUG_KEYSTORE_B64`
(Settings → Secrets and variables → Actions). Esta llave sirve para uso personal; para
publicar en Play Store haría falta una llave de *release*.
