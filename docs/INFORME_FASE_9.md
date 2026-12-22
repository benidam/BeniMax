# BeniMax — Informe de fase 9

Fecha: 22 de diciembre de 2026.

## 1. Desarrollo

Se conserva Java, XML, Firebase Authentication y Cloud Firestore, sin nuevas dependencias, sin cambios de logotipo ni facturación.

| Bloque | Cambios |
|---|---|
| Peso | Registro directo en Perfil, último peso y fecha, validación de coma/punto, actualización al regresar a Perfil y Progreso. Se reutilizan RegistroPeso e HistorialPeso. Las diferencias de cada registro se muestran cuando se conoce el anterior. |
| Progreso | Indicadores reutilizables, series efectivas, comparaciones entre periodos, distribución muscular con barras, evolución de carga con repeticiones, calendario con plan actual y días completados. |
| Resumen | Tarjetas de duración, ejercicios, series, calentamientos y volumen. Marcas comparadas con sesiones anteriores y nombre del movimiento real en el historial. |
| Rutinas | Explorar rutinas con nueve familias, búsqueda, fichas por día, objetivos de series/reps/tiempo y descansos, miniaturas y enlace a la ficha del catálogo. La copia pasa por CrearRutinaActivity y puede asignarse al planificador. |
| Sustitución | Alternativas del grupo muscular confirmado; orden por equipamiento. El usuario elige el tipo de registro y decide si también modifica la rutina. Se conservan las series previas. Los borradores antiguos sin el nombre individual no se sustituyen después de registrar series para proteger los datos. |
| Calentamiento | Indicador opcional en cada serie, incluido en la sesión; no suma a objetivos efectivos, volumen, récords ni distribución muscular. |
| Notas | Una nota por ejercicio y UID en preferencias privadas locales, edición y eliminación con confirmación. Sin sincronización entre dispositivos. |
| Catálogo | 20 fichas nuevas publicadas con enlaces reales; se verificaron los 60 identificadores en la consola y se conservaron los 40 anteriores. El JSON contiene el respaldo de las incorporaciones. |

## 2. Firestore

Se inspeccionó la consola del proyecto **benimax** y se verificó el plan Spark. Las reglas locales estaban desfasadas respecto a las publicadas. Se conservó su copia previa y se sincronizó el archivo local con el contenido equivalente de las reglas desplegadas (diferencias de formato). No hizo falta realizar otro despliegue. Los tipos de registro y el indicador de calentamiento son compatibles con listas de objetivos y series existentes. Las reglas validan propietario, restricciones de escritura a nivel de sesión y límites de consulta, pero no validan exhaustivamente cada mapa interno de una lista; se preservaron las condiciones publicadas.

No se publicaron reglas nuevas, no se cambió la facturación ni se habilitó Storage. No se escribieron datos personales reales. Sí se añadieron 20 documentos nuevos al catálogo mediante la consola de administración del proyecto benimax. Las notas no requieren nuevas reglas.

## 3. Archivos

**Nuevos Java:** TarjetasMetricas.java, ProgramasRutinas.java, ExplorarRutinasActivity.java, NotasEjercicio.java.

**Java modificados:** PerfilActivity.java, HistorialPeso.java, MiProgresoActivity.java, CentroProgreso.java, Entrenamiento.java, EntrenamientoActivity.java, SesionGuardada.java, ResumenPeriodo.java, Estadisticas.java, HistorialActivity.java, MisRutinasActivity.java, BibliotecaActivity.java, TarjetaRutina.java.

**Layouts nuevos:** tarjeta_metrica.xml, activity_explorar_rutinas.xml.

**Layouts modificados:** activity_perfil.xml, activity_entrenamiento.xml, pantallas_entrenamiento.xml, cabecera_progreso.xml, item_peso.xml, activity_mis_rutinas.xml, item_rutina.xml.

**Otros:** AndroidManifest.xml, firestore.rules, app/src/test/java/com/abencar/benimax/Fase9Test.java, GUIA_BENIMAX.md, docs/firestore.antes-fase9.rules, docs/firestore.publicadas-fase9.rules, docs/catalogo-fase9-candidatos.json, docs/pruebas_seguridad_fase9.py, docs/resultado_seguridad_fase9.txt, docs/resultado_multimedia_fase9.txt, docs/Fase9MovilTest.java (prueba de la copia aislada), docs/resultado_movil_fase9.txt e informe.

## 4. Pruebas

- Compilación offline: `assembleDebug test assembleDebugAndroidTest`, BUILD SUCCESSFUL.
- Pruebas unitarias: 64 aprobadas, sin errores ni fallos; cuatro nuevas verifican coma/punto, calentamientos, sustitución y copias de plantillas.
- Seguridad: 75 comprobaciones en el emulador Firestore `demo-benimax`, 29 operaciones permitidas y 46 denegadas correctamente. Dos identidades y anónimo. Catálogo inmutable, favoritos, pesos, rutinas, pausas, privacidad, límites de consultas, copia de sesiones y reintentos.
- Móvil Android con copia independiente y Auth/Firestore emulados: 2 pruebas instrumentadas aprobadas. Registro de 72,5 kg desde Perfil y 73.25 kg desde Progreso, lectura de 73,25 al reabrir Perfil; prueba de navegación, pausa, sesión interrumpida y reintento sin duplicación, objetivos y nueve programas visibles. Los datos se generaron únicamente para la prueba local, no son mediciones del propietario.
- Prueba adicional en Android con los 60 documentos copiados al emulador: 1/1 aprobada después de corregir la transición entre los diálogos de sustitución. Se seleccionó una plantilla Full Body, se guardó una rutina independiente y se releyeron sus cinco ejercicios y descanso, se registró un calentamiento (cero efectivas), se guardó una nota privada y se sustituyó Sentadilla Libre por Sentadilla Goblet preservando el nombre de la serie anterior. También se comprobó la vista de comparación en Progreso. Los intentos iniciales detectaron problemas de interacción de Espresso con el desplazamiento del editor y el diálogo de sustitución; el último pasó. Las copias de prueba se retiraron del móvil y se conservaron los datos de la app original.
- Multimedia real en Android, copia independiente sin conexión a Firebase: 20/20 miniaturas descargadas (480×360), 20/20 vídeos con estado de reproducción del reproductor integrado, 20/20 cierres conservando el estado de prueba del entrenamiento; ningún error de reproducción durante la comprobación. Se verificaron los enlaces por movimiento antes de añadirlos. En Firestore se comprobó la incorporación de los 20 documentos y la presencia de los 40 identificadores anteriores (60 únicos).
- No se ha comprobado el registro real de la cuenta personal en producción. La causa confirmada en código era la falta de registro directo y de actualización del perfil al regresar; un posible error previo específico de la cuenta no puede diagnosticarse sin observarlo.
- Las pruebas visuales instrumentadas se basaron en comprobaciones de vistas, no en una revisión manual de todas las pantallas.

## 5. Limitaciones

Las notas siguen en el dispositivo. Las plantillas se añaden día por día y solo si el catálogo contiene todos sus ejercicios. Los descansos y duración de plantillas son orientativos. No se reconstruyen calendarios pasados a partir de la planificación actual. Se mantiene la navegación inferior y no se rediseñan las pantallas ya funcionales de manera radical. Pendiente comprobar la escritura de rutinas y de pesos desde una cuenta de prueba real de producción, además de la sustitución permanente, la eliminación de notas y la revisión visual manual en tamaños de pantalla diferentes. Se probaron las operaciones de creación y sustitución local con el catálogo definitivo en Firestore emulado. No se realizaron operaciones personales reales.

No se han realizado commits ni push.