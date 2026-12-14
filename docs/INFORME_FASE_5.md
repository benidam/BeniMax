# BeniMax · Fase 5 · Gestión de rutinas

> Informe histórico. Para los permisos integrados y las pruebas posteriores, consulta la [verificación de Firestore](VERIFICACION_FIRESTORE.md).

**14 de diciembre de 2026** · Aplicación compilada y navegación comprobada en un móvil con datos simulados. **Pendiente de validar los permisos y las escrituras reales de Firestore.**

[Reglas completas propuestas](firestore.fase5.propuesta.rules) · [Guía del proyecto](../GUIA_BENIMAX.md)

## 1. Cómo usarlo

| Acceso desde el inicio | Qué permite |
|---|---|
| **Mis rutinas** | Ver las activas. Tocar una tarjeta muestra el plan. El menú de tres puntos permite editar o archivar. |
| **Rutinas archivadas**, dentro de Mis rutinas | Consultar las archivadas y restaurarlas. Una vez restauradas vuelven a la lista activa. |
| **Entrenar** y **Elegir rutina** | Ver solo las activas, consultar el total de ejercicios y series y revisar cada objetivo. **Iniciar entrenamiento** comprueba con el servidor que la rutina sigue activa y coincide con la vista previa. |
| **Crear rutina** | Escribir un nombre, añadir ejercicios del catálogo y ajustar los objetivos con el mismo editor que se usa para modificar una rutina. |

El Dashboard cuenta las rutinas activas. Solo indica cuál se creó en último lugar si sus fechas permiten identificarla de forma inequívoca.

### Editar una rutina

1. Abre **Mis rutinas**, toca los tres puntos de una tarjeta y elige **Editar rutina**.
2. Cambia el nombre o pulsa **Añadir ejercicio**. El catálogo se utiliza únicamente para leer.
3. Toca un ejercicio para establecer entre 1 y 99 series. Las repeticiones son opcionales. Si las indicas, deben ser un entero positivo de hasta cinco cifras.
4. Abre los tres puntos del ejercicio para subirlo, bajarlo o quitarlo del plan. Cada aparición conserva sus propios objetivos aunque tenga el mismo nombre que otra.
5. Pulsa **Guardar cambios**. La aplicación vuelve al gestor tras la confirmación. Si falla la escritura, conserva el borrador en el editor. Salir sin guardar descarta las modificaciones.

### Archivar y recuperar

Archivar pide confirmación. La única modificación es asignar `true` a `archivada`. Restaurar escribe `false` en ese mismo campo. No se elimina el documento ni se toca su subcolección de series. El ID, la fecha de creación y el contenido del plan se conservan.

## 2. Cómo se protegen los datos

La ruta sigue siendo `usuarios/{uid}/rutinas/{rutinaId}`. El UID de la ruta procede de la cuenta autenticada.

| Campo | Tratamiento |
|---|---|
| `nombre` | Se puede editar. El editor rechaza nombres vacíos o de solo espacios. |
| `ejercicios` | Conserva la lista de nombres en orden, compatible con la versión anterior. |
| `objetivos` | Lista opcional, con un mapa por ejercicio en la misma posición. Cada mapa guarda `series` y, si se indicó, `repeticiones` como enteros. Las dos listas se construyen juntas a partir de los pasos del borrador. |
| `archivada` | Se inicializa a `false` en las nuevas rutinas. Si falta, la rutina sigue activa. Se filtra en Java después de leer la colección. |
| `fecha` | Se establece con la hora del servidor al crear la rutina. La edición y el archivado la conservan. |

Las rutinas antiguas sin objetivos mantienen las tres series que utilizaba el entrenamiento y dejan en blanco las repeticiones. Abrirlas no escribe nada. El primer guardado del plan incorpora los objetivos. Si los datos tienen un formato incompatible o las listas no coinciden, se muestra un aviso y se evita sobrescribir una versión parcial.

**Si hay dos dispositivos**, la transacción vuelve a leer la rutina antes de escribir. Si ha cambiado su nombre, orden, contenido, objetivos o estado de archivo, rechaza la edición desactualizada. Hay que volver a abrir la rutina para trabajar con el plan actual.

**Sin conexión**, el gestor puede mostrar la copia local con un aviso. Editar, archivar y restaurar requieren una transacción confirmada por el servidor. Iniciar un entrenamiento nuevo también requiere conexión para validar el plan en ese instante. Se usa una consulta por ID con el permiso existente de listado. Esta decisión evita iniciar un plan archivado desde la caché. Crear mantiene la escritura habitual con `add()` y espera la confirmación.

