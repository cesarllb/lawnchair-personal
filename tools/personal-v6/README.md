# Actualización de prueba de Personal 9.8

Este directorio permite aplicar los cambios a una copia local de **Lawnchair Personal v6**. Conserva el Estudio y las personalizaciones que todavía faltan en el proyecto Gradle. La APK original, las claves y las aplicaciones generadas quedan fuera del repositorio.

## Compilar y comprobar

Usa Python 3.10 o posterior, JDK 21, Apktool 2.12.1 y el SDK de Android con plataforma 37.2 y Build Tools 37.0.0. Define `ANDROID_HOME` y añade el JDK al `PATH`. Ejecuta estos comandos desde este directorio.

```sh
python3 tests/test.py
python3 tests/dock/check-preview.py
python3 tests/dock/check-layout.py
python3 tests/dock/check-shortcut-fit.py
python3 tests/dock/check-bar.py
python3 tests/dock/check-controls.py
python3 tests/home/check-app-card.py
python3 tests/home/check-hold-actions.py
python3 tests/dock/check-system.py
python3 tests/dock/check-deck.py
python3 tests/dock/check-intents.py
python3 tests/dock/check-reorder.py
python3 tests/folders/check-closing.py
python3 tests/wall/check.py
python3 tests/wall/check-performance.py
python3 tests/folders/check-quick-widgets.py
python3 tests/folders/check-nested-model.py
python3 tests/folders/check-nested-moves.py
python3 tests/home/check-app-double-tap.py
python3 tests/home/check-app-window.py
bash tests/check-splat.sh
bash tests/check-search.sh
bash tests/check-drawer.sh
bash tests/input/check.sh
bash tests/personalize/check.sh
out=$(mktemp -d)
javac -d "$out" folders/java/app/lawnchair/personal/ShelfSize.java tests/folders/ShelfSizeTest.java
java -ea -cp "$out" app.lawnchair.personal.ShelfSizeTest
javac -d "$out" folders/java/app/lawnchair/personal/WidgetGrid.java tests/folders/WidgetGridTest.java
java -ea -cp "$out" app.lawnchair.personal.WidgetGridTest
python3 tests/large/check.py
python3 tests/folders/check-session.py
python3 tests/folders/check-art.py
python3 tests/folders/check-icons.py
python3 tests/folders/check-radial.py
javac -d "$out" folders/java/app/lawnchair/personal/WidgetPull.java tests/folders/WidgetPullTest.java
java -ea -cp "$out" app.lawnchair.personal.WidgetPullTest
python3 tests/folders/check-widget-pull.py
python3 tests/folders/check-tabs.py
javac -d "$out" folders/java/app/lawnchair/personal/FolderSizes.java tests/folders/FolderSizesTest.java
java -ea -cp "$out" app.lawnchair.personal.FolderSizesTest
javac -d "$out" folders/java/app/lawnchair/personal/Orbit{Layout,Wheel}.java tests/folders/Orbit{Layout,Wheel}Test.java
java -ea -cp "$out" app.lawnchair.personal.OrbitWheelTest
java -ea -cp "$out" app.lawnchair.personal.OrbitLayoutTest
python3 tests/appearance/check.py
python3 tests/pillgeometry/check.py
javac -d "$out" dock/java/app/lawnchair/personal/DockShape.java tests/dock/DockShapeTest.java
java -ea -cp "$out" app.lawnchair.personal.DockShapeTest
javac -d "$out" dock/java/app/lawnchair/personal/QuickAction.java tests/dock/QuickActionTest.java
java -ea -cp "$out" app.lawnchair.personal.QuickActionTest
javac -d "$out" dock/java/app/lawnchair/personal/{QuickAction,QuickDraft,QuickGrid}.java tests/dock/{QuickDraftTest,QuickGridTest}.java
java -ea -cp "$out" app.lawnchair.personal.QuickDraftTest
java -ea -cp "$out" app.lawnchair.personal.QuickGridTest
bash build.sh /ruta/Lawnchair-Personal-v6.apk /ruta/apktool.jar /ruta/Personal-9.8.apk
python3 tests/home/check-slider.py /ruta/Personal-9.8.apk
python3 tests/dock/check-popup.py /ruta/Personal-9.8.apk
python3 tests/home/check-favorites.py /ruta/Personal-9.8.apk
python3 tests/home/check-swipe-widget.py /ruta/Personal-9.8.apk
python3 tests/home/check-widget-frame.py /ruta/Personal-9.8.apk
python3 tests/folders/check-device-backup.py
python3 tests/home/check-stack.py /ruta/Personal-9.8.apk
python3 tests/home/check-stack-pager.py /ruta/Personal-9.8.apk
python3 tests/home/check-stack-deck.py /ruta/Personal-9.8.apk
python3 tests/home/check-stack-gestures.py
python3 tests/home/check-widget-updates.py /ruta/Personal-9.8.apk
python3 tests/home/check-app-double-tap.py /ruta/Personal-9.8.apk
python3 tests/home/check-tap-menu.py /ruta/Personal-9.8.apk
python3 tests/home/check-double-tap.py /ruta/Personal-9.8.apk
python3 tests/appearance/check-popup.py /ruta/Personal-9.8.apk
python3 tests/wall/check-dock.py /ruta/Personal-9.8.apk
python3 tests/home/check-glance.py /ruta/Personal-9.8.apk
python3 tests/wall/check-gallery-apk.py /ruta/Personal-9.8.apk
python3 tests/wall/check-navigation.py /ruta/Personal-9.8.apk
python3 tests/wall/check-adjust.py /ruta/Personal-9.8.apk
python3 tests/folders/check-quick-widgets-apk.py /ruta/Personal-9.8.apk
python3 tests/home/check-transitions.py /ruta/Personal-9.8.apk
python3 tests/folders/check-drop-geometry.py
python3 tests/folders/check-large-drop.py /ruta/Personal-9.8.apk
python3 tests/folders/check-apk.py /ruta/Personal-9.8.apk
python3 tests/folders/check-closing-apk.py /ruta/Personal-9.8.apk
python3 tests/folders/check-art-apk.py /ruta/Personal-9.8.apk
python3 tests/folders/check-dynamic-apk.py /ruta/Personal-9.8.apk
python3 tests/folders/check-layout-apk.py /ruta/Personal-9.8.apk
python3 tests/redirect/check.py /ruta/Personal-9.8.apk
python3 tests/dock/check-picker.py /ruta/Personal-9.8.apk
python3 tests/dock/check-tabs.py /ruta/Personal-9.8.apk
python3 tests/dock/check-controls.py /ruta/Personal-9.8.apk
python3 tests/dock/check-permissions.py /ruta/Lawnchair-Personal-v6.apk /ruta/Personal-9.8.apk
python3 tests/folders/check-device-backup.py
python3 tests/folders/check-studio-backup.py
python3 tests/backup/check-backup-apk.py /ruta/Personal-9.8.apk
```

El script comprueba los hashes de la APK y de Apktool en `base.py`. Necesita un nombre de salida libre y muestra el directorio temporal al arrancar. La firma de prueba se conserva en `~/.android/personal-test.jks`. Para reutilizar una clave de pruebas propia con la contraseña de depuración de Android, define `PERSONAL_KEYSTORE` antes de compilar. Una clave distinta impide actualizar una instalación existente. El paquete `app.lawnchair.debu6` puede convivir con el original.

## Apertura de carpetas y cierre del cajón en 9.8

Después de cargar el escritorio, el launcher prepara hasta nueve vistas vacías de iconos de carpeta. Lo hace de una en una cuando el hilo de interfaz está libre. La caché de vistas admite hasta dos páginas, con un límite de 32 que respeta cuadrículas nativas mayores. Cada apertura sigue enlazando las apps actuales de todas las páginas. Las carpetas con formas usan una capa temporal durante la animación y omiten los controles de paginación si cabe todo en una página.

Studio reutiliza la escena durante la animación de una carpeta clásica y mientras el cajón está en movimiento. Si se interrumpe el gesto y deja de llegar el progreso, la pausa del cajón caduca a los 250 ms. En el cajón 3D se pueden reutilizar los vértices proyectados en movimientos pequeños durante menos de 24 ms. El recorte, la posición y la opacidad del panel siguen el gesto.

La prueba de transiciones simula la cola de trabajo y comprueba las llamadas de la APK. Para medir fluidez en el teléfono, compara la primera apertura y las siguientes en carpetas de una y varias páginas, y repite el cierre del cajón con el mismo fondo. Usa la misma frecuencia de pantalla y revisa los fotogramas tardíos en Perfetto.

## Arrastrar iconos a carpetas en 9.7

En las carpetas del escritorio que ocupan varias celdas, sitúa el centro del icono dentro del recuadro de la carpeta. Cuando se ilumine el contorno, suelta para añadirlo. El nombre queda fuera de la zona de entrega. La carpeta se mantiene cerrada al pasar de una celda a otra y al mantener el icono encima. En 1×1 se conserva la apertura automática.

El escritorio usa los mismos límites al detectar, validar y entregar el icono. La prueba de geometría ejecuta el código Java con vistas simuladas, incluidas las transformaciones de posición y escala. La prueba de la APK comprueba las llamadas en el código DEX. En Android conviene verificar ambos extremos y las uniones de una carpeta 3×1 y una 1×3, soltar fuera del recuadro y comprobar que tras reiniciar aparece una sola copia de la app. Repetir desde el cajón y desde el escritorio.

## Pilas de widgets en 9.6

Las pilas del escritorio con dos o más widgets disponibles muestran una baraja automáticamente. La primera carta queda recta y centrada al 88 % del ancho y el alto de la celda. Detrás se asoman hasta dos widgets inclinados hacia la izquierda. El ángulo se reduce cuando la pila es muy ancha o muy estrecha. Un widget suelto mantiene su vista habitual.

En español, desliza hacia la izquierda para avanzar y hacia la derecha para volver. La animación sigue el dedo y cambia el orden al separarse las cartas. Si el gesto es demasiado corto o se cancela, vuelve al widget de partida. El desplazamiento vertical queda en manos del widget. Los controles de accesibilidad para avanzar y retroceder siguen disponibles. Con las animaciones del sistema desactivadas la selección cambia directamente.

El lanzador reutiliza las vistas de Android ya enlazadas. Calcula las posiciones con tres estructuras reutilizables, recorta la zona oculta por la carta frontal en reposo y detiene la transición al salir de Inicio. No captura mapas de bits de los widgets ni solicita cambios de tamaño al proveedor durante la animación. El orden y la selección siguen usando las preferencias de cada pila.

