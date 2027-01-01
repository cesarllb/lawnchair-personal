# Actualización de prueba de Personal 6.3

Este directorio permite aplicar los cambios a una copia local de **Lawnchair Personal v6**. Conserva el Estudio y las personalizaciones que todavía faltan en el proyecto Gradle. La APK original, las claves y las aplicaciones generadas quedan fuera del repositorio.

## Compilar y comprobar

Usa Python 3.10 o posterior, JDK 21, Apktool 2.12.1 y el SDK de Android con plataforma 37.2 y Build Tools 37.0.0. Define `ANDROID_HOME` y añade el JDK al `PATH`. Ejecuta estos comandos desde este directorio.

```sh
python3 tests/test.py
bash tests/check-splat.sh
bash tests/check-search.sh
bash tests/check-drawer.sh
bash build.sh /ruta/Lawnchair-Personal-v6.apk /ruta/apktool.jar /ruta/Personal-6.3.apk
```

El script comprueba los hashes de la APK y de Apktool en `base.py`. Necesita un nombre de salida libre y muestra el directorio temporal al arrancar. La firma de prueba se conserva en `~/.android/personal-test.jks`. Para reutilizar una clave de pruebas propia con la contraseña de depuración de Android, define `PERSONAL_KEYSTORE` antes de compilar. Una clave distinta impide actualizar una instalación existente. El paquete `app.lawnchair.debu6` puede convivir con el original.

## Cajón de aplicaciones en 6.3

En **Opacidad y desenfoque → Cajón → Gaussiano**, activa **Gaussian Splatting 3D** y pulsa **Aplicar**. En inglés la ruta es **Opacity and blur → Drawer → Gaussian**. El interruptor está activado de forma predeterminada para el modo Gaussiano del cajón. Los modos Predeterminado y Transparencia conservan su comportamiento.

El cajón dibuja su propio planeta aunque Android no facilite la imagen de fondo. Si el patrón 3D está activo en el Estudio se usan su semilla, color, forma y densidad. En los demás casos el cajón usa un diseño integrado. La perspectiva cambia al deslizar y al inclinar el teléfono. **Profundidad 3D** ajusta el encuadre y el movimiento. El control de opacidad tiñe la escena. Al 100 % se ve solo el color y se pausa la animación. El ahorro de batería y la desactivación de animaciones del sistema dejan una vista estática.

Al desactivar el interruptor se recupera el desenfoque gaussiano de la imagen de fondo. Ese modo depende de las imágenes que Android permita leer y puede mostrar el aviso de transparencia. El interruptor solo se guarda al aplicar cambios y no se copia a las demás zonas.

El parche de `drawer/` coloca la escena entre el color del panel y el contenido de la lista, con el recorte de la hoja cuando corresponda. `tests/check-drawer.sh` usa dobles de Android para comprobar el ciclo de vida y la configuración. `tests/check-splat.sh` prueba la proyección geométrica y puede generar vistas de referencia, incluida una con un tinte oscuro del 60 % y profundidad 40.

## Novedades de 6.2

En el **Estudio de fondos**, selecciona **Gaussian Splatting 3D** y pulsa **Aplicar**. La escena se genera a partir de una semilla e incluye un planeta, anillos, dos lunas y estrellas. El patrón activa el movimiento dinámico al seleccionarlo. La densidad regula el detalle y el control de forma ajusta el encuadre. También puedes cambiar el color, la opacidad y el movimiento. La escena está integrada en el launcher. La importación de modelos externos y la reconstrucción a partir de fotos quedan fuera de esta versión.

`OrbitalCloud.java` proyecta el centro y la covarianza de cada gaussiana 3D y ordena el resultado de atrás hacia delante. `SplatRenderer.java` reutiliza las texturas y envía las elipses en una sola llamada a Canvas en Android 10 y posteriores. En Android 8 y 9 con aceleración por hardware las dibuja individualmente. `Tilt.java` calibra la postura inicial al volver al escritorio y registra el sensor solo mientras el fondo dinámico puede animarse.

En la **búsqueda de aplicaciones**, Enter, Intro del teclado numérico y las acciones Buscar, Ir o Hecho abren la app destacada o la primera app visible. Si todavía se están actualizando los resultados, el controlador espera hasta medio segundo. Cambiar el texto, cerrar la búsqueda o perder el foco cancela la apertura pendiente. Los resultados web y las sugerencias de la tienda quedan excluidos.

