# Lawnchair Personal

Esta rama reconstruye el dock sobre el commit `a3b81d8` de Lawnchair 16. El proyecto Gradle incluye el editor del dock, la píldora de búsqueda, los widgets y la apertura de aplicaciones con Enter desde la búsqueda. El menú de Inicio ya omite el acceso «App list» y conserva la acción de accesibilidad. La migración de las demás personalizaciones de Personal v6 a Android Studio sigue pendiente.

Para generar la actualización de prueba **9.8**, sigue [las instrucciones de Personal 9.8](tools/personal-v6/README.md). El kit requiere una copia local de la APK Personal v6 original. Incluye las carpetas Destacada, Círculo, Triángulo y Cápsula, los adornos adaptados a cada forma, la carpeta Radial con giro directo en el escritorio y carga de iconos en segundo plano, el panel de edición con pestañas deslizables, los ajustes de fondo para la rueda y las carpetas, los tiradores de tamaño y ambos estilos de fondo del dock. El proyecto Gradle y el kit comparten la píldora de búsqueda, la vista previa del dock y el cálculo de altura de sus filas. La actualización 7.3 del kit también corrige el cierre de las carpetas y la rueda, renueva Flow y retira Liquid Glass del Estudio.

La versión 7.4 del kit integra nueve diseños con vistas previas en **Estudio de fondos → Estilos → Colección Flow**. Limita cada pulsación a un efecto y reutiliza fotogramas del fondo. En **Dock → Buscar → Google y accesos** puedes combinar la búsqueda de Google con cuatro accesos configurables a apps, acciones o grupos de hasta seis widgets.

En la versión 7.5 del kit, **Accesos del sistema** permite buscar las acciones que publican las aplicaciones instaladas. Se corrige el contraste de los diálogos y la separación inferior de la barra compacta. Alarmas también puede abrir Reloj si el dispositivo no permite entrar directamente en la lista de alarmas.

La versión 7.6 organiza el **Estudio de fondos** en **Estilos**, **Ajustar** y **Biblioteca**. Compara los nueve diseños de Flow en una cuadrícula, prueba los cambios junto a la vista previa y usa Deshacer y Rehacer antes de aplicar. Puedes guardar un estilo con nombre y volver a editarlo más tarde.

La versión 7.7 del kit reúne los cuatro accesos junto a Google en **Editar accesos**. Puedes cambiar su orden antes de guardar, buscar apps y acciones por nombre y probar Alarmas. El editor muestra la próxima alarma que comunica Android. El acceso intenta abrir la lista del reloj o la aplicación Reloj.

En **7.8** puedes arrastrar los iconos en **Editar accesos**, elegir entre uno y ocho y sustituir Google por otra acción. Al reducir la cantidad, los accesos ocultos conservan su configuración. El menú de widgets de la barra incluye un selector visual de altura para cada widget.

En **7.9**, mantén pulsado un icono del escritorio o del dock y elige **Doble toque**. Puedes abrir un widget concreto o solicitar una ventana flotante. Si el dispositivo ignora el tamaño solicitado, abrirá la app normalmente. Para anidar carpetas, arrastra una sobre otra en el escritorio o usa **Mover a otra carpeta**. Esta versión también recupera actualizaciones de widgets que quedaban pendientes al volver a Inicio.

En **8.0**, abre **Editar carpeta → Estilos** para elegir entre Cuadrícula, Radial, Panal, Corazón, Arco, Diamante, Protagonista y Pila. Siguen disponibles Clásica, Destacada, Círculo, Triángulo y Cápsula. Las tarjetas indican el espacio que requiere cada diseño. En **Radial**, gira los iconos directamente sobre el escritorio, toca una app para abrirla o pulsa el centro para ver toda la carpeta.

En **8.1** puedes cerrar el panel de widgets de un acceso deslizando hacia abajo desde la cabecera o el tirador. También puedes hacerlo sobre el contenido cuando la lista y el widget estén al principio. Para volver a verlo, toca el mismo acceso.

La actualización **8.2** corrige el cierre al entrar en **Personalizar → Estudio de fondos**. Conserva los diseños guardados y la configuración del escritorio.

En **8.3** puedes mantener pulsado un icono del escritorio o del dock y abrir **Gestos de la app → Mantener**. Elige un widget o, si Android y la app lo permiten, una ventana temporal de la app. Suelta para ocultarla. El doble toque se configura por separado.