Para comprobarlo en un teléfono, prueba una pila de dos widgets y otra de cuatro con un reproductor y una lista desplazable. Verifica los botones próximos a los bordes, las pulsaciones largas, el cambio de dirección sin soltar el dedo, la vuelta al escritorio después de abrir una app y el cambio de tamaño. Comprueba también que al quitar las tarjetas adicionales se recupera el contorno original del widget.

## Deslizador y ventanas del dock en 9.5

**Deslizador** aparece al mantener pulsado el escritorio y en los ajustes de la pantalla de inicio. Añade una app o un acceso publicado por una app, elige un borde y toca **Guardar**. El primer elemento activa la barra. Mantén pulsado un icono de la barra para volver a editarla. Puedes reordenar los accesos, quitarlos o apagar la barra sin perder la lista.

- La barra es compartida por las páginas de inicio. Admite hasta 32 elementos. Desliza a lo largo de la barra para ver los que no caben. Los toques fuera de ella siguen llegando al escritorio.
- Arriba y abajo usan desplazamiento horizontal. Izquierda y derecha usan desplazamiento vertical. **Longitud** ajusta el tramo del 25 % al 100 %, con un mínimo de 104 dp si hay espacio. **Posición** recorre el espacio sobrante.
- **De esquina a esquina** utiliza todo el borde disponible. Si desactivas **Dejar libre el dock**, el deslizador puede cubrir parte del dock. Se respetan las barras del sistema y los recortes de pantalla.
- Se muestra sobre los iconos del escritorio. No reserva celdas. Al entrar al cajón, abrir una carpeta o arrastrar un elemento se oculta. Si una app deja de publicar un acceso, puedes eliminarlo desde el editor.

**Ventanas del dock**. Abre un grupo de widgets o los controles del sistema y pulsa el icono **Tamaño y posición** de la cabecera. Arrastra las medidas para mover el panel o la esquina inferior derecha para cambiar su tamaño. **Ajustar** permite usar pasos o recuperar el tamaño automático. Pulsa **Listo** para guardar o **×** para cancelar. **Editar** sigue ajustando los widgets individuales.

El tamaño se guarda en dp y la posición se adapta al espacio libre de la pantalla. Cada tipo de panel conserva un ajuste por identificador de acceso, aunque cambies el orden de la barra. La copia de **Diseño y configuración** incluye los ajustes en `dock_quick_v1.xml`. Las apps y los accesos publicados deben estar disponibles en el perfil correspondiente. Los paneles que abre Android o una app externa conservan el tamaño que decida su propietario.

## Tamaño y posición de los widgets en 9.4

- **Acceso del dock**. Abre un grupo, toca **Editar** y selecciona una tarjeta. Arrastra su cabecera para moverla y tira de la esquina inferior derecha para cambiar el tamaño. Las tarjetas comparten doce columnas con separación de 8 dp. Puedes poner dos o tres en la misma fila. Una tarjeta alta se desplaza desde el cuerpo para que puedas alcanzar su esquina. Los cambios se guardan al soltar. El cierre deslizando hacia abajo vuelve a estar disponible al tocar **Listo**.
- **Ajustar** ofrece controles de ancho, alto y posición, además de las alturas rápidas. **Restablecer la lista** vuelve a colocar el grupo en una columna y conserva las alturas predefinidas. Al abrir grupos anteriores se conservan el orden, las alturas y las vinculaciones.
- **Doble toque y deslizar hacia arriba**. Abre el widget desde un icono del escritorio o del dock, toca **Editar** y arrastra la cabecera o la esquina. También puedes usar **Ajustar**. Toca **Listo** para guardar o **×** para descartar. El tamaño se guarda en dp y la posición se adapta al espacio que queda al cambiar la ventana.
- **Mantener**. Abre **Gestos de la app → Mantener → Tamaño y posición** para editar sin tener que mantener pulsado. La vista se ajusta al espacio encima o debajo del icono y reserva sitio para los accesos. Cada gesto conserva su propio ajuste.
- **Carpetas**. Amplía el widget desde su título y toca el botón de ancho en la cabecera. Las medidas y la posición se aplican al widget actual dentro del área que dejan libres las apps.
- **Copias de seguridad**. Cada geometría se guarda junto al proveedor y perfil. Al restaurar, solo se asocia a un identificador Android verificado en ese dispositivo. Si hay que autorizar otra vez al proveedor, la geometría queda pendiente hasta la vinculación en la misma posición. Reemplazar el widget por otro descarta ese ajuste.
- **Prueba en Android**. Combina un reproductor y dos widgets pequeños. Prueba a moverlos a la misma fila, cancelar un gesto con dos dedos, desplazar una lista de correo, cambiar de orientación y abrir de nuevo el grupo. Repite los tres gestos de un icono. Comprueba que los controles de la app funcionan al salir de **Editar** y que un perfil bloqueado no recibe acciones. Verifica también la vista ampliada de una carpeta con dos proveedores. Algunas apps tienen tamaños mínimos y pueden verse a escala reducida.

## Diseños del dock con barra de accesos en 9.3

En **Editar dock → Barra → Tipo de barra**, elige **Barra de accesos**. Abre **Diseño** y prueba **Cápsula**, **Isla**, **Compacto** y **Panel**. Las miniaturas y **Personalizar** usan un teléfono de referencia, las filas y columnas del dock y la cantidad de accesos. La vista previa superior conserva el contenido real de la barra.

- La barra situada debajo de las apps mantiene su zona táctil de 48 dp y dibuja el fondo interior con 40 dp de alto. El contorno del dock se amplía donde haga falta para que las esquinas y el borde inferior encierren la barra. **Panel** conserva la base plana hasta el borde de la pantalla.
- Si hay más acciones de las que caben, desliza la barra en horizontal. La distribución reparte el ancho sobrante para que los iconos de ambos extremos se vean completos al principio y al final del recorrido.
- Para verificar en un teléfono, compara los cuatro diseños con una y dos filas de apps, cinco y ocho accesos, etiquetas activas e inactivas y ambos modos de navegación. Al cambiar de diseño, confirma que se conservan los accesos, sus iconos, el orden y los grupos de widgets. Comprueba también la búsqueda normal, la píldora y el dock sin barra.

## Gestos y favoritos en 9.2

Mantén pulsado un icono en Inicio y abre **Gestos de la app**. Si ya usas la vista previa, desliza hasta **Más** y suelta. Hay tres pestañas independientes.

- **Doble toque** conserva su acción por app y perfil. Teléfono añade **Contactos favoritos**.
- **Mantener** mantiene el menú o abre una vista previa. En Teléfono, el primer acceso de la fila es **Favoritos**. También se puede elegir **Favoritos** en el menú normal.
- **↑ Deslizar** permite elegir un widget, cambiarlo o desactivarlo para ese icono. Para asignar un widget a una sugerencia del dock, fíjala primero. El gesto de favoritos también funciona en una sugerencia de Teléfono. Cancelar la selección conserva la acción anterior.

El acceso usa la app predeterminada de llamadas del usuario actual. Entra en **Ver favoritos** y permite leer Contactos. La lista se consulta en segundo plano y muestra los números de los contactos destacados, con el principal primero. Toca **Contactos** para marcar o desmarcar estrellas en la aplicación del sistema. El marcador se abre con el número preparado. **Llamar directamente** es opcional y requiere permiso de llamada. El botón de SMS abre el redactor. El de WhatsApp prueba la app normal y después Business. Si Android no puede determinar el país, añade el prefijo internacional en Contactos.

La copia de **Diseño y configuración** conserva la acción elegida. Los nombres, números, permisos y el ajuste de llamada directa quedan fuera. Para comprobar en un dispositivo, prueba a denegar Contactos, concederlo, alternar las estrellas y quitar el permiso. Comprueba que el acceso desaparece al cambiar de app de teléfono predeterminada y que la lista personal no se ofrece en un perfil de trabajo.

## Vista previa y accesos en 9.1

En el dock, las sugerencias y el escritorio, elige **Gestos de la app → Mantener → Vista rápida de la app** o **Widget en vivo**. Al mantener pulsado el icono, la vista previa y una fila de accesos aparecen juntas. Si el contenido no está disponible o falta espacio para mantener libre el icono, se conserva la ruta del menú nativo.

- Desliza el dedo hacia la fila. El acceso resaltado se abre al soltar. Si cambias de idea, vuelve al icono o suelta fuera de la fila. Cada pulsación funciona igual, incluso al repetirla inmediatamente.
- La fila muestra hasta tres accesos publicados por la app para esa actividad y perfil. Si no hay ninguno, ofrece **Gestos de la app**. **Más** abre el menú completo de Launcher3 con los accesos y las opciones del sistema. Mantén **Menú de accesos** como acción para que aparezca directamente.
- Para mover el icono, empieza el arrastre hacia un lado. Una vez que el dedo se dirige a la fila, recorrerla de lado a lado mantiene el icono en su sitio. El doble toque y el deslizamiento antes de mantener siguen funcionando por separado.

Las consultas a LauncherApps para crear la fila se ejecutan en segundo plano. La selección se confirma tras cerrar la vista y cancelar el toque nativo, comprobando que siguen disponibles el icono, el perfil y el acceso. No se guardan los destinos en las preferencias. Teclado y exploración táctil conservan el menú de accesibilidad de Launcher3.

## Pila de widgets desde 9.0

Mantén pulsado un widget del escritorio y toca el icono de capas. Desde 9.2, **Añadir widget** abre el selector de Launcher3 con buscador y grupos por aplicación. Cuando Android no permite abrirlo, el selector alternativo también agrupa por aplicación y permite buscar por nombre de app, paquete o widget. Toca el widget deseado y completa las pantallas de permiso o configuración que te pida Android.

- Al terminar, el editor permanece abierto con el nuevo widget seleccionado. La vista previa usa la imagen proporcionada por la app o su icono. Los datos en vivo se muestran en Inicio.
- Toca una fila para elegir qué mostrar. Desliza a los lados sobre la vista previa o en el escritorio para cambiar de página. Si el proveedor admite reconfiguración, el engranaje de una página añadida abre sus opciones.
- El widget original conserva su posición y define el tamaño. Admite siete páginas adicionales. A partir de dos páginas adicionales, arrastra el asa para ordenarlas. La cruz quita esa página y ofrece **Deshacer** durante unos segundos.
- El editor reutiliza el host 3404 y las claves de la pila de v6. Comprueba la fase de selección y el ID pendiente tras cada respuesta. Al cancelar, solo libera la reserva pendiente. Si el proveedor tarda en responder, lo vuelve a consultar antes de guardar. En Inicio, el recorte sigue la página visible y las páginas ausentes se vuelven a consultar al regresar.