**Historial y estadísticas.** El entrenamiento recibe su propia copia de los ejercicios y los objetivos. Los ajustes del directo se mantienen al recrear la pantalla. Las sesiones cerradas conservan el nombre y los valores registrados por la fase 4. La edición mantiene el ID de rutina utilizado en las comparaciones. Si el plan cambia mucho, conviene interpretar la comparación de volumen teniendo en cuenta que los ejercicios pueden ser distintos.

## 3. Permisos de Firestore

[Ver el bloque completo de reglas de la fase 5](firestore.fase5.propuesta.rules). Es una propuesta independiente. La configuración local sigue apuntando a `firestore.rules`. No se consultaron ni publicaron reglas desplegadas. La versión de partida es la [propuesta de la fase 4](firestore.fase4.propuesta.rules). La [propuesta de peso corporal](PROPUESTA_PESOS.md) sigue separada.

| Operación | Alcance de la propuesta |
|---|---|
| Catálogo, `get` y `list` | Se conserva la lectura para cuentas autenticadas. |
| Rutinas, `list` y `create` | Se conserva el acceso del titular de la ruta. La regla de alta previa sigue sin validar el contenido del documento. |
| Rutinas, `get` | Nuevo permiso para el titular. Permite la lectura individual de la transacción. |
| Rutinas, `update` del plan | Solo el titular y sobre una rutina activa. Admite cambios en `nombre`, `ejercicios` y `objetivos`. Exige nombre con contenido, lista de ejercicios no vacía y objetivos con la misma longitud. |
| Rutinas, `update` de archivo | Solo el titular. Únicamente permite cambiar `archivada` a un booleano. Para editar una archivada se restaura antes. |
| Rutinas, campos protegidos | La lista de campos permitidos impide añadir, cambiar o quitar `uid`, `fecha` u otros campos protegidos al actualizar. La propiedad viene determinada por el UID de la ruta. |
| Series | Se conserva la creación por el titular. |
| Sesiones | Se conservan la lectura individual, la consulta de hasta 21 documentos y la creación validada de la fase 4, siempre para el titular. |
| Borrado físico | Ningún permiso de borrado. |

Las reglas verifican los campos y las longitudes de las listas. Firestore no permite declarar un tipo genérico para cada elemento de una lista arbitraria. Java valida cada paso al leerlo. Las reglas anteriores de creación de series y sesiones permiten que un entrenamiento en curso se cierre aunque el plan se haya archivado. El bloqueo de nuevos inicios ocurre en la aplicación.

## 4. Pruebas efectuadas

- **Compilación**. `./gradlew assembleDebug --offline` y `assembleDebugAndroidTest --offline` finalizaron correctamente con el lanzador de Windows.
- **Pruebas locales**. `test --rerun-tasks --offline` ejecutó 36 pruebas, incluidas 8 nuevas de rutinas. Cero fallos, errores u omisiones.
- **Móvil físico**. Cinco pruebas instrumentadas correctas en una copia temporal independiente. Se adaptó la comprobación original al nombre del paquete de prueba y se ejecutaron cuatro recorridos de interfaz. Se utilizaron autenticación, catálogo y almacenamiento simulados en memoria. Se comprobó que los dos APK de prueba carecían del permiso de Internet. Se retiraron los dos paquetes temporales y se verificó que el paquete original seguía instalado.
- **Revisión local**. Se compararon los archivos con sus huellas iniciales. Se comprobó que las reglas heredadas seguían presentes, que no se concedía borrado y que los XML eran válidos.
- **Análisis adicional**. `lintDebug --offline` no pudo resolver `androidx.datastore:datastore-preferences-jvm:1.1.7` en la caché. El análisis de Lint sigue pendiente.

