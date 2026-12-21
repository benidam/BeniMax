# BeniMax · Informe de la fase 8

21 de diciembre de 2026 · Android · Java y XML · Paquete `com.abencar.benimax`

**Resultado.** APK de depuración generado. Se verificaron la lógica, el almacenamiento local y varios recorridos en Android contra un emulador de Firestore. No se utilizaron cuentas ni documentos de producción.

## Funcionalidades

| Área | Cambios |
|---|---|
| Perfil | Nombre en Firebase Authentication, cambio de correo con enlace de verificación, avatar de iniciales, edad y altura opcionales, nivel, preferencias, descanso predeterminado, acceso a Progreso y cierre de sesión. |
| Progreso | Filtros de 7, 30, 90 días e histórico. Peso y gráfica, días y sesiones, duración, volumen, series por grupo principal, calendario mensual y evolución de las cargas con récord histórico. |
| Objetivos | Creación, modificación de la cifra y eliminación confirmada. Cada indicador compara el valor registrado con la meta elegida por el usuario. |
| Rutinas | Selección del tipo por ejercicio. Al duplicar se conservan los objetivos. El descanso del perfil se aplica a nuevas incorporaciones. |
| Entrenamiento | Series con carga, solo repeticiones con RIR o segundos. Cuenta atrás de trabajo con pausa, continuación y parada, independiente del descanso. Guardado manual de la duración realizada. |
| Navegación | Barra inferior en Inicio, Entrenar, Biblioteca, Progreso y Perfil. Mis rutinas y Plan semanal siguen accesibles desde Inicio. |

### Cómo interpretar los datos

Se usan sesiones finalizadas y fechas locales de cierre. Se descartan identificadores repetidos en el resumen. Dos sesiones del mismo día aportan un día activo y dos sesiones. El tiempo es la suma de las duraciones de las sesiones, incluido el descanso. El volumen suma kg × repeticiones únicamente con carga. Cada serie cuenta en un solo grupo principal según el nombre actual en el catálogo. Las que no se pueden asociar aparecen sin clasificar. Las rectificaciones futuras del grupo en el catálogo pueden cambiar ese desglose histórico.

El filtro de fechas no modifica el último peso conocido, el récord absoluto ni las metas. Las metas de días cuentan desde el lunes, las de carga usan el máximo registrado y las de sesiones cuentan todo el historial. Las curvas requieren dos puntos. La carga graficada es la máxima de cada sesión, no un máximo teórico. Los objetivos no incluyen recomendaciones físicas automáticas.

## Datos y compatibilidad

- Nombre y correo usan la cuenta autenticada. El cambio de correo queda pendiente hasta completar la verificación. El avatar se genera a partir de las iniciales.
- Edad, altura, preferencias, nivel, descanso y metas se guardan por UID en preferencias privadas, excluidas de las copias automáticas. No se sincronizan entre dispositivos. Borrar los datos de la app o desinstalarla elimina estos ajustes.
- Se reutilizan las colecciones existentes. En los objetivos de la rutina y las series, la ausencia de tipo conserva el formato original. Las series libres incluyen `tipo=libre`, `reps` y `rir`. Las de tiempo incluyen `tipo=tiempo` y `segundos`, sin repeticiones, carga ni RIR. No se migraron documentos. Las versiones anteriores de la app no conocen los nuevos formatos y conviene actualizar todos los dispositivos antes de usarlos.
- Se respetan los límites de consulta de 21 sesiones y 31 pesajes. Progreso recorre las páginas de sesiones para calcular marcas absolutas y metas acumuladas. Con historiales largos supondrá más lecturas al abrir la pantalla. Los filtros reutilizan las sesiones ya consultadas.
- No se cambiaron ni publicaron reglas. El archivo local `firestore.rules` no contiene el bloque de favoritos que sí figura en la copia consolidada de fase 6 utilizada en el emulador. No desplegar el archivo local sin compararlo con la versión publicada. Se comprobó el identificador de proyecto `benimax` en la configuración de la aplicación, sin auditar las reglas desplegadas en esta fase.

## Pruebas y resultados reales