Para probar en un móvil, añade un reloj al escritorio y apila un calendario. Comprueba que queda seleccionado y que sigue ahí al volver a abrir el editor. Cancela un tercer widget durante la configuración. Añádelo de nuevo, gíralo a horizontal durante la configuración y completa el proceso. Ordena los dos extras, quita uno y deshaz el cambio. Confirma que la pila conserva el orden y la selección al reiniciar Inicio.

## At a Glance en 8.9

Mantén pulsado el At a Glance fijo de la primera página y toca **Personalizar**. También puedes abrir **Ajustes del lanzador → At a Glance**. Los controles aparecen al mostrarlo en el escritorio y los cambios se guardan en cuanto los seleccionas.

- **Fondo transparente** está activado de forma predeterminada. El Estudio deja que los patrones pasen por detrás de la fecha y del tiempo. Al desactivarlo, el motor vuelve a reservar el rectángulo del widget. Tampoco se recortan los patrones alrededor de una copia del widget de Lawnchair añadida desde el selector cuando está activo. El contenido que dibuje un proveedor externo depende de ese proveedor.
- **Ancho en el escritorio** empieza en **Completo**. Con **Mitad**, el widget fijo ocupa dos columnas en una cuadrícula de cuatro y tres en una de cinco. El espacio restante admite apps y carpetas. Si está ocupado, mueve esos elementos antes de volver a **Completo**. Las copias del widget añadidas manualmente se dimensionan con los tiradores habituales.
- Ambos ajustes se incluyen en las copias con **Diseño y configuración**. Al restaurar, tienen prioridad los elementos guardados en la primera fila. Si solo queda espacio para media fila, el widget se reduce. Si la primera celda está ocupada, se omite el widget fijo durante esa carga.

Para probarlo, aplica el estilo Material, alterna la transparencia, elige **Mitad** y arrastra una app al hueco. Comprueba la posición después de reiniciar y la protección al intentar ampliar. Mueve la app a otra fila y vuelve a probar **Completo**. En un plegable con dos páginas, verifica que solo cambia la primera.

## Fondos dinámicos en 8.8

El Estudio identifica los elementos de todas las páginas del dock y su barra de búsqueda o accesos con `inDock`. El motor del fondo usa una selección que se guarda en cada escena y excluye esos elementos antes de calcular formas, colores y efectos 3D. La vista previa y los adornos manuales siguen teniendo acceso a todos los iconos.

Para probarlo, aplica un fondo Material, coloca parejas de apps en la última fila del escritorio y en el dock y cambia de página del dock. Las cápsulas del escritorio deben mantenerse sin que aparezcan bordes alrededor del dock. Repite con la barra de accesos activa y el dock transparente. Mueve una app del dock al escritorio y comprueba que el fondo vuelve a tenerla en cuenta. Un adorno asignado manualmente en el dock debe seguir visible.

## Dock, gestos y controles en 8.7

- En **Editar dock → Diseño**, toca un diseño para aplicarlo. Prueba **Cápsula** con iconos redondos. **Isla** deja más espacio debajo, **Compacto** lo reduce y **Panel** se extiende hasta el borde inferior. Se conservan los iconos, las columnas y el color. En **Personalizar** puedes definir el estilo flotante o anclado, el radio, los cuatro márgenes, el espacio inferior y el indicador de páginas. Prueba **Cancelar** y comprueba que solo **Guardar** confirma los ajustes manuales. **Fondo** agrupa el color, la opacidad y el desenfoque.
- En **Barra → Tipo de barra**, elige **Barra de accesos**. Toca un icono de la vista previa para editar esa posición. **Editar accesos** abre el editor completo. Comprueba el recuento tras reordenar, reducir posiciones o añadir widgets.
- Mantén pulsada una app del escritorio, del dock o de sus sugerencias. En **Gestos de la app** prueba **Doble toque** y **Mantener**. Las preferencias siguen a la app en su perfil. Si configuraste **Mantener**, desliza hasta **Más** y suelta para recuperar el menú.
- **Vista rápida de la app** intenta abrir una actividad en una pantalla privada solo mientras el dedo está sobre el icono. Requiere Android 10 o superior, una actividad compatible y autorización del sistema. Al soltar, cancelar o perder el foco se elimina la vista. Si la ventana no es posible, se intenta mostrar el widget de doble toque de la misma app y perfil, una muestra de widget o una ficha con los accesos disponibles. Nunca se inicia la app a pantalla completa como alternativa. Prueba soltar antes de que termine de cargar.
- Asigna **Controles del sistema** a una posición de la barra. El icono acciona el control o abre el panel permitido y el texto lleva a los ajustes. Prueba Wi-Fi, Bluetooth, internet, sonido multimedia, pantalla, batería, ubicación y notificaciones según disponibilidad. El cambio directo de Wi-Fi llega hasta Android 9 y el de Bluetooth hasta Android 12L. A partir de Android 10, Wi-Fi abre el panel del sistema. Con permiso de dispositivos cercanos y Bluetooth apagado en Android 13 o posterior, el icono ofrece la confirmación de Android para encenderlo. Para apagarlo, abre los ajustes de Bluetooth. Vuelve al panel para comprobar el estado actualizado.
- Para mostrar la red, Android puede exigir permiso de ubicación precisa y que la ubicación esté activada. Para los detalles de Bluetooth puede pedir permiso de dispositivos cercanos. También puedes rechazarlos y seguir usando los controles. El panel consulta el estado mientras está visible y con foco. No busca redes, solicita coordenadas ni guarda los nombres de las conexiones.

## Copias de seguridad en 8.6

En **Copia de seguridad y restauración → Crear copia de seguridad**, guarda un archivo nuevo fuera de la carpeta de datos de Lawnchair.

- **Diseño y configuración** conserva la cuadrícula y la base del escritorio, incluidos los contenedores anidados, tamaños, opciones de apertura y desplazamiento. También guarda el orden y los iconos de los accesos del dock, los ajustes de los gestos y grupos de widgets, la vista de widgets de las carpetas, los efectos y las preferencias del Estudio con sus diseños y adornos.
- **Fondo de pantalla** incluye la imagen fija si Android permite leerla. Con ambas opciones se incluyen además hasta cuatro imágenes del historial de la galería. Con solo fondo se omiten las bases de datos, las preferencias y la captura del escritorio.
- En otro teléfono, instala primero las aplicaciones y proveedores necesarios. Los permisos, los datos privados de otras apps y las sesiones de un perfil de trabajo pertenecen a Android. Un widget personalizado se reutiliza solo si el dispositivo reconoce la posición, el host, el proveedor y el perfil. Si falta el vínculo, vuelve a elegir el widget. Puede ser necesario volver a activar el fondo animado.
- La restauración de un archivo anterior a 8.6 usa la ruta nativa para los datos disponibles. Para recuperar los nuevos ajustes en otro dispositivo hay que crear una copia con 8.6 o posterior.

La extensión conserva el formato de Lawnchair. El índice de archivos comprueba integridad con SHA-256 antes de marcar el diseño como listo para el siguiente arranque. No aporta cifrado ni identifica al autor. Guarda las copias de forma privada y restaura solo archivos de confianza.

### Repetir la verificación

Las pruebas de dispositivo y Estudio usan dobles de Android. La segunda necesita los JAR de `org.xerial:sqlite-jdbc` y `net.sf.kxml:kxml2` en la caché local de Gradle. Usa SQLite para comprobar transacciones pendientes, contenido de los ZIP, selecciones parciales, rechazo de entradas dañadas y compatibilidad con archivos antiguos. La prueba de la APK revisa las llamadas entre los DEX 15 y 25 y el orden de la restauración.

Para ejecutar los métodos de Lawnchair con la instrumentación de prueba usa exclusivamente un emulador desechable. Instala la APK de prueba y prepara un escritorio de ejemplo. Define `PERSONAL_KEYSTORE` con la misma clave de prueba. El paso `suite` sustituye el fondo, crea los tres archivos y prepara la restauración completa. Después se pueden cambiar los archivos de ejemplo con el proceso detenido, conservando `files/pending_restore`. El paso `inspect` arranca la aplicación para que ejecute el intercambio. Compara la base y los ajustes resultantes con los archivos de ejemplo. La instrumentación nunca se incorpora al lanzador.

```sh
bash tests/backup/build-probe.sh /tmp/personal-probe
adb -e install -r -t /tmp/personal-probe/probe.apk
adb -e shell run-as app.lawnchair.debu6 touch files/disposable-backup-test
adb -e shell am instrument -w -e step suite personal.backupcheck/.BackupProbe
adb -e shell am force-stop app.lawnchair.debu6
adb -e shell am instrument -w -e step inspect personal.backupcheck/.BackupProbe
```

## Popups, desplazamiento e iconos del dock en 8.5

- Mantén pulsada una carpeta de 1 × 1 y entra en **Editar carpeta → Popup**. Elige **Arco**, activa **Abrir junto al icono** y guarda. La franja debe ser simétrica y mantener cada icono dentro de los extremos redondeados. Repite desde una esquina, en el dock y en horizontal. Desactiva el interruptor para centrarla.
- Prueba **Desde icono**, **Fundido** y **Elevar**. Cierra con Atrás o tocando fuera del popup. Comprueba que vuelve a verse una sola etiqueta y que el tamaño original sigue intacto. La forma **Clásica** y las parejas de apps usan el panel nativo. Si usas una portada, el toque sigue abriendo la primera app y el gesto de apertura muestra el popup.
- Para pasar de página en un popup con forma, desliza a los lados o usa las flechas. Toca el nombre para entrar en la carpeta completa, con sus widgets y opciones para organizar las apps. El lápiz vuelve al editor.
- Prueba **Editar carpeta → Estilos → Desplazamiento vertical continuo** en una carpeta de 2 × 2 con más de nueve apps. Desliza, detén la inercia y toca una app. Vuelve al principio y desactiva el interruptor para recuperar las páginas. Sin desbordamiento, la carpeta conserva su aspecto. Radial reserva el gesto para girar.
- En **Google y accesos**, mantén pulsada la barra y selecciona un acceso. En **Icono**, prueba un símbolo, reordena y guarda. En un grupo de widgets elige **Automático** para ver hasta tres iconos distintos por app y perfil. Un cambio de icono debe conservar los widgets vinculados.
- Asigna **Controles del sistema** a un acceso y prueba Wi-Fi y Bluetooth. Se muestran los destinos disponibles en el dispositivo. Android gestiona los cambios de estado desde sus propios paneles o ajustes.

