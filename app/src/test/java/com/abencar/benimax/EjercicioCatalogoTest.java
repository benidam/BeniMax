package com.abencar.benimax;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.*;

public class EjercicioCatalogoTest {
    private static final String BUCKET = "prueba.firebasestorage.app";
    private static final String BASE = "https://firebasestorage.googleapis.com/v0/b/" + BUCKET + "/o/";
    private final Map<String, Object> datos = new HashMap<>();

    private EjercicioCatalogo leer() {
        return new EjercicioCatalogo("ejercicio", datos, BUCKET);
    }

    @Test
    public void soloNombreEsSuficiente() {
        datos.put("nombre", "  Press de banca  ");
        EjercicioCatalogo e = leer();
        assertEquals("Press de banca", e.nombre);
        assertTrue(e.coincide("banca", "", ""));
        assertFalse(e.coincide("", "Pecho", ""));
        assertTrue(e.grupo.isEmpty() && e.musculos.isEmpty() && e.equipo.isEmpty());
        assertTrue(e.ejecucion.isEmpty() && e.imagen.isEmpty() && e.video.isEmpty() && e.youtube.isEmpty());
    }

    @Test
    public void ignoraCamposIncompletosODeOtroTipo() {
        assertTrue(leer().nombre.isEmpty());
        datos.put("nombre", "   ");
        assertTrue(leer().nombre.isEmpty());
        datos.put("nombre", 3);
        datos.put("equipamiento", true);
        datos.put("ejecucion", Arrays.asList(3));
        datos.put("musculos", Arrays.asList(null, " ", "Dorsal", 1, "Bíceps"));
        EjercicioCatalogo e = leer();
        assertTrue(e.nombre.isEmpty() && e.equipo.isEmpty() && e.ejecucion.isEmpty());
        assertEquals("Dorsal, Bíceps", e.musculos);
    }

    @Test
    public void buscaSinTildesYCombinaLosDosFiltros() {
        datos.put("nombre", "Extensión de rodilla");
        datos.put("grupoMuscular", "Pierna");
        datos.put("musculos", "Cuádriceps");
        datos.put("equipamiento", "Máquina");
        EjercicioCatalogo e = leer();
        assertTrue(e.coincide(EjercicioCatalogo.normalizar(" EXTENSION "), "pierna", "Máquina"));
        assertTrue(e.coincide("cuadriceps", "", ""));
        assertTrue(e.coincide("maquina", "", "Máquina"));
        assertFalse(e.coincide("extension", "Brazo", "Máquina"));
        assertFalse(e.coincide("extension", "Pierna", "Barra"));
        assertFalse(e.coincide("remo", "", ""));
    }

    @Test
    public void permiteDosFuentesYConservaLaUrlDeDescarga() {
        String video = BASE + "videos%2Funo.mp4?alt=media&token=ejemplo";
        String imagen = BASE + "fotos%2Funo.webp?alt=media";
        datos.put("imagenUrl", imagen);
        datos.put("videoUrl", video);
        datos.put("youtubeUrl", "https://youtu.be/abcd1234_Z-?si=prueba");
        EjercicioCatalogo e = leer();
        assertEquals(video, e.video);
        assertEquals(imagen, e.imagen);
        assertEquals("https://www.youtube.com/watch?v=abcd1234_Z-", e.youtube);
        datos.put("youtubeUrl", e.youtube);
        assertEquals(e.youtube, leer().youtube);
        datos.put("youtubeUrl", "https://www.youtube.com/shorts/abcd1234_Z-");
        assertEquals(e.youtube, leer().youtube);
    }

    @Test
    public void descartaEnlacesInvalidosOSinDestinoDeVideo() {
        for (String url : Arrays.asList("file:///archivo", "http://youtu.be/abcd1234_Z-",
                "https://youtube.com.ejemplo.org/watch?v=abcd1234_Z-", "https://youtu.be/corto",
                "https://www.youtube.com/watch?list=lista", "sin enlace")) {
            datos.put("youtubeUrl", url);
            assertTrue(leer().youtube.isEmpty());
        }
        for (String url : Arrays.asList(BASE, BASE + "video.mp4", BASE + "sin espacio?alt=media",
                BASE.replace(BUCKET, "otro") + "uno.mp4?alt=media", "https://ejemplo.org/uno.mp4")) {
            datos.put("videoUrl", url);
            datos.put("imagenUrl", url);
            assertTrue(leer().video.isEmpty() && leer().imagen.isEmpty());
        }
    }
}
