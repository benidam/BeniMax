package com.abencar.benimax;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class Fase8Test {
    private Rutina rutina() {
        Rutina r = new Rutina("A", "prueba", false);
        r.nombre = "Mixta";
        r.pasos.add(new Rutina.Paso("Remo", 1, "10", 75));
        r.pasos.add(new Rutina.Paso("Flexiones", 1, "8", 0, TipoSerie.LIBRE));
        r.pasos.add(new Rutina.Paso("Plancha", 1, "45", 60, TipoSerie.TIEMPO));
        return r;
    }

    private Entrenamiento completar() {
        Entrenamiento e = rutina().iniciar(0);
        e.actual().peso = "22,5";
        e.actual().rir = "2";
        for (int i = 0; i < 3; i++) {
            if (i == 1) e.actual().rir = "1";
            assertTrue(e.prepararSerie());
            e.resolver(true, 1000L * i);
            e.mover(1);
        }
        e.cerrar(90000);
        return e;
    }

    private SesionGuardada leer(Entrenamiento e) {
        return new SesionGuardada(e.id, e.uid, SesionGuardada.documento(e, "Mixta"));
    }

    @Test public void duracionNoGuardaRepeticiones() {
        Entrenamiento e = completar();
        Map<String, Object> datos = new HashMap<>();
        e.actual().series.get(0).escribir(datos);
        assertEquals(45L, datos.get("segundos"));
        assertFalse(datos.containsKey("reps"));
        assertFalse(datos.containsKey("peso"));
        assertFalse(datos.containsKey("rir"));
        assertEquals(45, leer(e).series.get(2).segundos);
    }

    @Test public void soloLaCargaSumaVolumen() {
        Entrenamiento e = completar();
        SesionGuardada s = leer(e);
        assertEquals(225, e.volumen(), 0);
        assertEquals(225, s.volumen, 0);
        assertEquals(1, s.cargas.size());
        assertEquals(8, s.series.get(1).reps);
        assertEquals(0, s.series.get(2).reps);
    }

    @Test public void planConservaModosAlDuplicar() {
        Rutina antes = rutina();
        Rutina despues = Rutina.leer("A","otra",antes.duplicar().datosPlan());
        for (int i = 0; i < 3; i++) assertEquals(i, despues.pasos.get(i).tipo);
        assertEquals(75, despues.pasos.get(0).descanso);
        assertFalse(despues.pasos.get(0).objetivo().containsKey("tipo"));
        assertEquals(45L, despues.pasos.get(2).objetivo().get("segundos"));
        assertFalse(despues.pasos.get(2).objetivo().containsKey("repeticiones"));
    }

    @Test public void planchaNuevaTieneRelojYDescansoPersonal() {
        Rutina r = rutina();
        r.anadirEjercicio("Plancha Frontal", 57);
        assertEquals(TipoSerie.TIEMPO, r.pasos.get(3).tipo);
        assertEquals(57, r.pasos.get(3).descanso);
    }

    @Test public void noSeMezclanUnidadesAlReutilizar() {
        List<SesionGuardada> h = Collections.singletonList(leer(completar()));
        assertTrue(SesionGuardada.anteriores(h, "Plancha", "", TipoSerie.CARGA).isEmpty());
        assertEquals(1, SesionGuardada.anteriores(h, "Plancha", "", TipoSerie.TIEMPO).size());
    }

    @Test public void sesionesDistintasMismoDiaYDuplicado() {
        SesionGuardada s = leer(completar());
        SesionGuardada otra = leer(completar());
        Map<String, String> grupos = new HashMap<>();
        grupos.put("Plancha", "Abdomen");
        grupos.put("Remo", "Espalda");
        ResumenPeriodo resumen = new ResumenPeriodo(Arrays.asList(s,s,otra),grupos,0,otra.fin);
        assertEquals(2, resumen.sesiones.size());
        assertEquals(1, resumen.dias.size());
        assertEquals(180000, resumen.duracion);
        assertEquals(450, resumen.volumen,0);
        assertEquals(Integer.valueOf(2),resumen.grupos.get("Abdomen"));
        assertEquals(Integer.valueOf(2),resumen.grupos.get("Sin clasificar"));
        assertEquals(22.5,resumen.marcas.get("Remo"),0);
    }

    @Test public void intervaloIncluyeHoyYSeisDiasPrevios() {
        Calendar c = Calendar.getInstance();
        c.set(2026,Calendar.MARCH,30,18,30);
        long ahora = c.getTimeInMillis();
        c.setTimeInMillis(ResumenPeriodo.desde(ahora,7));
        assertEquals(24,c.get(Calendar.DAY_OF_MONTH));
        assertEquals(0,c.get(Calendar.HOUR_OF_DAY));
        assertEquals(0,ResumenPeriodo.desde(ahora,0));
    }

    @Test public void relojDeTrabajoSeRecuperaTrasReiniciar() {
        Entrenamiento e = rutina().iniciar(0);
        e.indice = 2;
        e.actual().finTrabajo = 40000;
        e.guardarReloj(10000, 200000);
        e.ajustarReloj(500,205000);
        assertEquals(25000, e.actual().restanteTrabajo(500));
    }

    @Test(expected=IllegalArgumentException.class)
    public void sesionDeOtroUsuarioSeRechaza() {
        new SesionGuardada("id","B",SesionGuardada.documento(completar(),"Mixta"));
    }

    @Test(expected=IllegalArgumentException.class)
    public void tipoDesconocidoNoSeInterpretaComoPeso() {
        TipoSerie.leer(Collections.singletonMap("tipo","desconocido"));
    }
}