La forma del popup ocupa los bits 20 a 23 de `FolderInfo.options`, la posición el 24, el desplazamiento el 25 y la animación los bits 26 y 27. Los valores a cero mantienen la apertura clásica centrada y las páginas. Los ajustes de la carpeta cerrada son independientes.

## Fondo y nombre de las carpetas abiertas en 8.4

Durante la ampliación, el desenfoque de la carpeta usa el origen del panel en la vista que lo contiene. Así la imagen cubre todo el panel aunque la carpeta esté en el borde del escritorio. El fondo estático y el de Estudio comparten el cálculo. Al terminar la apertura se vuelve a dibujar el panel en su posición final.

La etiqueta del escritorio se desvanece con los iconos de la carpeta grande. Vuelve al cerrar, incluso cuando se cancela la animación o el cierre es inmediato. No hace falta modificar las preferencias de las carpetas.

## Vista rápida al mantener pulsado un icono en 8.3

Mantén pulsada una app del escritorio o del dock y abre **Gestos de la app → Mantener**. Elige **Widget** para consultar uno durante la pulsación o **Vista rápida de la app** para ver una ventana temporal si está disponible. Al soltar el dedo, la vista se oculta. Para interactuar con el contenido, usa el toque normal o configura **Doble toque** por separado. Cada gesto tiene su propio ajuste para esa app y perfil.

En la versión actual, desliza hasta **Más** y suelta para recuperar el menú desde la vista rápida. Para restaurar el comportamiento original, selecciona **Menú de accesos**. También puedes empezar el arrastre hacia un lado para mover el icono.

La ventana de la app requiere Android 10 o posterior, aceleración gráfica y permiso del sistema para iniciar esa actividad en una pantalla virtual privada. Muchas instalaciones de Android restringen esa operación. El launcher comprueba la compatibilidad al editar y antes de abrir. Excluye otros perfiles y los modos de actividad que podrían reutilizar una tarea existente. Si la ventana no está disponible, puedes elegir un widget. La vista se libera al perder el foco, cancelar o retirar el icono.

## Apertura del Estudio de fondos en 8.2

El menú **Personalizar** y la galería abren la misma actividad. El cambio de pestañas de la versión 7.6 dejó el índice de pestaña en un registro que Compose vuelve a usar para texto. La versión 8.2 recupera la cadena original antes de crear el contenido. La prueba de navegación comprueba las dos rutas de entrada y el uso del registro en la APK compilada.

Para detectar errores de verificación de Android, inicia un emulador de pruebas con API 27 o superior y añade `adb` y `d8` al `PATH`. Sustituye `emulator-5554` por el identificador de `adb devices`. La prueba carga los archivos DEX de la APK en ART sin instalarla y comprueba la inicialización de la actividad, la vista previa y los controles. La interacción en pantalla se comprueba por separado en el paso 63.

```sh
bash tests/wall/check-studio-art.sh emulator-5554 /ruta/Personal-9.8.apk
```

## Cerrar la lista de widgets en 8.1

Abre un grupo desde la barra de accesos y desliza hacia abajo sobre el tirador o la cabecera. El panel sigue el dedo y se cierra con un gesto rápido o un arrastre largo. Si lo sueltas pronto o inviertes la dirección, vuelve a su posición. Al tocar de nuevo el acceso, aparecen los mismos widgets con sus tamaños y orden.

Un gesto que empieza sobre el contenido solo puede cerrar el panel cuando el grupo y la lista del widget situado bajo el dedo están al principio. Si llegas al principio durante el desplazamiento, levanta el dedo y vuelve a deslizar. Los botones y los deslizadores conservan sus controles. Durante la edición y la exploración táctil de TalkBack están disponibles la X y Atrás.

## Carpetas en el escritorio en 8.0

Mantén pulsada una carpeta del escritorio y abre **Editar carpeta → Estilos**. Cada tarjeta indica el tamaño más próximo disponible. La selección actualiza la muestra y el tamaño del borrador. **Aplicar** comprueba otra vez el espacio antes de guardar. Si la distribución no cabe, el editor ofrece consultar los tamaños. **Tamaño**, **Fondo**, **Adornos** y **Widgets** conservan los controles de portada, opacidad, desenfoque y contenido. El fondo es común a las carpetas. El dock conserva las carpetas compactas.

| Diseño | Espacio en el escritorio | Comportamiento |
| --- | --- | --- |
| Cuadrícula | 2 × 2 o 3 × 3 | Nueve posiciones con acceso al resto en la última casilla |
| Radial | 2 × 2 o 3 × 3 | Hasta siete iconos en una rueda continua |
| Panal | 2 × 2 o 3 × 3 | Seis posiciones en celdas hexagonales |
| Corazón | 2 × 2 o 3 × 3 | Dos lóbulos y cinco posiciones |
| Arco | 2 × 2, 3 × 3, 2 × 1 o 3 × 1 | Cinco iconos en semicírculo |
| Diamante | 2 × 2 o 3 × 3 | Cuatro puntas redondeadas |
| Protagonista | 2 × 2 o 3 × 3 | La primera app queda delante de las otras tres |
| Pila | 2 × 2, 3 × 3, 2 × 1 o 3 × 1 | Tres iconos en diagonal, con el primero delante |

Se mantienen Destacada, Círculo, Triángulo, Cápsula y Clásica. Los estilos con acceso directo admiten subcarpetas. Una pareja de aplicaciones u otro tipo de elemento que no pueda lanzarse por separado requiere Cuadrícula o Clásica. El resto de páginas se recorre deslizando sobre la carpeta.

**Radial** sustituye la antigua apertura circular. Gira arrastrando por el anillo del icono expandido. Al soltar, la rueda se alinea con la posición más cercana tras una inercia breve. Un toque mientras gira la detiene. Toca una app en reposo para lanzarla. El centro y las subcarpetas abren la vista completa de la carpeta, donde puedes usar los widgets y navegar entre niveles. Mantener el dedo quieto conserva el menú de edición, el cambio de tamaño y el arrastre. El gesto también puede probarse en el editor. El giro conserva el orden de las apps y no escribe en la base de datos.

En el modelo se reutiliza el bit 0x40 para la distribución Radial. Si una carpeta anterior tenía además otro estilo de escritorio, se conserva ese estilo hasta que elijas uno. Cuando el tamaño o el contenido es incompatible se muestra el diseño normal. El launcher no ocupa celdas adicionales hasta que apliques una selección. En los apartados históricos de versiones anteriores, las referencias a abrir la rueda como ventana solo se aplican a esas versiones.

## Doble toque, subcarpetas y widgets en 7.9

Mantén pulsada una aplicación en el escritorio o en la fila de apps del dock y toca **Gestos de la app → Doble toque**. El ajuste se comparte entre los iconos del mismo componente y perfil. La pulsación larga, el gesto de deslizar y el doble toque sobre un espacio vacío se gestionan por separado.

- **Desactivado** mantiene el toque inmediato. Al activar una acción, el primer toque espera el intervalo de doble toque de Android. El teclado y la exploración táctil de TalkBack mantienen el comportamiento habitual.
- **Widget** abre el selector de proveedores del launcher. Solo se cambia el ajuste cuando se completa la selección y, si corresponde, la configuración. El panel muestra una instancia interactiva, con escucha limitada al tiempo visible. Desactivar el gesto o cambiar a ventana libera esa instancia. Los grupos de la barra y el widget de deslizamiento conservan sus propios identificadores.
- **Ventana flotante** pide a Android que abra esa actividad en un rectángulo centrado mediante `LauncherApps` y `ActivityOptions.setLaunchBounds`. Android puede ignorar el tamaño o reutilizar una tarea existente. No se solicita permiso de superposición.

Para crear una **subcarpeta**, arrastra una carpeta del escritorio sobre otra cerrada o mantén pulsada la primera y elige **Mover a otra carpeta**. Abre la subcarpeta para navegar, lanzar una app o **Sacar al inicio**. Esta última opción requiere una celda libre y crea un acceso de 1 × 1 que puedes redimensionar. La carpeta conserva su identificador y sus aplicaciones. Antes de eliminar una carpeta contenedora hay que sacar las subcarpetas. La exportación XML para desarrolladores agrupa los elementos en un solo nivel porque ese formato no representa la jerarquía.

El host de **widgets del escritorio** vuelve a comprobar si necesita escuchar al ejecutar cada cambio de estado. Así evita que una parada tardía desconecte el escritorio ya visible. Si una transición deja una actualización pendiente, el host la procesa al vencer el plazo o al volver a estar visible. Esto requiere que la app proveedora haya enviado contenido.

## Barra de accesos y widgets en 7.8

Mantén pulsado cualquier icono de la barra, incluido Google, o entra en **Dock → Barra → Editar accesos**. Toca un icono para cambiar su acción. Arrástralo hasta su nueva posición para insertarlo allí. También puedes usar las acciones de accesibilidad de TalkBack o Ctrl y las flechas de dirección. Cuando falta espacio, el editor reparte los iconos en dos filas y la barra del escritorio se desplaza horizontalmente.

Usa **−** y **+** para mostrar entre uno y ocho iconos en total. Al actualizar desde 7.7 aparecen Google y tus cuatro accesos en el orden que tenías. Google puede moverse o sustituirse igual que cualquier otro acceso. Para recuperarlo, elige una posición y toca **Asignar → Google**. Al reducir la cantidad, las últimas posiciones quedan ocultas y reaparecen al ampliarla. **Guardar** aplica el orden, la cantidad y las asignaciones. Cerrar descarta ese borrador.

Cada grupo de widgets conserva su identificador aunque el acceso cambie de posición. Los cambios dentro del grupo se guardan inmediatamente. En **Widgets → Editar**, selecciona una tarjeta y toca **Ajustar** para elegir entre Automática, Compacta, Media, Grande y Extra grande. La app que ofrece el widget puede limitar su tamaño. El panel y el selector usan controles agrupados, iconos de altura y una marca de selección inspirados en Material 3 Expressive.

Las pruebas automáticas cubren la migración, los gestos con eventos simulados, la distribución y la integración en la APK. Los pasos 49 a 52 requieren comprobar el comportamiento en Android.

## Barra de Google y Alarmas en 7.7

Mantén pulsado un acceso de la barra o ve a **Dock → Buscar → Google y accesos → Editar accesos**. Elige una de las cuatro posiciones, asígnale contenido y usa las flechas para intercambiarla con la de al lado. Google permanece fijo. **Vaciar** deja una posición con el botón de añadir. **Guardar** aplica el conjunto en una operación. Cerrar el panel descarta el borrador de la barra.

