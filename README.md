# ASO · All Social in One

Todas tus redes y apps en un solo lugar, con pestañas de colores. Versión **0.3.0**.

| Carpeta | Qué es |
|---|---|
| `app/` + archivos Gradle | App Android (Kotlin, WebView). |
| `docs/index.html` | Prototipo en HTML con la visión completa (Pro, espacios, bandeja…). |
| `.github/workflows/` | Compilación automática del APK en GitHub. |

## Qué trae la app (v0.3)
- Barra superior con **atrás, adelante, recargar, dirección, 🔍 búsqueda universal y 📨 enviar enlace a otra pestaña**.
- Pestañas abajo estilo Excel (franja de color por app) con **iconos** (logos dibujados lo más parecidos posible; puedes poner una imagen de tu galería).
- Botones **+**, **◁ atrás tipo Android**, **🎙** (1 toque: nota de voz · 2 toques: captura) y **⚙ Ajustes**.
- **Código de acceso** con una frase distinta cada vez (código inicial **1234**; cámbialo y escribe tus frases en Ajustes → Seguridad).
- **Ajustes completos**: tema claro/oscuro, vista escritorio (`www.`) o móvil (`m.`), pestañas con iconos/nombres/ambos, color del tema, apps (agregar, editar, ordenar, quitar), notas y capturas, descargas, abrir enlaces en ASO, inicio de sesión, ASO Pro (informativo).
- Vuelve a la última pestaña; descargas; abre enlaces de otras apps si eliges ASO como navegador.

## 1. Actualizar el repositorio de GitHub
1. Descomprime el zip.
2. En tu repositorio: **Add file → Upload files** y arrastra el contenido de la carpeta `ASO` (sin `.github`, que no cambió). Se reemplazan los archivos que ya existían y se agregan los nuevos.
3. **Commit changes**. La compilación arranca sola en la pestaña **Actions** (o **Build APK → Run workflow**).

## 2. Bajar el APK
Actions → ejecución terminada ✅ → abajo, **Artifacts → ASO-debug-apk** → descomprime e instala `app-debug.apk`. Si ya tenías ASO instalada, se actualiza encima.

## 3. Compilar en el computador
Android Studio → abrir la carpeta → *Build → Build APK(s)*. Usa Gradle 8.13 y JDK 17.

## 4. Play Store
- Cambia `com.aso.app` por tu identificador antes de subir (`app/build.gradle.kts` y la carpeta `java/com/aso/app`).
- Crea el keystore y los secretos `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` y ejecuta **Release firmado** para obtener el `.aab`:
```bash
keytool -genkeypair -v -keystore aso.jks -alias aso -keyalg RSA -keysize 2048 -validity 10000
base64 -w0 aso.jks
```
- Apunta a API 36 (ya configurado). Para la suscripción usa Play Billing Library 8 o superior.
- Hace falta política de privacidad pública (plantilla en `PRIVACY_POLICY.md`). La app usa micrófono solo para las notas de voz.
- Riesgos: apps que solo muestran sitios ajenos pueden rechazarse como "WebView spam"; no uses logos ni nombres de marcas en la ficha.

## 5. Inicio de sesión
ASO guarda la sesión de cada sitio, así que se inicia sesión una vez. **No puede reutilizar la sesión de otra app instalada** (Android aísla los datos de cada app). Para no recordar contraseñas: autocompletado del teléfono (Google o Samsung Pass) y llaves de acceso; los WebView de ASO ya están marcados para ofrecerlos. Algunos sitios (por ejemplo "Iniciar sesión con Google") pueden bloquear el inicio dentro de un WebView.

## 6. Hoja de ruta
- [x] Barra superior, iconos, ajustes completos, código de acceso, notas y capturas, búsqueda y envío entre pestañas
- [ ] ASO Pro real: espacios, temas, bienestar digital (Play Billing)
- [ ] Bandeja unificada (Acceso a notificaciones)
- [ ] Subida de archivos desde los sitios, música en segundo plano
