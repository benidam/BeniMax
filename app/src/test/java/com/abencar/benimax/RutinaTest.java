package com.abencar.benimax;

import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

public class RutinaTest {
    private Map<String, Object> antigua() {
        Map<String, Object> datos = new HashMap<>();
        datos.put("nombre", "Torso");
        datos.put("ejercicios", Arrays.asList("Remo", "Press"));
        datos.put("fecha", 123L);
        datos.put("uid", "a");
        return datos;
    }

    private Rutina leer(Map<String, Object> datos) {
        return Rutina.leer("a", "r", datos);
    }

    @Test
    public void desdeBibliotecaConservaObjetivosYNoModificaElOriginal() {
        Rutina original = leer(antigua());
        original.pasos.set(0, new Rutina.Paso("Remo", 5, "12"));
        Rutina copia = original.borrador();
        copia.anadirEjercicio("Remo");
        assertEquals(2, original.pasos.size());
        assertEquals(3, copia.pasos.get(2).series);
        copia.pasos.set(2, new Rutina.Paso("Remo", 4, "9"));
        Rutina guardada = leer(copia.datosPlan());
        assertEquals(5, guardada.pasos.get(0).series);
        assertEquals("12", guardada.pasos.get(0).repeticiones);
        assertEquals(4, guardada.pasos.get(2).series);
        assertEquals("9", guardada.pasos.get(2).repeticiones);
    }

    @Test
    public void desdeBibliotecaSoloAnadeNombresValidosEnRutinasActivas() {
        Rutina nueva = new Rutina("a", null, false);
        nueva.anadirEjercicio(null);
        nueva.anadirEjercicio("  ");
        nueva.anadirEjercicio(" Remo ");
        assertEquals(1, nueva.pasos.size());
        assertEquals("Remo", nueva.pasos.get(0).nombre);
        Rutina archivada = new Rutina("a", "r", true);
        archivada.anadirEjercicio("Remo");
        assertTrue(archivada.pasos.isEmpty());
    }

    @Test
    public void antiguaSinArchivadaNiObjetivosSigueActivaSinMigracion() {
        Map<String, Object> datos = antigua();
        Rutina rutina = leer(datos);
        assertTrue(rutina.sePuedeEntrenar());
        assertEquals(6, rutina.totalSeries());
        assertEquals("", rutina.iniciar(0).actual().reps);
        assertEquals(antigua(), datos);
    }

    @Test
    public void crearYVolverALeerConservaNombresYObjetivos() {
        Rutina nueva = new Rutina("a", null, false);
        nueva.nombre = "Pierna";
        nueva.pasos.add(new Rutina.Paso("Sentadilla", 4, "8"));
        nueva.pasos.add(new Rutina.Paso("Prensa", 2, ""));
        assertFalse(nueva.sePuedeEntrenar());
        Map<String, Object> datos = nueva.datosPlan();
        assertEquals(Arrays.asList("Sentadilla", "Prensa"), datos.get("ejercicios"));
        Rutina leida = leer(datos);
        assertEquals("Pierna", leida.nombre);
        assertEquals(6, leida.totalSeries());
        assertEquals("8", leida.iniciar(0).actual().reps);
        assertEquals("", leida.pasos.get(1).repeticiones);
        assertEquals(datos, leida.datosPlan());
    }

    @Test
    public void editarEnBorradorYGuardarSoloElPlan() {
        Map<String, Object> doc = antigua();
        Rutina original = leer(doc);
        Rutina cambios = original.borrador();
        cambios.nombre = "Espalda";
        cambios.pasos.add(new Rutina.Paso("Curl", 4, "12"));
        cambios.pasos.remove(1);
        cambios.mover(1, -1);
        assertTrue(original.mismaVersion(leer(doc)));
        assertEquals("Press", original.pasos.get(1).nombre);
        assertEquals(3, cambios.datosPlan().size());
        doc.putAll(cambios.datosPlan());
        assertEquals("a", doc.get("uid"));
        assertEquals(123L, doc.get("fecha"));
        assertFalse(doc.containsKey("archivada"));
        assertEquals("Espalda", leer(doc).nombre);
        assertEquals(Arrays.asList("Curl", "Remo"), doc.get("ejercicios"));
        assertTrue(cambios.mismaVersion(leer(doc)));
        assertFalse(original.mismaVersion(leer(doc)));
    }