La versión **8.4** corrige la franja que podía quedar sin desenfoque al abrir una carpeta junto al borde del escritorio. También oculta la etiqueta de la carpeta grande mientras está abierta y la recupera al cerrar.

En **8.5**, **Editar carpeta → Popup** permite elegir forma, entrada y posición sin cambiar el tamaño del icono. En **Estilos** puedes alternar entre páginas y desplazamiento vertical en las carpetas grandes. La rueda conserva el giro. La barra del dock añade iconos por acceso, una baraja de hasta tres apps de widgets y **Controles del sistema**.

En **8.6**, abre **Ajustes del lanzador → Copia de seguridad y restauración → Crear copia de seguridad**. Activa **Diseño y configuración** para guardar también el dock, los gestos, las carpetas, los ajustes de widgets y el Estudio. Añade **Fondo de pantalla** para incluir una imagen accesible y hasta cuatro fondos recientes. Crea una copia nueva después de actualizar. Los archivos de versiones anteriores solo pueden recuperar lo que contenían. Instala primero las aplicaciones correspondientes en el teléfono de destino. Android puede pedir que vuelvas a vincular widgets y a activar el fondo animado.

En **8.7**, elige Cápsula, Isla, Compacto o Panel en **Editar dock → Diseño**. Usa **Personalizar** para ajustar el espacio y las esquinas. En **Barra**, toca un icono de la vista previa o entra en **Editar accesos**. El acceso **Controles del sistema** incluye el estado de las conexiones y abre los controles de Android. **Gestos de la app** está disponible también para las sugerencias del dock. Al mantener pulsado un icono con **Vista rápida de la app**, se intenta abrir una ventana temporal. Si Android no la admite, se muestra un widget o una ficha de la aplicación.

En la versión 8.8, los fondos dinámicos generan formas alrededor de los elementos del escritorio y excluyen las apps, carpetas y barra de accesos del dock. Se conservan los adornos manuales y los ajustes de fondo del dock.

La versión 8.9 activa por defecto el fondo transparente de **At a Glance**. Mantén pulsado el widget fijo y elige **Personalizar → Ancho en el escritorio → Mitad** para liberar las últimas columnas de la primera fila. El control de ancho también está en el proyecto Gradle. El control de los patrones pertenece al Estudio del kit Personal.

En **9.0** del kit, mantén pulsado un widget del escritorio y toca el icono de capas. Desde 9.2, **Añadir widget** abre el selector de Inicio con buscador y grupos por app. Al completar la configuración verás la nueva página seleccionada. Desliza el widget a los lados en el escritorio o toca una fila en el editor para cambiar la página visible.

En **9.1** del kit, las vistas previas del dock y el escritorio incluyen accesos de la app. Mantén pulsado, desliza el dedo hasta que se ilumine un acceso y suelta para abrirlo. **Más** abre el menú completo de Lawnchair. Suelta en el icono para cerrar o empieza moviendo el dedo hacia un lado para arrastrarlo.

En **9.2**, mantén pulsado un icono y abre **Gestos de la app → ↑ Deslizar**. Asigna un widget a un icono fijo del dock o del escritorio. El icono de Teléfono del perfil personal también ofrece **Contactos favoritos** al deslizar o al tocar dos veces. Si ya tienes una vista previa, desliza hasta **Favoritos** para consultar la lista o hasta **Más** para editar los gestos.

**Favoritos** usa los contactos de Android marcados con estrella que tienen teléfono. Puedes abrir el marcador, redactar un SMS o abrir el chat de WhatsApp. **Llamar directamente** requiere activación y permiso. La lista se lee al abrirla y queda fuera de las copias de seguridad, igual que la opción de llamar directamente.

En **9.4**, los grupos de widgets de la barra permiten colocar varias tarjetas en una fila. Abre el acceso, toca **Editar**, selecciona una tarjeta y arrastra la cabecera o la esquina inferior derecha. Para ajustar los widgets de los iconos, entra en **Gestos de la app → Doble toque, Mantener o Deslizar → Tamaño y posición**. Las carpetas ofrecen estos controles en la vista ampliada de cada widget. La copia de seguridad incluye las medidas y la posición por widget.

