# BeniMax · Guía de administración de la biblioteca

## Alta de un ejercicio

1. Una persona autorizada revisa que el ejercicio no exista ya y que pueda utilizarse el material. Usa la consola de Firebase con un perfil administrativo autorizado. La app solo lee el catálogo.
2. En `catalogo_ejercicios`, crea un documento con ID estable y un `nombre` de tipo texto. Utiliza nombres inequívocos. Los favoritos identifican el documento por ID y las rutinas guardan el nombre tal como se añadió.
3. Completa únicamente los datos contrastados. Usa la misma ortografía que los demás ejercicios en grupos y equipamiento para evitar opciones de filtro redundantes. Si falta información, omite ese campo.
4. Si hay archivos propios, súbelos al bucket configurado en la app dentro de `catalogo_ejercicios/{ejercicioId}/`. Sustituye el marcador por el ID exacto del documento. Usa nombres simples sin espacios ni acentos, por ejemplo `foto.webp` y `demo.mp4`. No crees más subcarpetas.
5. Introduce las rutas en el documento. Comprueba en una cuenta de prueba que la foto, el vídeo y el enlace alternativo se corresponden con la variante concreta del ejercicio. Si no puedes confirmarlo, deja el campo sin rellenar.

No hace falta migrar el catálogo anterior. No guardes ficheros binarios, credenciales ni datos de usuarios en los documentos de ejercicios.

## Campos que entiende la app

| Campo | Formato y uso |
|---|---|
| `nombre` | Único obligatorio. Texto con contenido. Los documentos sin nombre válido se omiten en la interfaz. |
| `grupoMuscular`, `equipamiento` | Un texto por campo. Solo aparecen filtros para valores presentes. |
| `musculos`, `musculosSecundarios` | Texto o lista de textos. El primero conserva su significado anterior de músculos implicados. |
| `descripcion` | Texto breve. |
| `instrucciones`, `consejos`, `erroresHabituales` | Texto o lista de textos en orden. Cada elemento de una lista aparece en su propia línea. |
| `ejecucion` | Texto anterior, visible si no hay instrucciones válidas. |
| `imagenStoragePath`, `videoStoragePath` | Ruta relativa según el paso 4, incluido el nombre de archivo, o la misma ruta con prefijo `gs://` y el bucket del proyecto. |
| `imagenUrl`, `videoUrl` | Alternativa compatible con URL HTTPS de descarga de Firebase Storage del mismo proyecto, con `alt=media`. Tiene prioridad una ruta válida. |
| `youtubeUrl` | Enlace HTTPS a un vídeo concreto de YouTube. Se aceptan enlaces de reproducción, Shorts, embed y youtu.be. |

Para las fotos, usa WebP o JPEG optimizado de hasta 2 MiB. La tarjeta recorta de forma centrada y la ficha ajusta la imagen completa. Si la carga falla, permanece la mancuerna. Para el vídeo, usa MP4 H.264 compatible con Android y optimizado para reproducción progresiva. Comprueba en Storage que el vídeo pueda obtener una URL de descarga. Evita publicar URL con token fuera del catálogo. Quien tenga el enlace puede compartirlo.

La aplicación valida el formato y el dominio del enlace de YouTube. Una persona debe verificar la disponibilidad, la calidad de la demostración y los derechos de uso. La biblioteca muestra los recuentos de referencias válidas en el catálogo completo recibido del servidor cuando hay recursos. El recuento no comprueba que todos los archivos se puedan abrir.

## Permisos pendientes de revisión

- **Firestore.** El fragmento `firestore.favoritos.propuesta.rules` va dentro del bloque de documentos junto al catálogo y usa la función existente `esTitular(uid)`. La app escucha la lista del UID actual. Para marcar crea un documento cuyo ID es el del ejercicio, con solo `fecha` de servidor. Para desmarcar elimina esa marca. No se conceden permisos sobre el documento del ejercicio. No se necesita un índice compuesto.
- **Storage.** El fragmento `storage.biblioteca.propuesta.rules` va dentro del bloque del bucket. Propone lectura individual con autenticación en la carpeta del catálogo. No concede listado ni escritura. Revisar antes otras reglas que coincidan con esas rutas. No sustituir las reglas completas por estos fragmentos.
- **Prueba antes de publicar.** Usar cuentas de prueba A y B. Comprobar el alta desde A, la reaparición de la marca en otro dispositivo con A, su ausencia con B y la retirada desde A. Verificar el funcionamiento sin sesión, sin red y con recursos no disponibles. Conservar los permisos originales de las demás colecciones.

El permiso de favoritos se publicó en Firestore de `benimax` el 14 de diciembre de 2026. El fragmento de Storage sigue pendiente. La opción A mantiene YouTube sin activar la facturación de Storage.