    @Test
    public void repeticionesDelMismoEjercicioSeMuevenConSusSeries() {
        Rutina rutina = leer(antigua());
        rutina.pasos.set(1, new Rutina.Paso("Remo", 5, "12"));
        rutina.mover(0, 1);
        rutina.mover(0, -1);
        rutina.mover(1, 1);
        Entrenamiento directo = leer(rutina.datosPlan()).iniciar(0);
        assertEquals(8, directo.totalSeries());
        assertEquals(5, directo.actual().objetivo);
        assertEquals("12", directo.actual().reps);
        assertTrue(directo.mover(1));
        assertEquals(3, directo.actual().objetivo);
        assertEquals("", directo.actual().reps);
    }

    @Test
    public void archivarInvalidaLaVistaPreviaYRestaurarMantieneElPlan() {
        Map<String, Object> datos = antigua();
        Rutina vista = leer(datos);
        datos.put("archivada", true);
        Rutina archivada = leer(datos);
        assertTrue(archivada.archivada);
        assertFalse(vista.mismaVersion(archivada));
        assertFalse(archivada.sePuedeEntrenar());
        assertThrows(IllegalStateException.class, () -> archivada.iniciar(0));
        datos.put("archivada", false);
        assertTrue(vista.mismaVersion(leer(datos)));
        assertTrue(leer(datos).sePuedeEntrenar());
    }

    @Test
    public void vistaPreviaDetectaCambiosDeObjetivosPropietarioOIdentificador() {
        Rutina vista = leer(antigua());
        Rutina cambio = vista.borrador();
        cambio.pasos.set(0, new Rutina.Paso("Remo", 3, "9"));
        assertFalse(vista.mismaVersion(cambio));
        assertFalse(vista.mismaVersion(Rutina.leer("b", "r", antigua())));
        assertFalse(vista.mismaVersion(Rutina.leer("a", "otra", antigua())));
        assertFalse(vista.mismaVersion(null));
    }

    @Test
    public void erroresDeFormatoNoGeneranUnPlanParcial() {
        assertThrows(IllegalArgumentException.class, () -> new Rutina.Paso("Remo", 100, "8"));
        assertThrows(IllegalArgumentException.class, () -> new Rutina.Paso("Remo", 0, ""));
        assertThrows(IllegalArgumentException.class, () -> new Rutina.Paso("Remo", 1, "0"));
        assertThrows(IllegalArgumentException.class, () -> new Rutina.Paso("Remo", 1, "-2"));
        Map<String, Object> doc = antigua();
        doc.put("objetivos", Collections.emptyList());
        assertThrows(IllegalArgumentException.class, () -> leer(doc));
        doc.put("objetivos", Arrays.asList("error", "error"));
        assertThrows(IllegalArgumentException.class, () -> leer(doc));
        doc.remove("objetivos");
        doc.put("ejercicios", Arrays.asList("Remo", null));
        assertThrows(IllegalArgumentException.class, () -> leer(doc));
        doc.put("ejercicios", Collections.emptyList());
        assertFalse(leer(doc).sePuedeEntrenar());
    }

    @Test
    public void editarYArchivarNoAlteraElDirectoNiLaSesionNiLasEstadisticas() {
        Map<String, Object> datos = antigua();
        Rutina plan = leer(datos);
        Entrenamiento directo = plan.iniciar(0);
        directo.actual().peso = "35";
        directo.actual().reps = "10";
        directo.actual().rir = "2";
        assertTrue(directo.prepararSerie());
        directo.resolver(true, 100);
        assertTrue(directo.cerrar(500));
        Map<String, Object> documento = SesionGuardada.documento(directo, plan.nombre);
        Rutina cambios = plan.borrador();
        cambios.nombre = "Pecho";
        cambios.pasos.remove(0);
        datos.putAll(cambios.datosPlan());
        datos.put("archivada", true);
        assertFalse(leer(datos).sePuedeEntrenar());
        assertEquals("Remo", directo.actual().nombre);
        SesionGuardada historial = new SesionGuardada(directo.id, "a", documento);
        assertEquals("Torso", historial.nombre);
        assertEquals("Remo", historial.series.get(0).ejercicio);
        assertEquals(35, historial.series.get(0).peso, 0);
        assertEquals(10, historial.series.get(0).reps);
        assertEquals(2, historial.series.get(0).rir);
        Calendar ahora = Calendar.getInstance();
        ahora.setTimeInMillis(historial.fin);
        List<SesionGuardada> sesiones = Collections.singletonList(historial);
        Estadisticas semana = Estadisticas.semana(sesiones, false, ahora);
        assertEquals(1, semana.sesiones);
        assertEquals(350, semana.volumen, 0);
        assertSame(historial, Estadisticas.maxima(sesiones, "Remo", false));
    }
}