En **9.5** puedes mover el panel completo de widgets o controles del dock con **Tamaño y posición**. Cada acceso recuerda sus medidas al reordenarlo. En **Personalizar → Deslizador** puedes añadir hasta 32 apps y accesos del sistema, elegir cualquiera de los cuatro bordes y recorrerlos con un gesto. Mantén pulsado un icono del deslizador para editarlo. Ambos ajustes se incluyen en las copias de diseño y configuración.

En **9.6**, las pilas del escritorio muestran el widget activo centrado y hasta dos cartas inclinadas a la izquierda. Al deslizar horizontalmente, las cartas se separan e intercambian sus posiciones. La animación reutiliza las vistas cargadas y respeta los ajustes de movimiento de Android.

En **9.7**, puedes soltar iconos en las distintas celdas de una carpeta grande del escritorio, incluidas las rectangulares. El contorno se ilumina cuando la carpeta puede recibir el icono. La carpeta permanece cerrada mientras arrastras. Las de 1×1 siguen abriéndose al mantener un icono encima.

En **9.8**, el launcher prepara vistas vacías para los iconos de carpeta en ratos libres y reutiliza la escena del fondo durante las transiciones de carpetas y cajón. El cajón 3D también reutiliza cálculos en movimientos pequeños. Se mantienen los ajustes y la duración de las animaciones.

En **9.3**, los diseños **Cápsula**, **Isla**, **Compacto** y **Panel** se ajustan a la barra de accesos cuando está debajo de las apps. En **Editar dock → Diseño**, las miniaturas y **Personalizar** muestran la fila de accesos. Cambiar de diseño conserva la selección, el orden y los grupos de widgets. La barra ocupa 40 dp visuales y mantiene 48 dp de alto para tocar. Si los accesos no caben, desliza la fila hacia un lado.

## Compilar el proyecto Gradle

Se necesita JDK 21, el SDK de Android que indica el proyecto y el submódulo de SystemUI.

```sh
git clone --branch personal-v6 --recurse-submodules https://github.com/cesarllb/lawnchair-personal.git
cd lawnchair-personal
./gradlew assembleLawnWithQuickstepGithubDebug
```

La APK se genera bajo `build/outputs/apk/`. La compilación de depuración de GitHub usa el identificador `app.lawnchair.debug`. Android solo admite una actualización si la firma coincide con la instalación existente. Guarda una copia de seguridad antes de cambiar de instalación.

## Comprobar el dock

1. En un teléfono en vertical, usa una página, una fila y cuatro columnas. Activa y desactiva la barra de tareas del teléfono. La fila debe conservar los márgenes y el buscador debe quedar debajo de los iconos.
2. Con el escritorio desbloqueado, mantén pulsada una celda vacía. Debe abrirse **Editar dock** tanto con una página como con varias. Si está lleno, mantén pulsado el centro del buscador o abre **Editar dock** desde el menú del escritorio.
3. Cambia el número de columnas y activa las etiquetas. Vuelve directamente a Inicio. Abre **Ajustes → Dock** y comprueba que ambos cambios se guardaron. Cambia después la cuadrícula del escritorio y verifica que las columnas del dock siguen igual.
4. En **Buscar · Widgets del dock** elige **Widgets del dock**. Prueba un widget ancho o dos espacios. Prueba una búsqueda de aplicaciones y un widget del sistema. Si cancelas el permiso para el nuevo widget, el anterior debe mantenerse.
5. Comprueba que puedes arrastrar iconos y cambiar de página con un gesto horizontal. Bloquea el escritorio y verifica que no se pueda editar.
6. En una tableta o un plegable abierto, verifica que sigue disponible la disposición de dos paneles o con buscador en línea según el perfil.

La prueba de regresión de geometría está en `quickstep/tests/multivalentTests/src/com/android/quickstep/HotseatWidthCalculationTest.kt`. Requiere el entorno de pruebas Android de Launcher3. La tarea de ensamblado de Gradle no la ejecuta.

En **Editar dock → Buscar · Widgets del dock** selecciona **Píldora de búsqueda** y comprueba el tamaño de la vista previa. Toca la píldora para buscar y mantenla pulsada para editar el dock. Al volver a **Barra grande · Lawnchair** se conservan las opciones de la barra.
