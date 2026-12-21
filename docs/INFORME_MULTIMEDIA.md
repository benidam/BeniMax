# BeniMax · Multimedia en biblioteca y entrenamiento

21 de diciembre de 2026 · Android 15 · Java y XML

## Resultado

Los 15 vídeos iniciaron la reproducción integrada en la copia de prueba del móvil. Los 15 enlaces de miniatura devolvieron imágenes que Android decodificó a 480 × 360. Ninguno exigió salida a YouTube ni devolvió el error 153 durante la prueba. La disponibilidad futura depende del vídeo, de YouTube y del entorno de reproducción.

| Ejercicio y enlace probado | Miniatura | Reproducción iniciada | Descanso conservado |
|---|---|---|---|
| [Curl Femoral Tumbado](https://www.youtube.com/watch?v=9xbBr5Ytl8c) | Sí | Sí | Activo |
| [Dominadas](https://www.youtube.com/watch?v=nO8pU3aujio) | Sí | Sí | Pausado |
| [Jalón al Pecho](https://www.youtube.com/watch?v=qPzIRmtxK24) | Sí | Sí | Activo |
| [Extensiones de Cuádriceps](https://www.youtube.com/watch?v=OMy3yMefd1g) | Sí | Sí | Pausado |
| [Curl Martillo](https://www.youtube.com/watch?v=C3F8SFpwckc) | Sí | Sí | Activo |
| [Press Militar con Mancuernas](https://www.youtube.com/watch?v=bmy7tIopNt4) | Sí | Sí | Pausado |
| [Sentadilla Búlgara](https://www.youtube.com/watch?v=SkNsa3eBwLA) | Sí | Sí | Activo |
| [Press de Banca Plano](https://www.youtube.com/watch?v=CayG6UYqL8g) | Sí | Sí | Pausado |
| [Extensión de Tríceps en Polea](https://www.youtube.com/watch?v=mcae9hNQn50) | Sí | Sí | Activo |
| [Prensa Inclinada](https://www.youtube.com/watch?v=KdT2g0iSdG0) | Sí | Sí | Pausado |
| [Peso Muerto Rumano](https://www.youtube.com/watch?v=SOYfVYuZ_vQ) | Sí | Sí | Activo |
| [Curl de Bíceps con Barra](https://www.youtube.com/watch?v=s4at2zXX9Dk) | Sí | Sí | Pausado |
| [Elevación de Talones de Pie](https://www.youtube.com/watch?v=VArtkSV3eN0) | Sí | Sí | Activo |
| [Press Inclinado con Mancuernas](https://www.youtube.com/watch?v=o_jrAnrSkUc) | Sí | Sí | Pausado |
| [Remo con Barra](https://www.youtube.com/watch?v=CDpMyeaBT64) | Sí | Sí | Activo |

## Funcionamiento

La biblioteca prioriza la foto propia y usa la miniatura del ID de YouTube validado si falta la foto o falla su carga. Si tampoco hay miniatura, conserva la mancuerna. La caché en memoria de 8 MiB se comparte entre pantallas durante el proceso de la app. Cada fila conserva título, grupo, equipo y favorito. La ficha destaca el nombre y la portada, permite tocarla o usar el botón de demostración y deja la acción de añadir a rutina al final.

Se mantiene el reproductor Android para vídeos propios. El diálogo de YouTube se abre bajo demanda, con controles oficiales y sin descargar archivos de vídeo. El HTML mínimo necesario para IFrame se incluye como recurso XML. WebView usa loadDataWithBaseURL con el nombre de paquete en HTTPS como origen y Referer. «Abrir en YouTube» aparece si el reproductor indica error o no se inicializa en 25 segundos. El tiempo agotado también puede deberse a la conexión.

Entrenamiento consulta el catálogo una vez al crear la pantalla. Las rutinas guardan nombres. La asociación exige un nombre idéntico y único. Ante ambigüedad se evita elegir una variante equivocada. La respuesta del catálogo solo actualiza la portada y el botón. El diálogo se abre tras guardar el borrador en memoria. El descanso activo sigue contando y el que estaba en pausa permanece pausado.

## Verificación y límites

- Compilación local de la aplicación con gradlew.bat assembleDebug --offline y de las pruebas con gradlew.bat test assembleDebugAndroidTest --offline. Ambas finalizaron con BUILD SUCCESSFUL. Pasaron 44 pruebas Java, incluidas 11 del catálogo. La compilación de AndroidTest no equivale a ejecutar su batería.
- Se instaló temporalmente com.abencar.benimax.multitest21. Los enlaces y nombres proceden de los JSON recuperados de la fase 6. Se omitieron la autenticación y las escrituras. No se consultó Firestore en vivo. La copia se retiró y se comprobó que com.abencar.benimax seguía instalada sin sustituirla.
- La prueba de cada vídeo observó el estado 1 de IFrame, no solo el evento de inicialización. No se reprodujeron íntegramente. Se comprobó una tarjeta y su ficha con imagen real y, desde la ficha, pausa, silencio, avance a 6 s, retroceso a 1 s, reanudación y desactivación del silencio mediante la API. No se midió la salida acústica.
- En cada cierre se comprobó con datos simulados una serie de 25 kg y 8 repeticiones, un borrador de 27 kg, 9 repeticiones y RIR 2, el índice y el tiempo de descanso con tolerancia de 100 ms. No se guardaron sesiones reales.
- En una página de prueba local se verificó la entrada y salida de pantalla completa de WebView y se simuló el error 101. El botón externo pasó de oculto a visible. No se pulsó el control de pantalla completa del propio YouTube ni se encontró un vídeo real bloqueado.
- No se activó Firebase Storage ni se probaron archivos propios remotos. No se cambiaron reglas, facturación, historial ni documentos. No hubo commit ni push.

## Archivos

En app/src/main/java/com/abencar/benimax se adaptaron BibliotecaActivity.java, EjercicioCatalogo.java, ImagenesEjercicio.java, VideoEjercicio.java y EntrenamientoActivity.java. Se creó ReproductorYoutube.java.

En app/src/main/res se actualizaron layout/item_biblioteca.xml, layout/ficha_ejercicio.xml, layout/activity_entrenamiento.xml y values/biblioteca.xml. Se añadieron drawable/ic_reproducir.xml, layout/video_youtube.xml y values/youtube.xml. Se amplió EjercicioCatalogoTest.java.

La carpeta inicial correspondía a la versión anterior a la fase 6. Se recuperaron selectivamente de la copia guardada los componentes anteriores de biblioteca, favoritos, Storage y selección de rutinas. También se recuperaron FavoritosEjercicios.java, CrearRutinaActivity.java, MisRutinasActivity.java, Rutina.java, RutinaTest.java, activity_biblioteca.xml, video_ejercicio.xml, ic_favorito.xml, ic_favorito_vacio.xml, app/build.gradle, gradle/libs.versions.toml, docs/GUIA_BIBLIOTECA.md, docs/INFORME_FASE_6.md y los tres archivos de docs/catalogo-20261214. La copia de Git permanece intacta. La mejora de YouTube no añade dependencias.

## Documentación oficial

- [Identificación del cliente en WebView](https://developers.google.com/youtube/terms/required-minimum-functionality)
- [Estados, controles y errores de IFrame Player API](https://developers.google.com/youtube/iframe_api_reference)
