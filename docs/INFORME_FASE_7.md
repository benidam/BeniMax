# BeniMax · Fase 7

21 de diciembre de 2026 · Proyecto Firebase `benimax` · Plan Spark

La aplicación está compilada en local. El catálogo sí se actualizó en Firestore. No se cambiaron reglas, facturación, Storage ni sesiones históricas. No se hizo commit ni push.

## Qué puede hacer el usuario

- **Plan semanal** permite asignar una rutina activa a cada día, dejarlo libre o marcar descanso. El plan se repite de lunes a domingo. Antes de entrenar se vuelve a consultar la rutina. La coincidencia entre su identificador y el día local de cierre determina qué día aparece completado. Entrenar el martes la rutina del lunes no marca el lunes.
- **Dashboard** muestra el plan de hoy, el borrador disponible, las sesiones cerradas de la semana y su duración total. Si no hay cierres esta semana, se consulta la última sesión con límite de un documento. La fecha de creación de una rutina no cuenta como actividad.
- **Continuar entrenamiento** recupera identificador, plan, ejercicio, series, entradas, RIR y temporizadores. Se guarda un borrador privado por UID en un archivo local con escritura atómica. Se guarda al salir y tras una breve espera al escribir. Un cierre forzado inmediato puede perder la última pulsación. Si una serie estaba pendiente, se espera a las escrituras locales y se contrasta su contenido antes de resolverla. Se conserva la clave de serie y el cierre usa el mismo identificador de sesión.
- **Reutilizar serie** busca por nombre en las sesiones anteriores, de más reciente a más antigua. Permite elegir una serie y rellenar los campos sin guardarla automáticamente. El historial se lee por páginas de hasta 21 documentos. Buscar un movimiento poco frecuente puede requerir varias consultas.
- **Duplicar rutina** abre una copia editable con sus objetivos. Al guardar se genera un ID nuevo. No se copian entrenamientos.
- **Descansos** admite de 0 a 3600 segundos por ejercicio. El campo opcional `objetivos[].descanso` se omite para el valor predeterminado de 120 segundos. Los ajustes en directo solo cambian la sesión.

El plan y el borrador son locales por cuenta y dispositivo. No se sincronizan entre móviles. Esta decisión evita añadir rutas, permisos y escrituras periódicas en Firebase. Consulta los pasos en [GUIA_BENIMAX.md](../GUIA_BENIMAX.md).

## Catálogo comprobado en producción

Se guardó [antes.json](catalogo-fase7/antes.json) con los 23 documentos originales. En [fichas.json](catalogo-fase7/fichas.json) figuran los datos de las 25 fichas trabajadas. Son archivos de referencia. Reemplazar documentos completos con el segundo archivo podría perder campos preexistentes.

Se completaron 8 fichas conservando nombres, IDs y campos previos. Se añadieron 17 documentos y se mantuvieron intactas las otras 15 fichas. Tras recargar la consola se compararon los 40 documentos con el resultado esperado, sin diferencias. Hay 40 nombres y 40 enlaces distintos. Seis fichas corresponden a abdomen. Se aprovecha la miniatura del vídeo. No se añadieron fotos de sustitución ni datos de músculos secundarios sin verificar.

Cada nombre enlaza con su demostración. La última columna recoge la referencia técnica. Para el remo unilateral se usó la guía general del remo en máquina junto con la demostración específica.

