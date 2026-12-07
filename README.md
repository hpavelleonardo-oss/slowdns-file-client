# SlowDnsClient (`slowdns-file-client`)

Cliente Android ligero escrito en Kotlin con interfaz nativa programática (sin layouts XML ni `AppCompat`), compilado automáticamente mediante **GitHub Actions**.

## Características principales

* **Sin servidores fijos en el código:** los parámetros de conexión se cargan o configuran de forma externa y se guardan localmente con `SharedPreferences`.
* **Cuentas / perfiles desde sitio web:** permite consultar una URL (JSON o contenido `SLOWDNS_FILE_V1:...`) para rellenar y guardar los datos del perfil.
* **Importar y exportar `.file`:** genera y lee archivos `.file` codificados en Base64 (`SLOWDNS_FILE_V1:...`) para respaldar o compartir configuraciones.
* **Parámetros SlowDNS y perfil anti-DPI:** campos dedicados para **Servidor / IP**, **Nameserver (NS)**, **Public Key**, **Resolver DNS**, **Usuario**, **Contraseña** y **Perfil anti-DPI / Fragmentación**.
* **Compilación automática (CI/CD):** cada *push* a `main` o ejecución manual compila el APK debug y publica el artefacto `slowdns-client-apk`.

## Estructura del proyecto

* `.github/workflows/build.yml`: flujo de compilación con Java 17 y Gradle (`./gradlew assembleDebug`).
* `app/build.gradle`: configuración del módulo Android y Kotlin.
* `app/src/main/AndroidManifest.xml`: permisos de red (`INTERNET`, `ACCESS_NETWORK_STATE`), tema nativo del sistema y declaración de `.MainActivity`.
* `app/src/main/java/com/slowdns/client/MainActivity.kt`: interfaz programática, gestión de `SharedPreferences`, sincronización por URL e importación/exportación de archivos `.file`.

## Compilación e instalación

1. Sube o edita los archivos en la rama `main` de GitHub.
2. Entra en la pestaña **Actions** y espera a que el workflow **Build SlowDNS APK** finalice en verde.
3. Descarga el artefacto `slowdns-client-apk`, extrae el archivo `.apk` a una carpeta del dispositivo e instálalo.

## Nota técnica

Esta base implementa la interfaz, persistencia local, carga desde sitio web y manejo de archivos `.file`. Para establecer un túnel SlowDNS real y aplicar estrategias de evasión DPI a nivel de red/paquetes, se debe integrar el motor o binario de túnel correspondiente según la arquitectura del dispositivo.
