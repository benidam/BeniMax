# BeniMax · Fase 14.1

## Auditoría inicial

La revisión partió del commit `619a351`. Firestore ya mostraba las rutinas descargadas. El entrenamiento ya guardaba el borrador por UID y conservaba las series y el temporizador en un archivo privado. El inicio de una rutina exigía una lectura del servidor y el guardado en el historial dependía de que Firestore respondiera. Un fallo de red al finalizar dejaba el borrador abierto y obligaba al usuario a volver a intentarlo.

## Cambios

- **Rutinas y borradores.** El inicio busca la versión actual y permite usar la última versión confirmada en caché si Firestore no está disponible. Se conservan las comprobaciones de rutina archivada y de versión. Al reabrir el entrenamiento se carga el borrador persistido del UID activo, incluidos ejercicios, series, peso, repeticiones, RIR y descanso.
- **Guardado local.** Al finalizar, BeniMax guarda una copia completa en un archivo atómico antes de liberar el borrador y salir. Si el guardado local falla, el borrador sigue disponible. El historial muestra las sesiones del dispositivo en un apartado propio que permite consultar su contenido.
- **Sincronización.** Android programa el envío cuando hay red, con reintentos espaciados. Las pantallas principales también lo activan al recuperar conexión. Cada sesión conserva su UUID y se envía en una sola transacción con sus series. Si Firestore ya contiene el mismo contenido, se confirma sin escribir otro registro. Si contiene una copia distinta, BeniMax conserva ambos datos y muestra el conflicto. Los rechazos conservan la copia local y los errores de permisos se pueden volver a intentar desde el historial.
- **Privacidad.** La cola usa el almacenamiento privado excluido de las copias automáticas y se separa por UID. Al cerrar sesión, el envío para esa cuenta se detiene y sus datos pendientes quedan disponibles para cuando regrese. El flujo de eliminación borra su cola local. Las reglas existentes de Firestore siguen bloqueando accesos de terceros y escrituras de cuentas que se están eliminando.

## Archivos

| Área | Archivos |
| --- | --- |
| Rutinas y entrenamiento | `RutinasUsuario.java`, `EntrenamientoActivity.java`, `BorradorEntreno.java`, `RegistroSeries.java` |
| Cola y sincronización | `SesionPendiente.java`, `ColaSesiones.java`, `SincronizarSesiones.java`, `SincronizacionSesionesJob.java`, `AndroidManifest.xml` |
| Historial, inicio y avisos | `HistorialActivity.java`, `HistorialSesiones.java`, `MainActivity.java`, `AvisoSincronizacion.java`, los layouts de esas pantallas y los recursos de texto |
| Eliminación de cuentas | `BorradoCuenta.java` |
| Pruebas | `SesionPendienteTest.java`, `Offline141EmuladorTest.java`, `red_prueba_fase14_1.py` |

## Alcance sin conexión

Es necesario haber iniciado sesión antes y haber cargado las rutinas que se quieran utilizar. El historial remoto confirmado, la edición y el archivado de rutinas, el inicio de sesión, la eliminación de cuentas y los servicios externos requieren conexión. Se pueden consultar los entrenamientos guardados en el dispositivo mientras esperan confirmación. Android difiere los trabajos en segundo plano de una aplicación detenida a la fuerza hasta que se vuelve a abrir.

La validación de red en el teléfono interrumpió el acceso al emulador de Firestore mediante un proxy local y usó un cierre forzado del proceso entre las dos partes de la prueba. Auth y Functions locales siguieron disponibles para probar de forma aislada el cambio y el borrado de cuenta. Quedan fuera de esta prueba un reinicio completo del teléfono y la recuperación en segundo plano bajo las políticas de batería de distintos dispositivos.

## Resultados

| Comprobación | Resultado |
| --- | --- |
| `testDebugUnitTest` | 82 aprobadas, incluidas 3 nuevas. Cero fallos y cero omisiones. |
| `assembleDebug` y `assembleDebugAndroidTest` | Ambas compilaciones correctas. |
| `lintDebug` | 0 errores y 188 advertencias. |
| Pruebas unitarias de Functions | 2 aprobadas. |
| Firebase Emulator Suite | 160 comprobaciones de reglas y la integración de eliminación aprobadas. |
| ADB contra Firebase Emulator Suite | Las dos partes de la prueba offline y las dos pruebas de regresión del diálogo de peso pasaron. |

En ADB se cortó la conexión durante el entrenamiento, se recuperaron series y descanso tras cerrar el proceso, se finalizaron dos sesiones sin conexión y se confirmó su sincronización automática al restaurar la red y abrir el historial. Se comprobó que un reenvío idéntico no crea un tercer registro, que un conflicto conserva el documento válido y que el cambio y la eliminación de cuenta respetan el aislamiento de la cola. La prueba de plantilla que solo comprueba el identificador de producción quedó fuera de ADB porque la instalación de prueba usa un identificador distinto.

Para repetir la prueba instrumentada, usa una copia Debug con sufijo `.offline141test`, proyecto `demo-benimax` y HTTP local habilitado solo en esa copia. Inicia los emuladores de Auth, Firestore y Functions en los puertos 19699, 18666 y 19501. Ejecuta `python docs/red_prueba_fase14_1.py` y configura `adb reverse` para 19699, 18668, 18669 y 19501. Ejecuta `Offline141EmuladorTest#prepararReinicio` con `-e offline141 true`, detén el proceso de la copia con `am force-stop` y ejecuta `Offline141EmuladorTest#recuperarYSincronizar` con el mismo argumento.

No se desplegaron cambios ni se modificaron las reglas o los datos de producción.
