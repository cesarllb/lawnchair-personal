# Lawnchair Personal

Esta rama reconstruye el dock sobre el commit `a3b81d8` de Lawnchair 16. El código de la rama cubre el editor del dock, los accesos de búsqueda y los widgets. Las demás personalizaciones de la versión Personal v6 aún no se han migrado a este proyecto de Android Studio.

## Compilar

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
3. Cambia el número de columnas, activa las etiquetas y pulsa **Cancelar**. Comprueba que se conserva el diseño anterior. Repite con **Aplicar** y vuelve a abrir el editor para verificar los valores guardados.
4. Elige un widget ancho o dos espacios. Prueba una búsqueda de aplicaciones y un widget del sistema. Si cancelas el permiso para el nuevo widget, el anterior debe mantenerse.
5. Comprueba que puedes arrastrar iconos y cambiar de página con un gesto horizontal. Bloquea el escritorio y verifica que no se pueda editar.
6. En una tableta o un plegable abierto, verifica que sigue disponible la disposición de dos paneles o con buscador en línea según el perfil.

La prueba de regresión de geometría está en `quickstep/tests/multivalentTests/src/com/android/quickstep/HotseatWidthCalculationTest.kt`. Requiere el entorno de pruebas Android de Launcher3. La tarea de ensamblado de Gradle no la ejecuta.
