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
    final String imagen, youtube, video;
    private final String busqueda;

    EjercicioCatalogo(String id, Map<String, Object> datos, String bucket) {
        this.id = id;
        nombre = texto(datos.get("nombre"));
        grupo = texto(datos.get("grupoMuscular"));
        musculos = leerMusculos(datos.get("musculos"));
        equipo = texto(datos.get("equipamiento"));
        ejecucion = texto(datos.get("ejecucion"));
        imagen = enlaceStorage(texto(datos.get("imagenUrl")), bucket);
        youtube = enlaceYoutube(texto(datos.get("youtubeUrl")));
        video = enlaceStorage(texto(datos.get("videoUrl")), bucket);
        busqueda = normalizar(nombre + " " + grupo + " " + musculos + " " + equipo);
    }

    private static String texto(Object valor) {
        return valor instanceof String ? ((String) valor).trim() : "";
    }

    private static String leerMusculos(Object valor) {
        if (!(valor instanceof List)) return texto(valor);
        StringBuilder nombres = new StringBuilder();
        for (Object elemento : (List<?>) valor) {
            String nombre = texto(elemento);
            if (nombre.isEmpty()) continue;
            if (nombres.length() > 0) nombres.append(", ");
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
        Matcher video = YOUTUBE.matcher(url);
        return video.matches() ? "https://www.youtube.com/watch?v=" + video.group(1) : "";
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