**Aplicación** muestra las apps y **Sistema** muestra los accesos que publican las apps de los perfiles activos. Busca por varias palabras, en cualquier orden y sin necesidad de escribir los acentos. Las filas cargan sus iconos en segundo plano cuando aparecen en pantalla. Si solo queda una coincidencia, puedes elegirla con la tecla de búsqueda del teclado. Se conserva el perfil al abrir un acceso.

**Widgets** abre el grupo correspondiente. El orden de la barra se guarda por separado para que cada grupo conserve su anfitrión, sus proveedores y sus tamaños. Los cambios dentro de un grupo de widgets se guardan de inmediato. Cancelar el primer permiso sin añadir un widget conserva el acceso anterior.

En **Alarmas**, el editor consulta la próxima alarma del usuario mediante `AlarmManager.getNextAlarmClock()`. Solo muestra el día y la hora si Android los facilita. El botón **Probar** y el acceso guardado usan la misma ruta. Buscan una actividad pública de reloj para mostrar las alarmas y, si hace falta, la entrada normal de la aplicación. Se excluyen los ajustes de fecha y hora y se elimina el uso de `ACTION_QUICK_CLOCK`. La acción `SET_ALARM` solo se consulta para identificar aplicaciones. El launcher no crea alarmas ni ejecuta el enlace de una notificación. Android no ofrece una lista pública de todas las alarmas de otras aplicaciones.

## Editor de Wallpaper Studio en 7.6

Las tres pestañas comparten el mismo borrador. La vista previa indica **Actual** o **Borrador** y permite ocultar los iconos, cambiar de página y ampliar el fondo. Pulsa **Aplicar** para cambiar el fondo del launcher.

- En **Estilos**, desliza la fila de Flow o pulsa **Ver todas** para comparar los nueve diseños. Si has modificado uno, puedes recuperar sus valores originales con **Restaurar**.
- En **Ajustar**, elige la base y el color, ajusta la composición y selecciona el movimiento. Los controles dependen del patrón y del modo elegido. Puedes escribir un color en formato `#RRGGBB`. **Restablecer** recupera los ajustes del diseño.
- En **Biblioteca**, pulsa **Guardar estilo** para conservar una copia editable con nombre. La acción **Cargar** abre el diseño en **Ajustar**. Usa los códigos para compartir un diseño editable o **Exportar PNG** para obtener una imagen fija.

**Deshacer** y **Rehacer** conservan hasta 40 cambios del borrador durante la sesión. Cada arrastre cuenta como un paso. El historial solo incluye el diseño. Las operaciones sobre la biblioteca y la eliminación de adornos se gestionan por separado. El editor pide confirmación antes de reemplazar o eliminar un estilo y antes de quitar todos los adornos.

## Accesos del sistema y contraste en 7.5

En **Dock → Buscar → Google y accesos**, elige una posición y pulsa **Accesos del sistema** (*System shortcuts*). También puedes mantener pulsado uno de los cuatro botones en el escritorio. Busca por nombre de aplicación o de acción. Por ejemplo, busca «Redactar» si tu aplicación de correo publica ese acceso.

La lista se obtiene en segundo plano con `LauncherApps`. Incluye acciones estáticas, dinámicas y fijadas que estén habilitadas para el perfil. Android suele exigir que Lawnchair sea el inicio predeterminado. Si falta ese permiso, toca el aviso del selector para abrir los ajustes de inicio. El espacio privado y los perfiles bloqueados o pausados quedan excluidos. Se guardan el perfil, el paquete y el identificador de la acción. Si una app retira un acceso, puedes reemplazarlo con una pulsación larga. Los cuatro botones conservan las asignaciones de la versión 7.4.

**Alarmas** intenta abrir la lista de alarmas y, si el teléfono la bloquea o no la ofrece, intenta abrir Reloj. El acceso no crea alarmas ni requiere nuevos permisos. Cámara, voz, calendario y ajustes también disponen de rutas alternativas. El resultado depende de las apps que puedan atender cada acción. Google conserva el historial de tareas del navegador al recurrir a la búsqueda web.

Los selectores de accesos, aplicaciones y widgets, las confirmaciones de carpetas y el campo de nombre usan colores de texto y fondo coordinados. Las listas cortas se ajustan al contenido. La zona táctil de la barra bajo los iconos ocupa 48 dp y, con el margen al 100 %, deja 8 dp sobre el área reservada para navegar. El ajuste de margen inferior sigue disponible.

## Colección Flow y accesos del dock en 7.4

En **Estudio de fondos → Estilos → Colección Flow**, toca una tarjeta y pulsa **Aplicar**. Puedes modificar el diseño en **Ajustar** antes de guardarlo. Marea, Ocaso e Iris conservan los valores de la versión 7.3. Aurora, Dunas, Bruma, Coral, Lago y Seda añaden nuevas curvas y paletas. Los diseños se guardan en el formato habitual de Estudio.

Solo se animan las tarjetas visibles. La reproducción dura 2,6 segundos y se pausa durante el desplazamiento horizontal. Usa **Repetir** para verlas otra vez. Con el ahorro de batería activo o las animaciones de Android desactivadas, la galería muestra imágenes fijas. La vista previa de Ocaso acerca la cámara para enseñar el diseño y el fondo aplicado es estático.

En el escritorio, un contacto inicia un único pulso. Mantener el dedo apoyado, arrastrar iconos o mover un widget no reinicia el efecto. El modo dinámico mantiene su movimiento ambiental. Elige el modo interactivo si solo quieres que el fondo se mueva al tocarlo. Estudio reutiliza el dibujo entre actualizaciones, limita el trabajo adicional al abrir el cajón y evita repetir cálculos de la escena 3D. Las pruebas de JVM comprueban cuándo se redibuja cada escena. Para medir fluidez y consumo se necesita un dispositivo real.

Activa **Dock → Buscar → Google y accesos** (*Dock → Search → Google & shortcuts*). Google ocupa el primer botón y abre su búsqueda, con acceso web si falta la aplicación. Los otros cuatro empiezan con Buscar apps, Cámara, Grupo de widgets y Añadir. Puedes cambiar cada uno desde la misma pantalla o manteniéndolo pulsado en el dock. En una barra estrecha puedes desplazar los cuatro botones. El ajuste anterior de la barra se conserva al actualizar.

Elige **Configurar widgets… → Añadir widget** para abrir el selector de Android. Cada acceso admite de uno a seis widgets, por ejemplo dos bandejas de correo o varios índices de bolsa. Dependen de las aplicaciones instaladas y de los permisos y ajustes que soliciten. El primer proveedor da su icono al acceso cuando está disponible y el número indica el total. Toca el acceso para consultar el grupo y **Editar** para cambiar la altura, reordenar, reemplazar o quitar elementos. El panel deja de escuchar actualizaciones al cerrarse. Al cambiar temporalmente un acceso por otra acción, se conserva el grupo en esa posición.

## Dock, cierre de carpetas y Estudio en 7.3

La vista previa del dock muestra una sola fila o conjunto de filas sobre el fondo. El editor conserva la vista al cambiar el tinte y el desenfoque. La muestra para desenfocar se toma en las coordenadas del escritorio de la vista previa, de modo que permanece alineada al desplazarse por Ajustes.

En teléfonos con el dock inferior, cada fila reserva el tamaño del icono más 8 dp por lado, con un mínimo de 48 dp. Las etiquetas, la búsqueda visible y el margen inferior añaden el espacio correspondiente. Se conservan los perfiles especiales con barra lateral, búsqueda en línea o búsqueda superior de plegables.

Las carpetas grandes, las portadas y las carpetas con widgets o más de cuatro accesos vuelven al centro de su vista previa real. Al interrumpir la apertura, el cierre parte de la posición alcanzada. Las carpetas pequeñas sencillas y las del cajón conservan la transición de Lawnchair con el recorte corregido. La rueda vuelve a su origen al pulsar Atrás o tocar fuera. Lanzar una app y abrir la carpeta completa siguen siendo acciones inmediatas.

En **Estudio de fondos**, los códigos y diseños guardados de Liquid Glass se abren con Flow y mantienen el resto de parámetros. No se sobrescriben al leerlos. Flow dibuja de tres a seis bandas según la densidad, con curvas que se adaptan a las carpetas y widgets. Las miniaturas muestran un encuadre vertical 3∶4. Los marcos de las carpetas y los widgets se controlan con los adornos individuales.

Flow reutiliza los trazados y degradados de cada página. Botanical y Constellation agrupan el polvo estelar en ocho pasadas. Las vistas previas y la exportación reutilizan los adornos de la misma escena hasta que cambian. La prueba de escritorio usa Java2D. Puedes guardar una muestra de las bandas sin el fondo con `python3 tests/wall/check.py /ruta/flow.png`.

En la versión 7.3 puedes pegar uno de estos códigos en **Estudio de fondos → Guardar → Importar** y pulsar **Aplicar**. Desde la versión 7.4 basta con elegir el diseño en la galería.

- **Marea** (al tocar) · `LC1.FLOW.42.-12407849.31.65.38.INTERACTIVE.1.66`
- **Ocaso** (estático) · `LC1.FLOW.15.-1214373.16.88.0.STATIC.1.74`
- **Iris** (dinámico) · `LC1.FLOW.6.-7110150.74.63.23.DYNAMIC.1.75`

## Editor de carpetas y fondos dinámicos en 7.2

**Editar carpeta** abre un panel inferior. La X descarta el borrador y **Aplicar** guarda los cambios de la carpeta. Los widgets conservan el guardado independiente del selector. Toca el nombre para editarlo. Para cambiar de pestaña, toca su título o desliza en horizontal sobre la vista previa o el contenido. Los interruptores y deslizadores conservan sus gestos. Con poca altura o letra grande la vista previa se desplaza con los controles.

**Tamaño** muestra ancho y alto por separado. Una medida queda desactivada si no cabe en ninguna combinación. Si la otra dimensión también tiene que cambiar, se elige la más cercana que quepa. La vista previa y la cabecera de Cuadrícula muestran la selección antes de guardar. Al aplicar, el launcher comprueba de nuevo el espacio disponible.

**Estilo** distingue la forma de cada carpeta del fondo compartido. El editor toma una muestra fija del fondo y del arte de Estudio. Si Android no permite leer el fondo base, usa una ilustración de ejemplo en la vista previa. El desenfoque se calcula en segundo plano y los cambios rápidos del control se agrupan. La edición no captura el contenido del escritorio.

