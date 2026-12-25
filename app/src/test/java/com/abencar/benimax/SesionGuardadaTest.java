package com.abencar.benimax;

import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.List;
import java.util.Map;
import java.util.TimeZone;

import static org.junit.Assert.*;

public class SesionGuardadaTest {
    private final Entrenamiento directo = new Entrenamiento("a", "r", Arrays.asList("Remo", "Remo"), 100);

    private void preparar(Entrenamiento e, String carga) {
        e.actual().peso = carga;
        e.actual().reps = "8";
        e.actual().rir = "2";
        assertTrue(e.prepararSerie());
    }

    private SesionGuardada sesion(String rutina, String carga, long fin) {
        Entrenamiento e = new Entrenamiento("a", rutina, Arrays.asList("Remo"), 0);
        preparar(e, carga);
        e.resolver(true, 500);
        assertTrue(e.cerrar(60000));
        Map<String, Object> datos = SesionGuardada.documento(e, "Torso");
        datos.put("inicioMs", fin - 60000);
        datos.put("finMs", fin);
        return new SesionGuardada(e.id, e.uid, datos);
    }

    @Test
    public void noCreaSesionesVaciasFallidasNiPendientes() {
        assertFalse(directo.cerrar(200));
        preparar(directo, "25");
        assertFalse(directo.cerrar(300));
        directo.resolver(false, 400);
        assertFalse(directo.cerrar(500));
        assertThrows(IllegalStateException.class, () -> SesionGuardada.documento(directo, "Torso"));
        preparar(directo, "25");
        directo.resolver(true, 600);
        preparar(directo, "35");
        assertFalse(directo.cerrar(700));
    }

    @Test
    public void repetirCierreNoDuplicaNiAlargaLaSesion() {
        preparar(directo, "12,5");
        directo.resolver(true, 500);
        assertTrue(directo.cerrar(1100));
        Map<String, Object> original = SesionGuardada.documento(directo, "Torso");
        assertTrue(directo.cerrar(3000));
        assertEquals(original, SesionGuardada.documento(directo, "Torso"));
        assertEquals(1000L, original.get("duracionMs"));
        assertFalse(directo.prepararSerie());
    }

    @Test
    public void dosEjecucionesDeLaMismaRutinaTienenIdPropio() {
        SesionGuardada una = sesion("r", "20", 100000);
        SesionGuardada otra = sesion("r", "25", 200000);
        assertNotEquals(una.id, otra.id);
        assertEquals(160, una.volumen, 0);
        assertEquals(200, otra.volumen, 0);
    }

    @Test
    public void guardaLaPosicionDeEjerciciosRepetidosYLosDatosConfirmados() {
        preparar(directo, "22,5");
        directo.resolver(true, 500);
        directo.mover(1);
        preparar(directo, "20");
        directo.resolver(true, 800);
        directo.cerrar(1000);
        SesionGuardada s = new SesionGuardada(directo.id, "a", SesionGuardada.documento(directo, "Torso"));
        assertEquals("Torso", s.nombre);
        assertEquals("r", s.rutinaId);
        assertEquals(2, s.series.size());
        assertEquals(0, s.series.get(0).posicion);
        assertEquals(1, s.series.get(1).posicion);
        assertEquals(2, s.series.get(0).rir);
        assertEquals(8, s.series.get(0).reps);
        assertEquals(340, s.volumen, 0);
        assertEquals(22.5, s.cargas.get("Remo"), 0);
    }

    @Test
    public void soloExportaLasSeriesMarcadasConSusUltimasCorrecciones() {
        preparar(directo, "20");
        directo.resolver(true, 200);
        preparar(directo, "30");
        directo.resolver(true, 300);
        Entrenamiento.Ejercicio remo = directo.actual();
        Entrenamiento.Serie primera = remo.series.get(0);
        Entrenamiento.Serie segunda = remo.series.get(1);

        assertTrue(directo.marcar(remo, primera, false));
        assertEquals(1, directo.realizadas());
        assertEquals(240, directo.volumen(), 0);
        assertTrue(directo.marcar(remo, primera, true));
        assertTrue(directo.marcar(remo, segunda, false));
        remo.series.set(0, primera.corregir("22,5", "10", "1"));
        assertTrue(directo.seleccionar(1));
        assertEquals(0, directo.actual().efectivas());
        assertTrue(directo.cerrar(1100));
        assertEquals(1000, directo.duracion(5000));

        SesionGuardada guardada = new SesionGuardada(directo.id, directo.uid,
                SesionGuardada.documento(directo, "Torso"));
        assertEquals(1, guardada.series.size());
        assertEquals(0, guardada.series.get(0).posicion);
        assertEquals(10, guardada.series.get(0).reps);
        assertEquals(1, guardada.series.get(0).rir);
        assertEquals(225, guardada.volumen, 0);
    }

