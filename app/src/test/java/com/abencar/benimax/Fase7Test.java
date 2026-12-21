package com.abencar.benimax;

import org.junit.Test;
import java.util.Calendar;
import static org.junit.Assert.*;

public class Fase7Test {
    @Test public void cuentaLaRutinaCorrectaEnElDiaDeCierre() {
        Semana semana = new Semana(System.currentTimeMillis());
        Rutina r = new Rutina("u", "r", false);
        r.anadirEjercicio("Remo");
        Entrenamiento e = r.iniciar(0);
        e.actual().peso = "40";
        e.actual().reps = "10";
        e.actual().rir = "2";
        e.prepararSerie();
        e.resolver(true, 1000);
        e.cerrar(3000);
        java.util.Map<String, Object> datos = SesionGuardada.documento(e, "A");
        datos.put("inicioMs", semana.limites[1] - 3000);
        datos.put("finMs", semana.limites[1]);
        java.util.List<SesionGuardada> sesiones = java.util.Collections.singletonList(
                new SesionGuardada(e.id, "u", datos));
        assertFalse(semana.completada(sesiones, 0, "r"));
        assertTrue(semana.completada(sesiones, 1, "r"));
        assertFalse(semana.completada(sesiones, 1, "otra"));
    }

    @Test public void domingoPerteneceALaSemanaQueEmpiezaElLunes() {
        Calendar c = Calendar.getInstance();
        c.set(2026, Calendar.DECEMBER, 27, 23, 59);
        Semana semana = new Semana(c.getTimeInMillis());
        assertEquals(6, semana.hoy);
        c.setTimeInMillis(semana.limites[0]);
        assertEquals(Calendar.MONDAY, c.get(Calendar.DAY_OF_WEEK));
        assertEquals(21, c.get(Calendar.DAY_OF_MONTH));
        assertEquals(0, c.get(Calendar.HOUR_OF_DAY));
        assertEquals(0, new Semana(semana.limites[7]).hoy);
    }

    @Test public void borradorMantieneSerieIdYDescansoTrasReinicio() throws Exception {
        Rutina r = new Rutina("propietario", "rutina", false);
        r.anadirEjercicio("Remo");
        Entrenamiento e = r.iniciar(10000);
        e.actual().peso = "40"; e.actual().reps = "12"; e.actual().rir = "2";
        e.prepararSerie();
        e.resolver(true, 11000);
        e.guardarReloj(12000, 200000);
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        new java.io.ObjectOutputStream(bytes).writeObject(e);
        Entrenamiento copia = (Entrenamiento) new java.io.ObjectInputStream(
                new java.io.ByteArrayInputStream(bytes.toByteArray())).readObject();
        copia.ajustarReloj(500, 205000);
        assertEquals(e.claveSerie(), copia.claveSerie());
        assertEquals(1, copia.realizadas());
        assertEquals("propietario", copia.plan.uid);
        assertEquals(114000, copia.descanso.restante(500));
        assertEquals(7000, 500 - copia.inicio);
    }

    @Test public void soloSeUsaLaSesionMasRecienteDelMovimiento() {
        Rutina r = new Rutina("u", "r", false);
        r.anadirEjercicio("Remo");
        java.util.List<SesionGuardada> historial = new java.util.ArrayList<>();
        for (String kg : new String[]{"40","30"}) {
            Entrenamiento e = r.iniciar(0);
            e.actual().peso = kg; e.actual().reps = "10"; e.actual().rir = "2";
            e.prepararSerie(); e.resolver(true, 1000); e.cerrar(3000);
            historial.add(new SesionGuardada(e.id, "u", SesionGuardada.documento(e, "A")));
        }
        assertEquals(1, SesionGuardada.anteriores(historial, "Remo", "").size());
        assertEquals(40, SesionGuardada.anteriores(historial, "Remo", "").get(0).peso, 0);
        assertEquals(30, SesionGuardada.anteriores(historial, "Remo", historial.get(0).id).get(0).peso, 0);
        assertTrue(SesionGuardada.anteriores(historial, "Jalón", "").isEmpty());
    }

    @Test public void duplicarNoComparteIdNiLista() {
        Rutina original = new Rutina("u", "r", false);
        original.anadirEjercicio("Remo");
        Rutina copia = original.duplicar();
        assertNull(copia.id);
        assertEquals(1, copia.pasos.size());
        copia.pasos.clear();
        assertEquals(1, original.pasos.size());
    }

    @Test public void descansoPersonalizadoSeConservaSinCambiarLaRutinaEnDirecto() {
        Rutina r = new Rutina("u", "r", false);
        r.pasos.add(new Rutina.Paso("Remo", 3, "10", 75));
        r.pasos.add(new Rutina.Paso("Remo", 2, "8", 0));
        r.anadirEjercicio("Curl");
        Rutina copia = Rutina.leer("u", "otro", r.duplicar().datosPlan());
        Entrenamiento e = copia.iniciar(1);
        assertEquals(75, e.actual().segundos);
        assertEquals(0, e.ejercicios.get(1).segundos);
        assertEquals(120, e.ejercicios.get(2).segundos);
        e.actual().configurar(3, "", "10", 30);
        assertEquals(75, copia.pasos.get(0).descanso);
    }
}