Al guardar, las carpetas abiertas y cerradas vuelven a leer la opacidad y el tinte. La rueda comparte el ajuste de fondo y puede reutilizar la capa de Estudio desenfocada en Android 12 o posterior con aceleración gráfica. En el cajón a pantalla completa el desenfoque 2D se mantiene al bajar el tinte a 0 %. El fondo 3D del cajón sigue siendo independiente. Android puede limitar el acceso a fondos animados externos. En ese caso se conserva el tinte cuando no hay una imagen que desenfocar.

## Formas y rueda en 7.1

Mantén pulsada una carpeta del escritorio y selecciona **Editar carpeta → Tamaño**. Elige el espacio que ocupará y toca **Elegir forma**, o entra directamente en **Estilo**. Solo aparecen los formatos compatibles con las celdas elegidas y el contenido de la carpeta. Las cuatro formas nuevas requieren que todos los elementos sean accesos a apps. Pulsa **Aplicar** para guardar.

| Forma | Tamaños | Distribución |
| --- | --- | --- |
| Clásica | Todos | Distribución original de Lawnchair. |
| One UI | 2 × 2 | Nueve posiciones y miniaturas agrupadas si quedan más apps. |
| Destacada | 2 × 2, 2 × 3, 3 × 2 y 3 × 3 | Una app grande y hasta cuatro pequeñas por página. La primera se coloca arriba en 2 × 3 y a la izquierda en horizontal con escritura de izquierda a derecha. |
| Círculo | 2 × 2 y 3 × 3 | Tres apps alrededor de un punto central. Requiere al menos tres apps. |
| Triángulo | 2 × 2 y 3 × 3 | Tres apps en los vértices redondeados y un punto central. Requiere al menos tres apps. |
| Cápsula | 1 × 2, 1 × 3, 2 × 1 y 3 × 1 | Una fila o columna de hasta tres o cuatro apps según el largo. |

Toca un icono para lanzar la app o el punto central para abrir la carpeta. Desliza en horizontal para cambiar de página. La primera app de cada página de Destacada se elige reordenando los iconos de la carpeta. Si reduces el tamaño o quitas una app y la forma deja de ser compatible, se usa Clásica temporalmente. Vuelve a ser visible al recuperar la compatibilidad, salvo que elijas otra forma.

La **apertura circular** se activa aparte en **Apertura**. La rueda obtiene los iconos completos mediante la caché de Lawnchair. El editor usa el mismo mecanismo. Cada hueco cancela la solicitud anterior al cambiar de app y descarta respuestas antiguas. Una franja anular separa el botón central de los accesos incluso con los adornos desactivados.

## Adornos de carpeta en 7.0

Mantén pulsada una carpeta, suéltala y entra en **Editar carpeta → Adornos**. Las seis muestras usan el color seleccionado. Elige un motivo y ajusta la intensidad y la separación con sus controles. Se conservan el color y la opción de animación. Pulsa **Aplicar** para guardar o **Sin adorno** para quitarlo de esa carpeta.

| Formato | Sugerencia | Cómo se adapta |
| --- | --- | --- |
| Clásica | Flores | Cuatro detalles sobre el contorno circular o en las esquinas. |
| Portada | Halo | Más espacio para el icono de la primera app, incluso en el dock. |
| Ampliada | Marco | Borde doble a medida. Los motivos se reparten por los lados de la placa. |
| One UI 2 × 2 | Estrellas | Destellos en las esquinas para dejar libre la cuadrícula de apps. |
| Rueda | Ondas | Anillos interiores que acompañan el giro cuando hay animación. |
| Dock | Geometría | Dos detalles más pequeños en esquinas opuestas. |

Si activas la apertura circular, alterna **Carpeta** y **Rueda** en Adornos para ver el mismo diseño cerrado y abierto. Cambiar de formato adapta el dibujo sin sustituir el motivo que guardaste. Las máscaras circulares se detectan en el tema. Para otras máscaras personalizadas se aproxima el contorno con un rectángulo redondeado.

La rueda respeta el ahorro de batería, el movimiento estático de Estudio y las animaciones de Android. En modo interactivo detiene el efecto 1,25 segundos después del último giro. Los gestos siguen funcionando con el adorno estático. La vista previa animada dura hasta 2,8 segundos y puede repetirse.

## Pestañas y pulsación larga en 6.9

Mantén pulsada una carpeta del escritorio sin moverla y suéltala para ver los accesos. **Cambiar tamaño** abre los tiradores del escritorio. **Editar carpeta** abre el editor completo. **Widgets** va directamente a su última pestaña. La pulsación seguida de arrastre permite mover la carpeta. Si bloqueaste el escritorio, el menú permite desbloquearlo de forma explícita.

El lápiz al pie de una carpeta abierta lleva al mismo editor. El nombre se puede editar desde cualquier pestaña. **Aplicar** guarda los cambios juntos, salvo las operaciones del selector de widgets, que tienen su propio guardado.

| Pestaña | Controles |
| --- | --- |
| Tamaño | Nueve combinaciones de 1 × 1 a 3 × 3. Se atenúan las que no caben y se vuelve a comprobar el espacio al guardar. |
| Estilo | Vista clásica o One UI 2 × 2 de esta carpeta. El fondo, el tinte y el desenfoque usan los ajustes compartidos de todas las carpetas. |
| Apertura | Rueda de accesos y primera app como portada en 1 × 1. |
| Adornos | Diseño, intensidad, separación, animación y color. Aplicar el adorno a todas las carpetas requiere confirmar la sustitución. |
| Widgets | Hasta cuatro widgets por carpeta con el selector del launcher para añadir, cambiar o quitar cada uno. |

Las carpetas del dock conservan una celda y ofrecen **Editar dock** y **Editar carpeta**. Se ocultan los controles exclusivos del escritorio. En **Ajustes → Dock** hay pestañas de **Diseño**, **Fondo** y **Buscar**. El acceso desde **Opacidad y desenfoque** abre **Fondo** directamente. Los ajustes generales de **Carpetas** se dividen en **Estilo** y **Diseño**.

## Giro de carpetas en 6.8

En una carpeta con **Apertura circular**, arrastra un icono o el espacio entre dos iconos para girar la rueda en cualquier dirección. Suelta el dedo con impulso para que siga girando. Un toque sobre la rueda en movimiento la frena. Toca una app con la rueda quieta para abrirla. Si Android tiene las animaciones desactivadas, la rueda sigue el dedo y se detiene al soltarlo.

Se ven hasta ocho accesos a la vez. Si hay más, cada paso introduce otro entre la última posición y la primera. Puedes recorrer todas las apps y accesos directos de la carpeta. El orden guardado se conserva. Al volver a abrirla verás el principio de la lista. El botón central abre la carpeta completa, incluidos los widgets y los pares de apps.

## Carpetas del escritorio en 6.7

Mantén pulsada una carpeta con el escritorio desbloqueado y elige **Editar carpeta**. Los ajustes se guardan en cada carpeta. Las carpetas anteriores mantienen su aspecto al actualizar.

- **2 × 2 · Estilo One UI** ocupa cuatro celdas y distribuye las apps en una cuadrícula de 3 × 3. Toca una app para abrirla. Si hay más de nueve, el último espacio agrupa miniaturas. Desliza para cambiar de página. Toca las miniaturas, un hueco libre o el margen para abrir la carpeta. Los avisos por app siguen los permisos y el estilo de notificaciones de Lawnchair.
- **Apertura circular** despliega hasta ocho accesos alrededor de un botón central. Toca ese botón para abrir la carpeta completa con los widgets, más apps y los pares de aplicaciones. Toca fuera o pulsa Atrás para cerrar. Puedes combinar esta opción con cualquier tamaño. En una carpeta 1 × 1 con portada, desliza hacia arriba para desplegarla y toca para abrir la app de portada.
- **1 × 1 · Normal** y **2 × 2 · Clásica** usan el dibujo anterior. En la pestaña Tamaño también puedes elegir formatos rectangulares. Si el nuevo tamaño no cabe, el diálogo conserva los ajustes y permite volver a elegir.

El estilo grande adapta el fondo y los iconos de la versión instalada. Con el color predeterminado y sin efecto explícito, el fondo opaco recibe un tinte del 45 %. La apertura circular es una interpretación de la referencia visual de Home Up. Con exploración táctil, menos de dos accesos compatibles o espacio insuficiente para botones de 48 dp se abre la carpeta completa.

El kit guarda los indicadores de estilo y apertura en los bits `0x20` y `0x40` de `FolderInfo.options`. Los cambios de tamaño reutilizan las comprobaciones de posición del launcher. El dock y el cajón ignoran ambos indicadores.

## Píldora de búsqueda en 6.6

En **Editar dock → Buscar → Widgets del dock**, elige **Píldora de búsqueda**. El botón muestra una lupa y el texto Buscar, abre el proveedor configurado y admite pulsación larga para editar el dock. Si prefieres los accesos directos al micrófono y a Lens, vuelve a **Barra grande · Lawnchair**. El cambio conserva los ajustes de la barra y la selección de widgets.

La píldora es un modo adicional del selector existente, identificado como `pill`. Se mantiene el modo guardado al actualizar. En teléfonos en vertical, el botón queda sobre las apps si hay sitio para una zona táctil de 48 dp y una separación de 4 dp. En un espacio más reducido se aprovecha la posición original del buscador. En pantallas estrechas el botón puede mostrar solo la lupa, conservando la etiqueta de accesibilidad. El color y el desenfoque de la zona del buscador usan el contorno de la píldora.

El kit compila `SearchPill.java` y `PillSlot.java` desde `lawnchair/src/app/lawnchair/personal/`. Mantén la estructura del repositorio al ejecutar los scripts.

## Fondo del dock en 6.5

Abre **Ajustes → Dock → Fondo** o **Opacidad y desenfoque → Dock ↗**. Activa **Mostrar fondo** y elige **Forma del dock**. Todas las entradas abren el mismo editor con guardado automático.

- **Flotante** rodea la fila de apps y el buscador o los widgets. Deja espacio para la barra del sistema y redondea las cuatro esquinas.
- **Desde abajo** llega al borde inferior con el margen inferior en cero. El radio se aplica a las esquinas superiores. Si das margen a la base, sus esquinas también se redondean.

Ambos estilos comparten color, radio de esquina de 0 a 100 dp, opacidad del color de 0 a 100 %, desenfoque gaussiano opcional con intensidad de 1 a 50 y cuatro márgenes adicionales de 0 a 100 px. El radio efectivo se limita al espacio disponible. El tinte y el desenfoque usan el mismo contorno. Con un tinte al 100 % el desenfoque queda cubierto. Si Android restringe el fondo, prueba a aplicarlo desde la galería de Lawnchair.

