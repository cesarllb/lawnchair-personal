# Actualización de prueba de Personal 6.1

Este directorio permite aplicar los cambios a una copia local de **Lawnchair Personal v6**. Conserva el Estudio y las personalizaciones que todavía faltan en el proyecto Gradle. La APK original, las claves y las aplicaciones generadas quedan fuera del repositorio.

## Compilar y comprobar

Usa Python 3.10 o posterior, JDK 21, Apktool 2.12.1 y el SDK de Android con plataforma 37.2 y Build Tools 37.0.0. Define `ANDROID_HOME` y añade el JDK al `PATH`. Ejecuta estos comandos desde este directorio.

```sh
python3 tests/test.py
bash build.sh /ruta/Lawnchair-Personal-v6.apk /ruta/apktool.jar /ruta/Personal-6.1.apk
```

El script comprueba los hashes de la APK y de Apktool en `base.py`. Necesita un nombre de salida libre y muestra el directorio temporal al arrancar. La firma de prueba se conserva en `~/.android/personal-test.jks`. Para reutilizar una clave de pruebas propia con la contraseña de depuración de Android, define `PERSONAL_KEYSTORE` antes de compilar. Una clave distinta impide actualizar una instalación existente. El paquete `app.lawnchair.debu6` puede convivir con el original.

## Cambios

- **Dock**. Los accesos del escritorio y de búsqueda abren Ajustes → Dock. El selector «Buscar · Widgets del dock» controla qué opciones se muestran. El modo, la visibilidad y las etiquetas terminan de guardarse aunque se cierre la pantalla. Cambiar la cuadrícula del escritorio conserva las columnas del dock.
- **Estudio**. La animación se sincroniza con el refresco de pantalla al interactuar y espacia las actualizaciones en reposo. La geometría del patrón se conserva durante los desplazamientos. Los adornos individuales siguen la posición de sus iconos.
- **Gaussiano**. En Android 12 o posterior con aceleración gráfica, la capa del Estudio alimenta los filtros de cada zona antes de dibujar iconos y widgets. Cada intensidad reutiliza su propio filtro. La foto se procesa aparte, con muestreo adaptativo. Si Android oculta la imagen, se intenta el desenfoque de ventana en el escritorio cuando el dispositivo lo admite. El acceso a la imagen se vuelve a intentar al reanudar el launcher.
- **Compatibilidad**. En versiones anteriores a Android 12 se mantiene el desenfoque de fotos accesibles. La vista previa del Estudio usa una imagen fija. El control Gaussiano ajusta un desenfoque bidimensional.

## Verificar en Android

1. Instala como actualización de Lawnchair Dock Test 6. Abre Editar dock desde el escritorio y desde Ajustes. Activa el dock y elige Widgets del dock. Prueba Dividir la fila y selecciona un widget en cada espacio.
2. Cambia a búsqueda, vuelve inmediatamente a Inicio y abre el editor de nuevo. Repite con etiquetas, filas y visibilidad. Cambia después las filas de la cuadrícula del escritorio. Comprueba que las columnas del dock se conservan.
3. Elige un patrón del Estudio con degradado y movimiento dinámico. En Opacidad y desenfoque selecciona Escritorio, Gaussiano y opacidad del color del 15 %. Compara intensidades 1 y 50. Pulsa Aplicar en cada caso. Comprueba que los iconos y los widgets siguen nítidos. Repite con la zona Dock. El 100 % de opacidad del color tapa el fondo.
4. Cambia de página, mueve un icono con adorno y desactiva el patrón. Comprueba que no quedan imágenes anteriores. Para una foto que Android no permita leer, aplícala desde la galería de Lawnchair.
5. Para comparar fluidez, usa el mismo diseño, densidad, movimiento y frecuencia de pantalla en ambas versiones. Restablece las estadísticas con `adb shell dumpsys gfxinfo app.lawnchair.debu6 reset`, repite los mismos gestos y captura `adb shell dumpsys gfxinfo app.lawnchair.debu6 framestats`. La prueba de JVM simula las API de dibujo y no mide tiempos del teléfono.
