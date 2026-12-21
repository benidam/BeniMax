package com.abencar.benimax;

import java.net.URI;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Solo el nombre es obligatorio. Los campos ausentes o de otro tipo se ignoran.
final class EjercicioCatalogo {
    final String id, nombre, grupo, musculos, equipo, ejecucion;
    final String secundarios, descripcion, consejos, errores;
    final String imagen, youtube, video;
    private final String busqueda;

    EjercicioCatalogo(String id, Map<String, Object> datos, String bucket) {
        this.id = id;
        nombre = texto(datos.get("nombre"));
        grupo = texto(datos.get("grupoMuscular"));
        musculos = lista(datos.get("musculos"), ", ");
        secundarios = lista(datos.get("musculosSecundarios"), ", ");
        equipo = texto(datos.get("equipamiento"));
        descripcion = texto(datos.get("descripcion"));
        String pasos = lista(datos.get("instrucciones"), "\n");
        ejecucion = pasos.isEmpty() ? texto(datos.get("ejecucion")) : pasos;
        consejos = lista(datos.get("consejos"), "\n");
        errores = lista(datos.get("erroresHabituales"), "\n");
        imagen = recurso(datos, "imagen", bucket);
        youtube = enlaceYoutube(texto(datos.get("youtubeUrl")));
        video = recurso(datos, "video", bucket);
        busqueda = normalizar(nombre + " " + grupo + " " + musculos + " " + secundarios + " " + equipo);
    }

    private static String texto(Object valor) {
        return valor instanceof String ? ((String) valor).trim() : "";
    }

    private static String lista(Object valor, String separador) {
        if (!(valor instanceof List)) return texto(valor);
        StringBuilder nombres = new StringBuilder();
        for (Object elemento : (List<?>) valor) {
            String nombre = texto(elemento);
            if (nombre.isEmpty()) continue;
            if (nombres.length() > 0) nombres.append(separador);
            nombres.append(nombre);
        }
        return nombres.toString();
    }

    static String normalizar(String texto) {
        return Normalizer.normalize(texto.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "");
    }

    boolean coincide(String consultaNormalizada, String filtroGrupo, String filtroEquipo) {
        return busqueda.contains(consultaNormalizada)
                && (filtroGrupo.isEmpty() || grupo.equalsIgnoreCase(filtroGrupo))
                && (filtroEquipo.isEmpty() || equipo.equalsIgnoreCase(filtroEquipo));
    }

    // Se reconstruye el enlace solo con el ID del vídeo, sin parámetros de seguimiento.
    private static final Pattern YOUTUBE = Pattern.compile(
            "^https://(?:(?:www\\.|m\\.)?youtube\\.com/(?:watch\\?(?:[^#]*&)?v=|shorts/|embed/)"
                    + "|youtu\\.be/)([a-zA-Z0-9_-]{11})(?:[?&#].*)?$");

    private static String enlaceYoutube(String url) {
        try {
            URI.create(url);
        } catch (IllegalArgumentException error) {
            return "";
        }
        Matcher video = YOUTUBE.matcher(url);
        return video.matches() ? "https://www.youtube.com/watch?v=" + video.group(1) : "";
    }

    String idYoutube() {
        return youtube.isEmpty() ? "" : youtube.substring(youtube.indexOf('=') + 1);
    }

    String miniatura() {
        return youtube.isEmpty() ? "" : "https://i.ytimg.com/vi/" + idYoutube() + "/hqdefault.jpg";
    }

    boolean tieneVideo() {
        return !video.isEmpty() || !youtube.isEmpty();
    }

    // Conservar las URL antiguas. Las referencias nuevas pertenecen al ejercicio y al bucket de la app.
    private String recurso(Map<String, Object> datos, String tipo, String bucket) {
        if (bucket == null || bucket.isEmpty()) return "";
        String ruta = texto(datos.get(tipo + "StoragePath"));
        String raiz = "gs://" + bucket + "/";
        if (ruta.startsWith(raiz)) ruta = ruta.substring(raiz.length());
        String carpeta = "catalogo_ejercicios/" + id + "/";
        if (ruta.startsWith(carpeta) && ruta.substring(carpeta.length()).matches("[a-zA-Z0-9_-][a-zA-Z0-9_.-]*")) {
            return raiz + ruta;
        }
        return enlaceStorage(texto(datos.get(tipo + "Url")), bucket);
    }

    // Solo se admiten URL de descarga del almacenamiento de este proyecto.
    private static String enlaceStorage(String url, String bucket) {
        if (url.isEmpty() || bucket == null || bucket.isEmpty()) return "";
        try {
            URI uri = URI.create(url);
            String inicio = "/v0/b/" + bucket + "/o/";
            if ("https".equals(uri.getScheme())
                    && "firebasestorage.googleapis.com".equals(uri.getRawAuthority())
                    && uri.getRawPath().startsWith(inicio) && uri.getRawPath().length() > inicio.length()
                    && uri.getRawQuery() != null && uri.getRawQuery().matches("(?:.*&)?alt=media(?:&.*)?")) {
                return url;
            }
        } catch (IllegalArgumentException ignorado) {
            // Si el enlace está incompleto el ejercicio sigue disponible.
        }
        return "";
    }
}