| Verificación | Resultado |
|---|---|
| Compilación local | Se compiló después de perfil, progreso, objetivos, tipos y navegación. Última ejecución de `.\gradlew.bat assembleDebug test assembleDebugAndroidTest --offline` con BUILD SUCCESSFUL. |
| JUnit | 60 pruebas superadas, ninguna omitida. Diez nuevas para modos, compatibilidad, duplicación, volumen, filtros, agrupación, privacidad y recuperación del reloj. |
| Firestore local | 51 peticiones con resultado esperado, 17 permitidas y 34 denegadas. Dos UID simulados y peticiones anónimas en `demo-benimax`. Se verificaron también favoritos, catálogo, límites de consulta, edición y lectura del descanso, duplicados y accesos ajenos. El emulador se reinició en inglés por un error interno de localización al evaluar un campo ausente. |
| Android físico | Se instaló una copia aislada con identidad simulada, configuración de demostración, SDK Android y Firestore local. Dos pruebas instrumentadas finales superadas, una de paquete y otra de recorrido. Se retiraron los dos APK de prueba y las redirecciones de puertos. La aplicación habitual permanece instalada. |

### Casos comprobados en el móvil

1. Crear y recuperar en el emulador una rutina con descanso de 75 segundos. Abrir Inicio y Perfil. Guardar 57 segundos de preferencia local sin escribir en la clave de otro UID.
2. Iniciar un ejercicio de tiempo, comprobar el bloqueo del guardado durante la cuenta atrás, desactivar la red del SDK, comprobar la serie pendiente y reconectar. Continuar con repeticiones sin peso.
3. Cerrar y volver a abrir la pantalla, recuperar el ejercicio y el RIR y comprobar que otro UID no lee el borrador. Cerrar la sesión de entrenamiento y comprobar dos series, dos segundos, ocho repeticiones y volumen cero.
4. Simular una respuesta de cierre perdida precargando la misma sesión en el emulador antes del reintento. Se conservó un único documento para la rutina y se retiró el borrador. La primera simulación se escribía antes de cerrar la pantalla y Android la sobrescribía en onPause. Se corrigió el orden del ensayo y se repitió correctamente.
5. Abrir editor, historial, biblioteca y progreso. Crear una meta semanal, pasar de tres días a dos, comprobar el indicador del 33 % al 50 % y eliminarla. Registrar y recuperar un peso de prueba y abrir el calendario. Se añadió una espera entre diálogos en la prueba de interfaz.

Las pruebas móviles y de reglas se prepararon fuera del código distribuido en `C:\workspace\b8prueba`. El comando connectedDebugAndroidTest no disponía de todos los componentes de Gradle en caché. Se ejecutó la instrumentación directamente mediante ADB. No se ha instalado el APK de entrega sobre la aplicación personal.

### Límites pendientes

No se comprobó el envío de correos ni la actualización del nombre con Firebase Authentication de producción. No se hicieron escrituras en Firestore real. Falta probar una interrupción de red real durante el cierre, el cierre forzado del proceso durante una escritura y la convivencia con otras versiones de la aplicación. Android Lint quedó bloqueado por dependencias ausentes en caché y acceso denegado al repositorio de Google.

## Archivos

En `app/src/main/java/com/abencar/benimax/` se crearon **PerfilActivity.java, CentroProgreso.java, ResumenPeriodo.java, Objetivos.java, TipoSerie.java y Navegacion.java**.

Se modificaron en esa carpeta MainActivity.java, MisRutinasActivity.java, BibliotecaActivity.java, MiProgresoActivity.java, CrearRutinaActivity.java, Rutina.java, TarjetaRutina.java, Entrenamiento.java, EntrenamientoActivity.java, RegistroSeries.java, SesionGuardada.java e HistorialActivity.java.

En `app/src/main/res/` se crearon layout/activity_perfil.xml, layout/con_navegacion.xml y color/seccion.xml. Se modificaron layout/activity_entrenamiento.xml, layout/cabecera_progreso.xml, layout/dialogo_objetivos.xml, values/rutinas.xml, values/progreso.xml, xml/backup_rules.xml y xml/data_extraction_rules.xml.

También se actualizó `app/src/main/AndroidManifest.xml`, se añadió `app/src/test/java/com/abencar/benimax/Fase8Test.java`, se actualizó [GUIA_BENIMAX.md](../GUIA_BENIMAX.md) y se creó este informe. No se añadieron dependencias, no se activó Storage ni se modificó la facturación. No se realizaron commits ni push.
