# BeniMax · Informe de la fase 4

**Historial y estadísticas de entrenamiento**

> Informe histórico. Para los permisos integrados, consulta la [verificación de Firestore](VERIFICACION_FIRESTORE.md).
14 de diciembre de 2026 · Android · Java y XML · `com.abencar.benimax`

## Resultado

La implementación local compila. Las 28 pruebas unitarias han pasado y se han realizado 16 comprobaciones automáticas en un móvil con una copia aislada. **Falta activar y verificar la ruta de sesiones en Firestore.** No se han publicado reglas, escrito sesiones en producción ni ejecutado operaciones Git.

La aplicación conserva la rutina como plan y guarda por separado cada ejecución finalizada. Una segunda ejecución de la misma rutina tiene un identificador nuevo. Los resultados guardados conservan los nombres y los valores que se registraron durante ese entrenamiento.

## Cómo usarlo

1. Desde el Dashboard, abre **Entrenar**, elige una rutina y registra una o más series.
2. Pulsa **Finalizar entrenamiento** para revisar el resumen. **Continuar** permite regresar y corregir el entrenamiento antes de cerrarlo.
3. Pulsa **Finalizar** para cerrar la sesión. La app muestra la confirmación de guardado únicamente si el servidor responde correctamente.
4. En **Historial**, pulsa una tarjeta para consultar inicio, fin, duración, volumen, series, peso, repeticiones y RIR. Los ejercicios repetidos conservan su posición.
5. Pulsa **Evolución de cargas y récords** y elige un ejercicio. Se muestra su carga máxima en cada sesión consultada. Usa **Ver entrenamientos anteriores** hasta completar el historial para verificar el máximo personal.

## Qué se cuenta

| Indicador | Criterio |
|---|---|
| Sesión finalizada | Requiere al menos una serie confirmada. Puede quedar parte de la rutina sin ejecutar. Abrir el resumen no crea una sesión. |
| Duración | Tiempo desde la apertura del entrenamiento hasta confirmar el cierre, incluidos los descansos. Los reintentos no suman tiempo. |
| Volumen de carga | Suma de kilos registrados por repeticiones de cada serie. Si el peso es cero, la serie cuenta y aporta cero al volumen. |
| Semana | Desde el lunes a las 00:00 en la zona horaria del móvil hasta el momento de la consulta. Se usa la fecha de finalización. Si faltan sesiones de la semana, se solicita cargar más. |
| Comparación | Diferencia de series y volumen frente a la ejecución anterior con el mismo identificador de rutina. Dos rutinas con el mismo nombre se mantienen separadas. |
| Evolución | Mayor peso utilizado en una serie de cada sesión para el nombre exacto de ejercicio. Agrupa las distintas apariciones del mismo nombre. |
| Récord | Máxima carga positiva del historial completo para ese nombre. No estima la repetición máxima ni equipara ejercicios con nombres distintos. |

**Ejemplo de prueba, sin datos personales.** Dos series de remo de 22,5 kg × 8 y 20 kg × 8 suman 340 kg de volumen. La carga máxima de esa sesión es 22,5 kg. El volumen y la carga máxima responden a preguntas distintas.

## Cómo se guardan los datos

La ruta anterior `usuarios/{uid}/rutinas/{rutinaId}/series/{serieId}` conserva su funcionamiento. La nueva ruta propuesta es `usuarios/{uid}/sesiones/{sesionId}`. El ID del documento es el UUID de la ejecución.

| Campo | Contenido |
|---|---|
| `uid` | Propietario identificado mediante Firebase Authentication. |
| `rutinaId`, `nombreRutina` | Referencia y nombre de la rutina al entrenar. |
| `inicioMs`, `finMs`, `duracionMs` | Inicio según el reloj del dispositivo, fin calculado y duración en milisegundos. La duración utiliza un reloj monotónico. |
| `series` | Lista de series confirmadas con posición, ejercicio, peso, repeticiones y RIR. |