En la primera apertura, `DockStyle` toma la opacidad y el desenfoque que prevalecían en la versión anterior. Si el fondo activo tenía margen inferior o dos márgenes laterales, se inicia en Flotante. Si llegaba al borde, se inicia en Desde abajo. Un fondo desactivado permanece apagado y ofrece Flotante al encenderlo por primera vez. Los márgenes, el color y el radio conservan sus preferencias nativas. Al ocultar y volver a mostrar el fondo se recupera su estado de desenfoque.

El editor general de efectos excluye el dock de la copia y del guardado. Así, aplicar un borrador de otra zona no revierte un cambio reciente en el dock. La barra de búsqueda conserva su propio fondo. El nombre de sus controles indica qué elemento modifican.

En Inicio, el ajuste experimental de desenfoque enlaza al editor de efectos cuando existe un efecto personalizado. Con el fondo predeterminado se conservan los controles nativos. Cuando ocultas la barra de búsqueda del cajón se suspenden las peticiones automáticas de teclado y el acceso desde el buscador del dock usa su proveedor habitual. Las preferencias anteriores vuelven a tener efecto al mostrar la barra.

## Inicio, carpetas y Personalize en 6.4

El menú de Inicio y su editor omiten «App list» incluso al recuperar un orden guardado. El gesto de deslizar hacia arriba y la acción de accesibilidad para abrir el cajón siguen disponibles.

La carpeta reserva espacio para las apps y el pie antes de calcular el alto del widget. El panel ajusta la escala con las dimensiones mínimas y el relleno del proveedor. Toca el título para ampliar el widget, usa la flecha para plegarlo y desliza sobre el título para cambiar de widget. La selección y el estado del panel se guardan por carpeta. Si solo cabe la cabecera, esta abre la vista ampliada. Si tampoco cabe, usa el acceso del pie.

Personalize prepara las cinco miniaturas en segundo plano y las reutiliza mientras el proceso siga activo. Si una falla, vuelve a intentarlo con menor resolución y conserva las demás. Al volver al menú se comprueban los elementos que faltan.

## Relieve 3D y Órbita 3D

En **Opacidad y desenfoque → Cajón → Gaussiano**, activa **Gaussian Splatting 3D** y pulsa **Aplicar**. En inglés la ruta es **Opacity and blur → Drawer → Gaussian**. Gaussiano usa desenfoque 2D de forma predeterminada. Se conserva el valor guardado del interruptor 3D al actualizar. El interruptor solo afecta al cajón y se guarda al aplicar los cambios.

El efecto 3D usa una muestra del fondo de hasta 192 píxeles de lado mayor. El color, el contraste y la altura en la imagen sugieren la distancia de cada punto. El relieve es una interpretación artística de una imagen plana. Si Android restringe el acceso, el launcher intenta obtener los colores del fondo a partir de Android 8.1 y, en último término, usa un degradado neutro. Para conservar el dibujo de la foto, aplícala desde la galería de Lawnchair. El proceso es local y no captura la pantalla.

El **Estudio de fondos** ofrece **Gaussian Splatting 3D** para el relieve y **Órbita 3D** para la antigua escena de planeta, lunas y estrellas. Los diseños anteriores que usaban Gaussian Splatting 3D ahora muestran el relieve. Para recuperar el planeta, elige Órbita 3D. El cajón calcula su relieve por separado.

La perspectiva del cajón cambia al deslizar y al inclinar el teléfono. **Profundidad 3D** ajusta el encuadre y el movimiento. Con un tinte del 100 % se ve solo el color y se pausa la animación. El ahorro de batería y la desactivación de animaciones del sistema dejan una vista estática.

El parche de `drawer/` coloca la escena entre el color del panel y el contenido de la lista. `tests/check-drawer.sh` comprueba el ciclo de vida y la configuración con dobles de Android. `tests/input/check.sh` simula cambios de fondo, restricciones de acceso y resultados asíncronos que llegan tarde.