    @Test
    public void corregirTiempoConservaElCalentamientoYLaMarca() {
        Entrenamiento.Ejercicio ejercicio = directo.actual();
        ejercicio.tipo = TipoSerie.TIEMPO;
        ejercicio.calentamiento = true;
        ejercicio.reps = "30";
        assertTrue(directo.prepararSerie());
        directo.resolver(true, 300);
        Entrenamiento.Serie serie = ejercicio.series.get(0);
        assertTrue(directo.marcar(ejercicio, serie, false));

        Entrenamiento.Serie corregida = serie.corregir("", "45", "");
        assertEquals(TipoSerie.TIEMPO, corregida.tipo);
        assertEquals(45, corregida.segundos);
        assertTrue(corregida.calentamiento);
        assertTrue(corregida.desmarcada);
        assertThrows(IllegalArgumentException.class, () -> serie.corregir("", "0", ""));
    }

    @Test
    public void marcarLaTerceraFilaNoRegistraLasDosAnteriores() {
        Entrenamiento.Ejercicio remo = directo.actual();
        preparar(directo, "22");
        Entrenamiento.Serie tercera = directo.pendiente;
        directo.pendiente = null;
        remo.escribirFila(2, tercera);

        assertEquals(3, remo.filasPlan());
        assertTrue(remo.fila(0).vacia());
        assertTrue(remo.fila(1).vacia());
        assertFalse(directo.marcar(remo, remo.fila(0), true));
        assertEquals(1, directo.realizadas());
        assertTrue(directo.cerrar(1100));
        SesionGuardada guardada = new SesionGuardada(directo.id, directo.uid,
                SesionGuardada.documento(directo, "Torso"));
        assertEquals(1, guardada.series.size());
        assertEquals(22, guardada.series.get(0).peso, 0);
    }

    @Test
    public void rechazaOtraCuentaYDatosIncoherentes() {
        preparar(directo, "10");
        directo.resolver(true, 500);
        directo.cerrar(1000);
        Map<String, Object> datos = SesionGuardada.documento(directo, "Torso");
        assertThrows(IllegalArgumentException.class, () -> new SesionGuardada("s", "b", datos));
        datos.put("duracionMs", -1L);
        assertThrows(IllegalArgumentException.class, () -> new SesionGuardada("s", "a", datos));
        datos.put("duracionMs", 900L);
        datos.put("series", Arrays.asList("incompleta"));
        assertThrows(IllegalArgumentException.class, () -> new SesionGuardada("s", "a", datos));
    }

    @Test
    public void soloComparaMismoIdAunqueElNombreCoincida() {
        SesionGuardada anterior = sesion("r", "10", 100000);
        List<SesionGuardada> lista = Arrays.asList(sesion("r", "20", 300000),
                sesion("otra", "18", 200000), anterior);
        assertSame(anterior, Estadisticas.anterior(lista, 0));
        assertNull(Estadisticas.anterior(lista, 1));
        assertNull(Estadisticas.anterior(lista, 2));
    }

    @Test
    public void soloIndicaMaximosConHistorialCompletoYCargaPositiva() {
        SesionGuardada mejor = sesion("r", "30", 100000);
        List<SesionGuardada> lista = Arrays.asList(sesion("r", "20", 300000), mejor);
        assertNull(Estadisticas.maxima(lista, "Remo", true));
        assertSame(mejor, Estadisticas.maxima(lista, "Remo", false));
        assertNull(Estadisticas.maxima(lista, "Otro", false));
        assertNull(Estadisticas.maxima(Arrays.asList(sesion("r", "0", 400000)), "Remo", false));
    }

    @Test
    public void semanaLocalIncluyeLunesYDomingoSinSumarOtrasFechas() {
        Calendar ahora = Calendar.getInstance(TimeZone.getTimeZone("Europe/Madrid"));
        ahora.clear();
        ahora.set(2026, Calendar.MARCH, 23, 0, 0);
        long lunes = ahora.getTimeInMillis();
        ahora.add(Calendar.DAY_OF_MONTH, 6);
        ahora.set(Calendar.HOUR_OF_DAY, 20);
        long domingo = ahora.getTimeInMillis();
        List<SesionGuardada> lista = Arrays.asList(sesion("r", "80", domingo + 1000),
                sesion("r", "20", domingo), sesion("r", "10", lunes), sesion("r", "60", lunes - 1));
        Estadisticas total = Estadisticas.semana(lista, true, ahora);
        assertTrue(total.semanaCompleta);
        assertEquals(2, total.sesiones);
        assertEquals(2, total.series);
        assertEquals(120000, total.duracion);
        assertEquals(240, total.volumen, 0);
        assertFalse(Estadisticas.semana(lista.subList(0, 3), true, ahora).semanaCompleta);
    }
}