Para generar imágenes de referencia, pasa a `bash tests/check-splat.sh` la ruta de un directorio existente. La prueba valida la proyección en 15 combinaciones de tamaño y densidad. La prueba de búsqueda ejecuta el controlador del proyecto Gradle con dobles de Android.

## Cambios que se conservan de 6.1

- **Dock**. Los accesos del escritorio y de búsqueda abren Ajustes → Dock. El selector «Buscar · Widgets del dock» controla qué opciones se muestran. El modo, la visibilidad y las etiquetas terminan de guardarse aunque se cierre la pantalla. Cambiar la cuadrícula del escritorio conserva las columnas del dock.
- **Estudio**. La animación se sincroniza con el refresco de pantalla al interactuar y espacia las actualizaciones en reposo. La geometría del patrón se conserva durante los desplazamientos. Los adornos individuales siguen la posición de sus iconos.
- **Gaussiano**. En Android 12 o posterior con aceleración gráfica, la capa del Estudio alimenta los filtros de cada zona antes de dibujar iconos y widgets. Cada intensidad reutiliza su propio filtro. La foto se procesa aparte, con muestreo adaptativo. Si Android oculta la imagen, se intenta el desenfoque de ventana en el escritorio cuando el dispositivo lo admite. El acceso a la imagen se vuelve a intentar al reanudar el launcher.
- **Compatibilidad**. En versiones anteriores a Android 12 se mantiene el desenfoque de fotos accesibles. La vista previa del Estudio usa una imagen fija. El control Gaussiano ajusta un desenfoque bidimensional.

## Verificar en Android

1. Instala como actualización de Lawnchair Dock Test 6. Abre Editar dock desde el escritorio y desde Ajustes. Activa el dock y elige Widgets del dock. Prueba Dividir la fila y selecciona un widget en cada espacio.
2. Cambia a búsqueda, vuelve inmediatamente a Inicio y abre el editor de nuevo. Repite con etiquetas, filas y visibilidad. Cambia después las filas de la cuadrícula del escritorio. Comprueba que las columnas del dock se conservan.
3. Elige un patrón del Estudio con degradado y movimiento dinámico. En Opacidad y desenfoque selecciona Escritorio, Gaussiano y opacidad del color del 15 %. Compara intensidades 1 y 50. Pulsa Aplicar en cada caso. Comprueba que los iconos y los widgets siguen nítidos. Repite con la zona Dock. El 100 % de opacidad del color tapa el fondo.
4. Cambia de página, mueve un icono con adorno y desactiva el patrón. Comprueba que no quedan imágenes anteriores. Para una foto que Android no permita leer, aplícala desde la galería de Lawnchair.
5. Aplica Gaussian Splatting 3D. Inclina el móvil en los dos ejes y observa cómo cambian la perspectiva de los anillos y la posición relativa de las lunas. Prueba el modo estático, vuelve a dinámico y activa el ahorro de batería. Guarda el diseño y vuelve a cargarlo. Comprueba también un diseño anterior.
6. En el cajón, escribe un nombre y pulsa Enter de inmediato. Prueba con varias apps, una búsqueda sin coincidencias y una consulta vacía. Repite con el botón Buscar del teclado en pantalla. Solo debe abrirse una aplicación de la consulta actual.
7. Con un fondo del sistema que Lawnchair no pueda leer, activa Gaussiano en el cajón y verifica que la vista previa muestre el planeta. Aplica un tinte del 60 % y profundidad 40. Abre el cajón despacio, invierte el gesto, ábrelo del todo e inclina el teléfono. Comprueba el recorte de las esquinas, la nitidez de las etiquetas y el comportamiento al abrir la búsqueda o las categorías. Repite con ahorro de batería, al girar la pantalla y al volver de otra aplicación.
8. Desactiva el interruptor y sal sin aplicar para verificar que el cambio se descarta. Después desactívalo, aplica y comprueba que vuelve el control de desenfoque. Comprueba que las demás zonas siguen usando su configuración anterior.
9. Para comparar fluidez, usa el mismo diseño, densidad, movimiento y frecuencia de pantalla en ambas versiones. Restablece las estadísticas con `adb shell dumpsys gfxinfo app.lawnchair.debu6 reset`, repite los mismos gestos y captura `adb shell dumpsys gfxinfo app.lawnchair.debu6 framestats`. Las pruebas de JVM no miden tiempos del teléfono.