## Proyección y búsqueda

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
5. Aplica Gaussian Splatting 3D en el Estudio. Inclina el móvil en los dos ejes y comprueba el relieve sobre el fondo. Elige Órbita 3D y comprueba que aparece el planeta. Prueba el modo estático, vuelve a dinámico y activa el ahorro de batería. Guarda el diseño y vuelve a cargarlo. Comprueba también un diseño anterior.
6. En el cajón, escribe un nombre y pulsa Enter de inmediato. Prueba con varias apps, una búsqueda sin coincidencias y una consulta vacía. Repite con el botón Buscar del teclado en pantalla. Solo debe abrirse una aplicación de la consulta actual.
7. Activa Gaussian Splatting 3D en el cajón. Comprueba el resultado con una foto elegida en la galería de Lawnchair y con un fondo del sistema restringido. En el segundo caso espera un degradado. Aplica un tinte del 60 % y profundidad 40. Abre el cajón despacio, invierte el gesto, ábrelo del todo e inclina el teléfono. Comprueba el recorte de las esquinas, la nitidez de las etiquetas y el comportamiento al abrir la búsqueda o las categorías. Repite con ahorro de batería, al girar la pantalla y al volver de otra aplicación.
8. Desactiva el interruptor y sal sin aplicar para verificar que el cambio se descarta. Después desactívalo, aplica y comprueba que vuelve el control de desenfoque. Comprueba que las demás zonas siguen usando su configuración anterior.
9. Para comparar fluidez, usa el mismo diseño, densidad, movimiento y frecuencia de pantalla en ambas versiones. Restablece las estadísticas con `adb shell dumpsys gfxinfo app.lawnchair.debu6 reset`, repite los mismos gestos y captura `adb shell dumpsys gfxinfo app.lawnchair.debu6 framestats`. Las pruebas de JVM no miden tiempos del teléfono.
10. Mantén pulsado Inicio. Revisa el menú, edita el orden y restablécelo. Comprueba que «App list» queda fuera en los tres casos y abre el cajón mediante el gesto y con TalkBack.
11. Prueba un widget alto y otro ancho en una carpeta con pocas apps y en otra llena. Revisa las esquinas y la última fila de apps. Pliega el panel, abre el widget ampliado y comprueba la selección al volver a abrir la carpeta. Repite en horizontal y con el tamaño de pantalla aumentado.
12. Abre y cierra Personalize varias veces seguidas desde el inicio del proceso. Comprueba que se completan las cinco miniaturas, que se conservan al volver al menú y que se pueden seleccionar.
13. Actualiza desde la 6.4 con una opacidad del dock distinta de la nativa. Abre Editar dock y verifica el porcentaje. Desde Opacidad y desenfoque, cambia el tinte de otra zona sin aplicarlo, abre Dock ↗ y cambia el radio. Vuelve, copia el efecto al resto de zonas y aplica. Verifica que el dock conserva su radio y opacidad.
14. Prueba ambas formas con márgenes en cero. Ajusta cada margen, el radio y el desenfoque con el tinte al 40 %. Prueba la navegación por gestos y por botones, una y dos filas, orientación horizontal, el buscador oculto y los widgets. Desactiva el fondo, vuelve a Inicio y comprueba que desaparece. Al reactivarlo se deben conservar los controles.
15. Activa el teclado automático para el cajón, oculta la barra de búsqueda y abre el cajón con y sin pestañas de perfiles. Toca el buscador del dock y comprueba el proveedor. Vuelve a mostrar la barra, abre el cajón, escribe y pulsa Enter. Verifica el enlace desde ajustes experimentales con y sin un efecto de Inicio activo.
16. Desde la barra grande cambia a la píldora y vuelve al escritorio. Prueba los dos fondos del dock. Comprueba que los toques fuera del botón no abren la búsqueda y que al mantenerlo pulsado se respeta el bloqueo de Inicio. Cambia de proveedor y comprueba su apertura. Con búsqueda de apps, escribe el nombre de una app y pulsa Enter.
17. Alterna entre píldora, widgets y barra grande. Verifica que se conservan el proveedor, las opciones de la barra, los widgets y el modo al reiniciar. Prueba un teléfono con etiquetas, dos filas, páginas y navegación por gestos o botones. En pantalla grande comprueba la disposición lateral en ambos sentidos de lectura.
18. Elige el estilo grande para una carpeta con nueve apps. Toca la novena, añade una décima y comprueba las miniaturas, el gesto de página, las notificaciones y la etiqueta. Alterna entre ambos estilos 2 × 2. Intenta ampliar otra carpeta sin espacio y verifica que conserva sus ajustes.
19. Prueba la carpeta Radial en el centro y las esquinas del escritorio. Abre una app y después el botón central para acceder a un widget. Prueba Atrás, un toque fuera, el gesto de portada, el modo horizontal y la exploración táctil. Reinicia el launcher y comprueba los ajustes de ambas carpetas.
20. En una carpeta con doce apps, gira en ambos sentidos desde un icono y desde un hueco. Comprueba que todas aparecen, que se mantienen derechas y que al tocar cada una se abre la app visible. Frena durante la inercia, invierte el giro y repite con las animaciones de Android desactivadas. Prueba también un toque en el centro cuando la carpeta esté en una esquina.
21. Mantén pulsadas carpetas normales, ampliadas y con portada. Abre los tiradores desde Cambiar tamaño. Prueba los cuatro lados contra bordes y celdas ocupadas. Repite con el escritorio bloqueado y comprueba que el bloqueo se respeta. Revisa los accesos de una carpeta del dock.
22. En el editor, escribe un nombre, cambia entre pestañas, configura un estilo y un adorno y cancela. Repite y guarda. Reabre desde el lápiz y desde Widgets, configura un widget y vuelve del selector. Comprueba los avisos de alcance global.
23. Cambia de pestaña inmediatamente después de editar columnas, buscador y fondo. Confirma que se guardan y que el enlace de Opacidad y desenfoque abre Fondo una sola vez. Revisa la vista en horizontal y con letra grande.
24. Abre una carpeta con un color propio de la versión anterior. Prueba las seis muestras, cambia el tono y comprueba que la intensidad y la separación se mantienen. Cancela y comprueba que se conserva la configuración inicial. Repite y aplica a una sola carpeta.
25. Prueba 1 × 3, 3 × 1, One UI, portada y dock con separación mínima y máxima. Comprueba que se ven los iconos, las insignias y el nombre. Cambia entre un tema circular y uno redondeado y arrastra la carpeta.
26. Selecciona Radial, compara la vista previa y el escritorio y gira en los dos sentidos. Comprueba la pausa en modo interactivo y repite con ahorro de batería, animación desactivada y Sin adorno. Verifica que se pueden abrir las apps y el botón central.
27. Localiza una rueda de siete apps después de reiniciar el launcher. Gira, invierte el sentido y cambia de página antes de que terminen las cargas. Comprueba que cada icono actualizado abre la app correcta, incluidos los de perfil de trabajo. Prueba el anillo con y sin adornos.
28. En Estilos, comprueba las opciones de los nueve tamaños con dos, tres y más de nueve apps. Prueba Destacada en vertical y horizontal, la última página de Cápsula y el punto central de Círculo y Triángulo. Verifica los gestos y los avisos en ambas direcciones de escritura.
29. Elige Triángulo, vuelve a 1 × 1 con los tiradores y después recupera el tamaño anterior. Quita la tercera app y vuelve a añadirla. Comprueba la restauración del formato y los adornos tras reiniciar el launcher.
30. Con Estudio activo, cambia el tinte de 0 % a 100 % desde Fondo y comprueba otras carpetas, el dock y la rueda sin reiniciar. Repite con desenfoque y vuelve al modo Original. Comprueba el cajón 2D con el tinte al 0 %.
31. En el editor, desliza sobre la vista previa y el contenido, ajusta un deslizador y alterna pestañas. Prueba ancho y alto frente a celdas ocupadas. Renombra, cancela con la X, repite y guarda. Revisa texto grande, escritura de derecha a izquierda, tema claro y oscuro, apertura del teclado y modo horizontal.
32. Desplaza el editor del dock con el desenfoque activado. Alterna forma, tamaño de iconos, número de filas, etiquetas y buscador. Comprueba que el fondo se mantiene alineado y que no se ven apps del escritorio en la vista previa.
33. Abre una carpeta 2 × 2 y una 1 × 3, con y sin widget. Pulsa Atrás durante la apertura y vuelve a abrirla. Comprueba la posición final, el recorte y las insignias. En Radial, toca para detener el giro y pulsa el centro para abrir la vista completa.
34. Carga un código antiguo de Liquid Glass. Comprueba que se abre en Flow y mantiene la paleta. Cambia de página, prueba la respuesta al toque y exporta una imagen. Añade y quita un adorno y comprueba que la vista previa se actualiza.
35. Selecciona los nueve fondos, desplaza la colección y pulsa Repetir. Ajusta el color, cancela y vuelve a abrir. Después aplica una variante nueva, reinicia y verifica que conserva su forma. Repite con ahorro de batería.
36. En Marea, mantén el dedo apoyado cinco segundos y muévelo ligeramente. Comprueba que el pulso se agota y solo vuelve al tocar de nuevo. Arrastra un icono y prueba el cajón y la rueda. Compara con el movimiento ambiental de Iris.
37. Alterna entre barra grande, píldora y Google y accesos. Cambia dos accesos desde Ajustes y otros dos desde el dock. Prueba la búsqueda de Google, una app, un perfil bloqueado y el desplazamiento con poco ancho.
38. Crea dos grupos con proveedores distintos. Cancela un permiso, añade dos widgets al primero y cambia su orden. Verifica el icono, la cifra, la altura y el desplazamiento de las listas. Cierra el panel, vuelve a abrirlo y comprueba que quitar un widget no afecta al segundo grupo ni al escritorio.
39. En los temas claro y oscuro, abre la lista de accesos, busca hasta dejar una sola coincidencia y después ninguna. Revisa el texto, los estados de selección y el teclado en horizontal. Prueba también los diálogos de widgets y carpetas.
40. Como launcher predeterminado, asigna una acción publicada por una aplicación y otra del perfil de trabajo. Reinicia, prueba ambas y pausa el perfil de trabajo. Comprueba que no se abre la cuenta personal. Vuelve a probar sin ser launcher predeterminado.
41. Prueba Alarmas con y sin actividad pública, Cámara, Voz, Calendario, Ajustes, Google, Buscar apps, una app y un grupo de widgets. Verifica el margen al 0 %, 100 % y 170 % con gestos y navegación por botones. Comprueba que puedes tocar la fila inferior sin interceptar el gesto de inicio.
42. Alterna entre **Ver todas** y **Ver fila**, abre un diseño de Flow y oculta los iconos. Comprueba que la selección se mantiene al ampliar la vista previa y al cambiar de pestaña.
43. Arrastra el tono sin soltarlo durante varios segundos. Pulsa Deshacer una sola vez y comprueba que recuperas el color inicial. Rehaz el cambio, prueba otra composición y verifica que el escritorio conserva el estilo anterior hasta que pulses Aplicar.
44. Guarda un estilo con nombre, carga su miniatura y comprueba que se abre Ajustar. Cancela primero el reemplazo y luego la eliminación del estilo. Exporta un PNG e importa un código. Verifica que sigues teniendo la copia inicial.
45. Alterna entre un patrón estático, Flow y un fondo 3D en los temas claro y oscuro. Revisa los controles de composición y movimiento, el contraste de los diálogos y el acceso a las acciones con una pantalla estrecha y el teclado visible.
46. Instala sobre la versión 7.6 con una app, un acceso de trabajo y dos grupos de widgets configurados. Mueve los grupos, cierra sin guardar y comprueba el orden inicial. Repite, guarda, reinicia y comprueba el contenido, la numeración y los tamaños.
47. Prueba Alarmas con un reloj que muestre la lista y otro que solo permita abrir la aplicación. Revisa el día y la hora de la próxima alarma en formatos de 12 y 24 horas. Repite sin alarma programada. Comprueba que ni Probar ni el acceso guardado abren los ajustes de hora o crean una alarma.
48. Busca una acción por nombre de la app y parte de la acción sin acentos. Revisa los iconos al desplazarte y la tecla de búsqueda con un único resultado. Cambia de tema y de orientación. Con la pantalla de inicio bloqueada, comprueba la protección de la pulsación larga.
49. Actualiza desde 7.7 con accesos reordenados y un grupo de widgets. Mantén pulsado Google, sustitúyelo por una app y arrastra un acceso entre filas. Comprueba tanto Guardar como cerrar sin guardar.
50. Baja la cantidad a un icono, guarda y vuelve a ampliarla hasta ocho. Revisa el orden, las asignaciones y los widgets tras reiniciar. Desplaza la barra del escritorio en una pantalla estrecha y vuelve a asignar Google.
51. Prueba un toque corto, el arrastre con un segundo dedo, la cancelación, las acciones de TalkBack y Ctrl con las flechas. Repite en horizontal, en una interfaz de derecha a izquierda y con animaciones desactivadas.
52. Abre un grupo vacío y otro con varios widgets. Cambia las cinco alturas, pulsa Listo y vuelve a abrir el grupo. Comprueba los botones y la marca de selección con texto grande y en los dos temas.
53. Pon un widget de música en el escritorio. Inicia y pausa la reproducción, sal y vuelve rápidamente varias veces, bloquea el teléfono y cambia de pista. Comprueba el contenido y los controles sin redimensionar el widget.
54. Mueve una carpeta grande sobre otra cerrada. Repite con el menú y otra página. Reinicia el launcher, abre los niveles, lanza una app y saca una subcarpeta. Comprueba que un escritorio lleno conserva la subcarpeta y que el botón Atrás vuelve al nivel anterior.
55. Configura Doble toque para una app con dos iconos en el mismo perfil y una copia de trabajo. Selecciona un widget, cancela su sustitución, vuelve a abrirlo y prueba sus botones. Comprueba los temas, texto grande, el gesto de deslizar y la pulsación larga.
56. Cambia a Ventana flotante y prueba tanto en modo de ventanas libres como en un móvil sin soporte. Verifica una única apertura por gesto, el toque simple y la respuesta inmediata al desactivar. Prueba teclado, TalkBack y arrastre.
57. Prueba los ocho estilos con 2, 7 y 12 apps. Comprueba el ajuste sugerido, el caso sin espacio, Cancelar, Aplicar y el reinicio del launcher. Compara las formas en tema claro y oscuro con adornos y desenfoque.
58. En Radial, gira en ambos sentidos y comprueba las notificaciones y los accesos después de soltar. Toca para frenar, arrastra cruzando el centro y cancela con otro dedo. Abre la carpeta desde el centro, entra en una subcarpeta y verifica los widgets. Repite con animaciones desactivadas.
59. Mantén pulsada la rueda para cambiar de tamaño o moverla. En una carpeta de 1 × 1 prueba el gesto de portada. Verifica la exploración táctil y que una carpeta previamente configurada con apertura circular se abra de forma normal.
60. Prueba Pila y Protagonista en los puntos de solapamiento y las zonas visibles de las apps posteriores. Prueba Arco y Pila en horizontal. Compara los indicadores de página con la silueta y la vista del Estudio.
61. Abre un grupo con correo y calendario. Prueba un gesto corto, otro rápido, una inversión de dirección, un segundo dedo y un arrastre desde la cabecera con el grupo a media altura. Comprueba que el cierre no abre mensajes y que el mismo acceso recupera los widgets y su orden.
62. Desplázate dentro del correo y de la lista exterior hasta el principio. Ningún gesto iniciado a media altura debe cerrar el panel. Prueba un gesto nuevo hacia abajo. Repite con el editor abierto, con TalkBack y con las animaciones desactivadas. Revisa Editar, X y Atrás.
63. Mantén pulsado un espacio libre del escritorio, elige Personalizar y abre Estudio de fondos. Cambia entre Estilos, Ajustar y Biblioteca. Vuelve con Atrás y repite desde la galería. Comprueba que el launcher no se reinicia y que salir sin aplicar mantiene el fondo anterior.
64. Configura un widget en Mantener y otro en Doble toque. Comprueba que la vista rápida solo se ve mientras pulsas, que al soltar no se abre la aplicación y que el segundo gesto conserva su widget. Repite en el escritorio y en el dock. Repite la pulsación enseguida y comprueba que sigue apareciendo la vista previa. Desliza hasta **Más** y suelta. Verifica el menú completo, un acceso de la app, un deslizamiento de vuelta al icono, un arrastre lateral y una pérdida de foco.
65. Si Android permite la vista de una app, mantenla pulsada y comprueba que la ventana desaparece al soltar y que la tarea anterior sigue intacta. Repite con una app incompatible y verifica que la opción queda desactivada y el selector de widgets sigue disponible.
66. En el extremo derecho del escritorio, amplía una carpeta de cuatro apps a 2×2 y ponle un nombre corto. Activa el desenfoque de carpetas con un tinte del 60 %. Toca el espacio libre de la carpeta varias veces para abrirla y cerrarla. Comprueba que el fondo cubre hasta las cuatro esquinas, que aparece un solo nombre y que el del escritorio vuelve al cerrar. Repite a la izquierda, con un diseño de Estudio, con Atrás durante la apertura y con las animaciones desactivadas.