| Operación | Ejercicio y vídeo | Grupo | Referencia |
|---|---|---|---|
| Ampliación | [Pull-over en Polea](https://www.youtube.com/watch?v=Ab9IMRKwu0U) | Espalda | [Guía](https://www.strengthlog.com/straight-arm-lat-pulldown/) |
| Ampliación | [Sentadilla Libre](https://www.youtube.com/watch?v=ULngc-7c-ms) | Cuádriceps | [Guía](https://www.strengthlog.com/squat/) |
| Ampliación | [Aperturas en Polea](https://www.youtube.com/watch?v=GL93bciQbvw) | Pecho | [Guía](https://www.strengthlog.com/standing-cable-chest-fly/) |
| Ampliación | [Pájaros en Máquina](https://www.youtube.com/watch?v=vVGXLguOHS0) | Hombros | [Guía](https://www.strengthlog.com/reverse-machine-fly/) |
| Ampliación | [Press de banca inclinado ( en máquina Smith )](https://www.youtube.com/watch?v=oNsHOGSqzE0) | Pecho | [Guía](https://www.strengthlog.com/smith-machine-incline-bench-press/) |
| Ampliación | [Press Francés](https://www.youtube.com/watch?v=PmZ5E2Om7cY) | Tríceps | [Guía](https://www.strengthlog.com/barbell-lying-triceps-extension/) |
| Ampliación | [Elevaciones Laterales](https://www.youtube.com/watch?v=aVa9ce3SlSA) | Hombros | [Guía](https://www.strengthlog.com/dumbbell-lateral-raise/) |
| Ampliación | [Remo Unilateral en Máquina](https://www.youtube.com/watch?v=FWIZhkoxjoI) | Espalda | [Guía](https://www.strengthlog.com/seated-machine-row/) |
| Alta | [Plancha Frontal](https://www.youtube.com/watch?v=3JCAPP4vfds) | Abdomen | [Guía](https://www.strengthlog.com/plank/) |
| Alta | [Plancha Lateral](https://www.youtube.com/watch?v=NiWUOTKOfAs) | Abdomen | [Guía](https://www.strengthlog.com/side-plank/) |
| Alta | [Dead Bug](https://www.youtube.com/watch?v=bxn9FBrt4-A) | Abdomen | [Guía](https://www.strengthlog.com/dead-bugs/) |
| Alta | [Bird Dog](https://www.youtube.com/watch?v=ZdAHe9_HeEw) | Abdomen | [Guía](https://www.health.harvard.edu/exercise-and-fitness/bird-dog-exercise-for-your-core-how-to-do-it-safely) |
| Alta | [Crunch Abdominal](https://www.youtube.com/watch?v=OHct2T7U5Yo) | Abdomen | [Guía](https://www.strengthlog.com/crunch/) |
| Alta | [Press Pallof en Polea](https://www.youtube.com/watch?v=aVxy0AkVoiM) | Abdomen | [Guía](https://www.strengthlog.com/pallof-press/) |
| Alta | [Hip Thrust con Barra](https://www.youtube.com/watch?v=b1nsBZm9sU8) | Glúteos | [Guía](https://www.strengthlog.com/hip-thrust/) |
| Alta | [Puente de Glúteos](https://www.youtube.com/watch?v=ptEzYltWC6I) | Glúteos | [Guía](https://www.strengthlog.com/glute-bridge/) |
| Alta | [Abducción de Cadera en Máquina](https://www.youtube.com/watch?v=2vCRMi-lgJ4) | Glúteos | [Guía](https://www.strengthlog.com/hip-abduction-machine/) |
| Alta | [Aducción de Cadera en Máquina](https://www.youtube.com/watch?v=1pvpUNigsZk) | Aductores | [Guía](https://www.strengthlog.com/hip-adduction-machine/) |
| Alta | [Zancada Inversa con Mancuernas](https://www.youtube.com/watch?v=RZKXLMxPF_I) | Cuádriceps | [Guía](https://www.strengthlog.com/reverse-dumbbell-lunge/) |
| Alta | [Curl Femoral Sentado](https://www.youtube.com/watch?v=kU6YEyUzPcA) | Isquiotibiales | [Guía](https://www.strengthlog.com/seated-leg-curl/) |
| Alta | [Elevación de Talones Sentado](https://www.youtube.com/watch?v=-ClDK8lLPas) | Gemelos | [Guía](https://www.strengthlog.com/seated-calf-raise/) |
| Alta | [Flexiones de Brazos](https://www.youtube.com/watch?v=WDIpL0pjun0) | Pecho | [Guía](https://www.strengthlog.com/push-up/) |
| Alta | [Face Pull con Cuerda](https://www.youtube.com/watch?v=BwFDZGcM0Hc) | Hombros | [Guía](https://www.strengthlog.com/face-pull/) |
| Alta | [Curl Inclinado con Mancuernas](https://www.youtube.com/watch?v=eSADGjh6Wf8) | Bíceps | [Guía](https://www.strengthlog.com/incline-dumbbell-curl/) |
| Alta | [Fondos en Paralelas](https://www.youtube.com/watch?v=OgjaUueRiII) | Tríceps | [Guía](https://www.strengthlog.com/bar-dip/) |

## Verificación

Se ejecutó `.\gradlew.bat assembleDebug test assembleDebugAndroidTest --offline`. Resultado final **BUILD SUCCESSFUL**. APK en `app/build/outputs/apk/debug/app-debug.apk`.

| Entorno | Resultado |
|---|---|
| JUnit local | 50 pruebas, 0 errores, 0 fallos, 0 omitidas. Catálogo 11, entrenamiento 9, fase 7 6, peso 5, rutinas 10, sesiones 8 y prueba de ejemplo 1. |
| Fase 7 con datos en memoria | Límites de semana, cierre a medianoche e ID correcto, recuperación del reloj y de la clave de serie, última sesión del ejercicio, copia independiente y descansos personalizados y por defecto. |
| Móvil Android 15, aplicación de prueba independiente | 25 de 25 miniaturas reales de 480 × 360 cargadas y 25 de 25 vídeos alcanzaron el estado de reproducción del IFrame. Se comprobó el inicio de la reproducción, no la visualización íntegra. Los 15 enlaces anteriores no se repitieron en esta fase. |
| Entrenamiento simulado en el móvil | Tras las 25 demostraciones se conservaron las series de 25 kg × 8, las entradas de 27 kg × 9 con RIR 2 y los estados de descanso activo o pausado. |
| Cierre forzado y reapertura de la copia | Mismo ID, ejercicio 25 de 25, 25 series, 27 kg, 9 repeticiones, RIR 2 y descanso ya vencido. Otro UID simulado no recuperó el borrador. Se retiró la copia y se comprobó que la app habitual seguía instalada. |
| Firestore real | Lectura, ampliación y verificación del catálogo. No se hicieron escrituras de prueba sobre cuentas personales. |

### Pendiente de verificación con cuentas de prueba

1. Crear y duplicar una rutina con descansos diferentes. Confirmar desde otra sesión que los objetivos se guardan y que la copia no hereda historial.
2. Asignarla a hoy, iniciarla desde el calendario y cortar la conexión al guardar una serie. Cerrar y recuperar la aplicación, reconectar y comprobar una sola serie y un solo cierre en el servidor.
3. Verificar el día completado, el total semanal, la última sesión y la reutilización en el siguiente entrenamiento. Comprobar el aislamiento con dos cuentas reales.
4. Ejecutar la suite instrumentada en un entorno de prueba. Se compiló su APK. Las pruebas del móvil usaron una copia aislada con datos simulados y acceso real a YouTube.

## Archivos de la fase

En `app/src/main/java/com/abencar/benimax/` se crearon `PlanActivity.java`, `Semana.java` y `BorradorEntreno.java`. Se modificaron `MainActivity.java`, `EntrenamientoActivity.java`, `Entrenamiento.java`, `RegistroSeries.java`, `HistorialSesiones.java`, `SesionGuardada.java`, `Rutina.java`, `CrearRutinaActivity.java`, `MisRutinasActivity.java` y `TarjetaRutina.java`.

En `app/src/main/` se actualizó `AndroidManifest.xml`. En `res/` se crearon `layout/activity_plan.xml` y `values/fase7.xml`. Se modificaron `layout/activity_main.xml`, `layout/activity_entrenamiento.xml`, `layout/pantallas_entrenamiento.xml` y `values/rutinas.xml`.

Se añadió `app/src/test/java/com/abencar/benimax/Fase7Test.java`, se actualizó `GUIA_BENIMAX.md` y se añadieron este informe y los dos JSON de `docs/catalogo-fase7/`. Sin dependencias nuevas.