El cierre usa una transacción. Si el documento ya existe con el mismo contenido, el reintento lo reconoce. Si es diferente, se conserva el documento existente y se avisa del conflicto. No se crean sesiones vacías ni se añaden series pendientes. Las series anteriores sin fechas de sesión no se han convertido en entrenamientos ficticios.

El guardado de series y el cierre son operaciones independientes. Si se sale sin completar el cierre, pueden quedar series guardadas sin sesión en el historial. No hay una cola de reintentos tras abandonar la pantalla. Las consultas y las transacciones de historial requieren conexión.

## Verificación realizada

| Prueba | Resultado |
|---|---|
| `.\gradlew.bat assembleDebug --offline` | Compilación correcta. Gradle avisó del uso de API obsoletas. |
| `.\gradlew.bat testDebugUnitTest --offline --rerun-tasks` | 28 pruebas superadas, sin fallos ni errores. Ocho nuevas de sesiones, nueve de entrenamiento, cinco de catálogo, cinco de peso y una de ejemplo. |
| Móvil Android | 16 comprobaciones automáticas correctas con el paquete independiente `com.abencar.benimax.pruebafase4`, sin permiso de Internet. Se retiró y se verificó que la app original seguía instalada. |

Las pruebas del móvil cubrieron el bloqueo por serie pendiente, la confirmación, el doble toque, la denegación, la restauración de la pantalla y la igualdad de los dos envíos de prueba. También cubrieron el acceso desde el Dashboard, el bloqueo de récords parciales, una segunda página simulada, el detalle, la comparación, la selección de ejercicio, la evolución, el historial vacío, la denegación de lectura y el cambio de cuenta.

**Pendiente de verificación real.** La copia sustituyó autenticación y operaciones de red por respuestas controladas. No se comprobó la transacción contra Firestore, la recuperación tras una pérdida real de conexión, la privacidad entre dos cuentas ni el cursor real entre páginas. Las reglas locales aún no autorizan la nueva ruta. Véase la [propuesta de permisos y pruebas](PROPUESTA_SESIONES.md).

## Archivos de esta fase

Rutas relativas a la raíz del proyecto. Las clases Java principales están en `app/src/main/java/com/abencar/benimax/` y las pruebas en `app/src/test/java/com/abencar/benimax/`.

| Nuevos · 9 | Responsabilidad |
|---|---|
| `SesionGuardada.java` | Preparar y validar la sesión, calcular volumen y máximos por ejercicio. |
| `Estadisticas.java` | Semana, comparación entre rutinas ejecutadas y récords. |
| `HistorialSesiones.java` | Consulta por titular y paginación de 20 sesiones. |
| `HistorialActivity.java` | Pantalla de historial, detalle y evolución. |
| `app/src/main/res/layout/activity_historial.xml` | Distribución de la pantalla. |
| `app/src/main/res/values/historial.xml` | Textos de historial y cierre. |
| `SesionGuardadaTest.java` | Ocho pruebas unitarias nuevas. |
| `docs/PROPUESTA_SESIONES.md` | Propuesta de permisos pendiente de autorización. |
| `docs/INFORME_FASE_4.md` | Este informe. |

| Modificados · 8 | Cambio |
|---|---|
| `Entrenamiento.java` | Conserva fechas y fija el primer cierre válido. |
| `EntrenamientoActivity.java` | Controla el cierre, la espera, el reintento y la salida. |
| `RegistroSeries.java` | Añade la transacción de cierre sin cambiar la escritura individual de series. |
| `MainActivity.java` | Abre el historial. |
| `app/src/main/AndroidManifest.xml` | Registra la actividad como interna. |
| `app/src/main/res/layout/activity_main.xml` | Añade el acceso junto a Mi progreso. |
| `app/src/main/res/layout/pantallas_entrenamiento.xml` | Incorpora la salida sin guardar la sesión. |
| `GUIA_BENIMAX.md` | Actualiza la navegación y explica el flujo de sesiones. |

No se añadieron dependencias ni se modificaron el logotipo, la biblioteca, el registro de peso corporal, `firebase.json`, `google-services.json` o `firestore.rules`.
