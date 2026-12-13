package com.abencar.benimax;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.Arrays;

import static org.junit.Assert.*;

public class EntrenamientoTest {
    private final Entrenamiento sesion =
            new Entrenamiento("usuario", "rutina", Arrays.asList("Remo", "Remo"), 100);

    private void preparar() {
        sesion.actual().peso = "22,5";
        sesion.actual().reps = "8";
        sesion.actual().rir = "2";
        assertTrue(sesion.prepararSerie());
    }

    @Test
    public void soloCuentaConfirmacionesSinDuplicar() {
        String clave = sesion.claveSerie();
        preparar();
        assertFalse(sesion.prepararSerie());
        assertFalse(sesion.mover(1));
        assertEquals(0, sesion.realizadas());
        sesion.resolver(false, 500);
        assertEquals(clave, sesion.claveSerie());
        assertEquals("22,5", sesion.actual().peso);
        preparar();
        sesion.resolver(true, 600);
        sesion.resolver(true, 601);
        assertEquals(1, sesion.realizadas());
        assertEquals(180, sesion.volumen(), 0.001);
        assertNotEquals(clave, sesion.claveSerie());
    }

    @Test
    public void retrocederConservaBorradoresYSeriesPorPosicion() {
        assertFalse(sesion.mover(-1));
        preparar();
        sesion.resolver(true, 500);
        sesion.actual().rir = "3";
        assertTrue(sesion.mover(1));
        assertFalse(sesion.mover(1));
        assertEquals(0, sesion.actual().series.size());
        sesion.actual().peso = "45";
        assertTrue(sesion.mover(-1));
        assertEquals("3", sesion.actual().rir);
        assertEquals(2, sesion.actual().series.get(0).rir);
        assertEquals(8, sesion.actual().series.get(0).reps);
        assertTrue(sesion.mover(1));
        assertEquals("45", sesion.actual().peso);
    }

    @Test
    public void configurarRespetaLasSeriesRealizadas() {
        sesion.actual().configurar(1, "10", "8", 0);
        assertEquals(4, sesion.totalSeries());
        sesion.actual().rir = "0";
        assertTrue(sesion.prepararSerie());
        sesion.resolver(true, 1000);
        assertEquals(1, sesion.completados());
        assertFalse(sesion.prepararSerie());
        assertFalse(sesion.descanso.activo());
        sesion.actual().configurar(2, "12", "9", 30);
        preparar();
        sesion.resolver(true, 1500);
        assertThrows(IllegalArgumentException.class, () -> sesion.actual().configurar(1, "", "", 60));
        assertEquals(2, sesion.actual().objetivo);
        assertEquals(260, sesion.volumen(), 0.001);
    }

    @Test
    public void descansoPausaAmpliacionReanudacionYSalto() {
        Entrenamiento.Descanso reloj = sesion.descanso;
        reloj.iniciar(60000, 1000);
        reloj.pausar(11000);
        reloj.ampliar(30000);
        assertEquals(80000, reloj.restante(50000));
        reloj.iniciar(reloj.restante(50000), 50000);
        assertEquals(0, reloj.restante(130001));
        reloj.ampliar(140000);
        assertEquals(30000, reloj.restante(140000));
        reloj.saltar();
        assertEquals(0, reloj.restante(140000));
    }

    @Test
    public void restaurarEstadoConservaProgresoYClave() throws Exception {
        preparar();
        sesion.resolver(true, 500);
        sesion.mover(1);
        preparar();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        new ObjectOutputStream(bytes).writeObject(sesion);
        Entrenamiento copia = (Entrenamiento) new ObjectInputStream(
                new ByteArrayInputStream(bytes.toByteArray())).readObject();
        assertEquals(1, copia.indice);
        assertEquals(sesion.claveSerie(), copia.claveSerie());
        assertEquals(1, copia.realizadas());
        assertEquals(119500, copia.descanso.restante(1000));
    }

    @Test
    public void saltarUnEjercicioNoLoDaPorCompletado() {
        sesion.actual().configurar(2, "", "", 45);
        assertTrue(sesion.mover(1));
        sesion.actual().configurar(1, "", "", 0);
        preparar();
        assertEquals(3, sesion.seriesPendientes());
        assertEquals(2, sesion.ejerciciosPendientes());
        sesion.resolver(true, 200);
        assertEquals(2, sesion.seriesPendientes());
        assertEquals(1, sesion.ejerciciosPendientes());
        assertTrue(sesion.mover(-1));
        preparar();
        sesion.resolver(true, 400);
        assertEquals(1, sesion.seriesPendientes());
        assertEquals(1, sesion.ejerciciosPendientes());
        preparar();
        sesion.resolver(true, 600);
        assertEquals(0, sesion.seriesPendientes());
        assertEquals(0, sesion.ejerciciosPendientes());
        assertEquals(540, sesion.volumen(), 0.001);
    }

    @Test
    public void cambiarObjetivosConservaBorradorYActualizaProgreso() {
        sesion.actual().configurar(1, "25", "10", 60);
        preparar();
        sesion.resolver(true, 1000);
        assertEquals(1, sesion.completados());
        sesion.actual().configurar(4, "30", "12", 30);
        assertEquals(0, sesion.completados());
        assertEquals(6, sesion.seriesPendientes());
        assertEquals("12", sesion.actual().reps);
        sesion.actual().reps = "9";
        sesion.actual().rir = "1";
        sesion.actual().configurar(3, "35", "15", 0);
        assertEquals("9", sesion.actual().reps);
        assertEquals("1", sesion.actual().rir);
        assertEquals(5, sesion.seriesPendientes());
        assertEquals(180, sesion.volumen(), 0.001);
    }

    @Test
    public void saltarDescansoEnPausaEliminaElTiempoAnterior() {
        Entrenamiento.Descanso reloj = sesion.descanso;
        reloj.iniciar(90000, 1000);
        reloj.pausar(6000);
        reloj.saltar();
        assertFalse(reloj.activo());
        assertEquals(0, reloj.restante(7000));
        reloj.iniciar(30000, 10000);
        assertEquals(29000, reloj.restante(11000));
    }

    @Test
    public void entradasInvalidasNoInicianUnaEscritura() {
        for (String peso : Arrays.asList("", ".", "-1", "NaN", "1.2.3")) {
            assertThrows(IllegalArgumentException.class, () -> Entrenamiento.leerPeso(peso));
        }
        sesion.actual().peso = "0";
        sesion.actual().reps = "0";
        sesion.actual().rir = "2";
        assertThrows(IllegalArgumentException.class, sesion::prepararSerie);
        assertNull(sesion.pendiente);
    }
}
