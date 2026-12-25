package com.abencar.benimax;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import static org.junit.Assert.*;

public class SesionPendienteTest {
    private SesionPendiente sesion() {
        Entrenamiento entrenamiento = new Entrenamiento("a", "rutina", Collections.singletonList("Press"), 100);
        Entrenamiento.Ejercicio ejercicio = entrenamiento.actual();
        ejercicio.peso = "42,5";
        ejercicio.reps = "10";
        ejercicio.rir = "2";
        assertTrue(entrenamiento.prepararSerie());
        entrenamiento.resolver(true, 400);
        assertTrue(entrenamiento.cerrar(900));
        SesionPendiente pendiente = new SesionPendiente(entrenamiento, "Torso");
        ejercicio.series.clear();
        return pendiente;
    }

    @Test public void preservaElUidIdYDatosAlReabrirLaCola() throws Exception {
        SesionPendiente local = sesion();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream salida = new ObjectOutputStream(bytes)) { salida.writeObject(local); }
        try (ObjectInputStream entrada = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            SesionPendiente reabierta = (SesionPendiente) entrada.readObject();
            assertTrue(reabierta.pertenece("a", local.id));
            assertFalse(reabierta.pertenece("b", local.id));
            assertFalse(reabierta.pertenece("a", "otro-entrenamiento"));
            SesionGuardada.Serie serie = reabierta.detalle().series.get(0);
            assertEquals(42.5, serie.peso, 0);
            assertEquals(10, serie.reps);
            assertEquals(2, serie.rir);
            assertEquals(800, reabierta.detalle().duracion);
        }
    }

    @Test public void unaConfirmacionRepetidaNoNecesitaUnaNuevaEscritura() {
        SesionPendiente local = sesion();
        assertEquals(SesionPendiente.Estado.PENDIENTE, local.comparar(null));
        assertNull(local.comparar(new HashMap<>(local.datos)));
        assertEquals(local.id, local.conEstado(SesionPendiente.Estado.PERMISO).id);
    }

    @Test public void conservaLaCopiaLocalCuandoElDocumentoYaTieneDatosDiferentes() {
        SesionPendiente local = sesion();
        Map<String, Object> otro = new HashMap<>(local.datos);
        otro.put("nombreRutina", "Otro entrenamiento");
        assertEquals(SesionPendiente.Estado.CONFLICTO, local.comparar(otro));
        assertEquals("Torso", local.detalle().nombre);
    }
}