| Caso solicitado | Resultado y alcance |
|---|---|
| 1. Crear | En el móvil se creó una rutina con un ejercicio simulado. |
| 2. Consultar | El móvil mostró el nombre, las series y el detalle sin iniciar un entrenamiento. |
| 3. Renombrar | El nuevo nombre sustituyó al anterior al volver al gestor simulado. |
| 4. Añadir | Se seleccionó un ejercicio del catálogo de prueba. |
| 5. Quitar | Se retiró un ejercicio del borrador. El gestor carece de escrituras sobre el catálogo. |
| 6. Reordenar | Se comprobó el nuevo orden en el móvil. Una prueba unitaria cubrió nombres repetidos. |
| 7. Modificar objetivos | Cinco series y doce repeticiones pasaron de la edición al entrenamiento en el móvil. |
| 8. Guardar y recuperar | Se volvió a consultar el plan en memoria y se comprobó la conversión a documento y su lectura en Java. |
| 9. Archivar | Se probaron la cancelación y la confirmación en el móvil. |
| 10. Ocultar en Entrenar | La rutina desapareció del selector. Otra prueba simuló un archivado externo con el resumen ya abierto y se bloqueó el inicio. |
| 11. Restaurar | La rutina reapareció en las activas y en Entrenar. |
| 12. Preservar el historial | Una prueba local comprobó nombre, ejercicio, peso, repeticiones, RIR, volumen semanal y carga máxima tras editar y archivar. |
| 13. Compatibilidad | En el móvil y en Java se leyó una rutina sin `archivada` ni `objetivos`. |

### Pendiente antes de activar la integración

No se ejecutaron operaciones contra el proyecto de Firebase ni pruebas de reglas en el emulador. La compilación de Android no valida las reglas. Con los permisos del archivo local actual se denegarían las transacciones de edición, archivado y restauración.

1. Comparar la propuesta con las reglas realmente desplegadas y revisar cualquier permiso existente que no figure en la copia local.
2. En un emulador o entorno de pruebas autorizado, comprobar con dos cuentas que solo A puede leer y actualizar la rutina de A. Repetir con B y sin autenticar. Probar también el rechazo de cambios en UID y fecha, borrado físico, archivo no booleano, modificación simultánea de archivo y contenido, edición de archivadas y listas de longitudes distintas.
3. Comprobar la persistencia tras cerrar y abrir la app. Editar simultáneamente desde dos dispositivos y cortar la conexión al guardar. Verificar que se conserva el último plan confirmado.
4. Comparar las series, las sesiones y las estadísticas reales antes y después de editar, archivar y restaurar. Verificar que el catálogo queda intacto.

## 5. Archivos de esta fase

### Creados

- `app/src/main/java/com/abencar/benimax/Rutina.java` — Modelo, objetivos y conversión a entrenamiento.
- `app/src/main/java/com/abencar/benimax/RutinasUsuario.java` — Lecturas y transacciones de rutinas.
- `app/src/main/java/com/abencar/benimax/TarjetaRutina.java` — Tarjeta y menú reutilizables.
- `app/src/main/res/drawable/ic_opciones.xml` — Icono de tres puntos.
- `app/src/main/res/values/rutinas.xml` — Textos y estilo de diálogos.
- `app/src/test/java/com/abencar/benimax/RutinaTest.java` — Ocho pruebas locales.
- `docs/firestore.fase5.propuesta.rules` — Reglas completas pendientes de revisión.
- `docs/INFORME_FASE_5.md` — Este informe.

### Modificados

- `app/src/main/java/com/abencar/benimax/MainActivity.java` — Accesos y resumen de activas.
- `app/src/main/java/com/abencar/benimax/MisRutinasActivity.java` — Gestor, archivo y selector.
- `app/src/main/java/com/abencar/benimax/CrearRutinaActivity.java` — Editor compartido.
- `app/src/main/java/com/abencar/benimax/EntrenamientoActivity.java` — Inicio con los objetivos del plan.
- `app/src/main/res/layout/activity_crear_rutina.xml` — Formulario y ayuda.
- `app/src/main/res/layout/activity_mis_rutinas.xml` — Cabecera y acceso a archivadas.
- `app/src/main/res/layout/dialogo_objetivos.xml` — Identificadores para aprovechar el diálogo en el editor.
- `app/src/main/res/layout/item_rutina.xml` — Menú opcional oculto en el historial y en el selector.
- `app/src/main/res/values/strings.xml` — Textos del gestor y del resumen.
- `GUIA_BENIMAX.md` — Navegación, datos y permisos.

No se añadieron dependencias. Se mantuvieron intactos el catálogo multimedia, el registro de peso corporal, la estructura de sesiones y los archivos de configuración de Firebase. No se ejecutaron operaciones Git.

## Referencias técnicas

- [Restricción de campos modificables y validación de tipos](https://firebase.google.com/docs/firestore/security/rules-fields)
- [Transacciones y pérdida de conexión](https://firebase.google.com/docs/firestore/manage-data/transactions)
- [Operaciones de lectura y escritura por ruta](https://firebase.google.com/docs/firestore/security/rules-structure)
