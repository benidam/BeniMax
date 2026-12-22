package com.abencar.benimax;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class Fase9Test {
    @Test public void calentamientoNoConsumeObjetivoNiCuentaCarga() {
        Rutina r=new Rutina("A","r",false);
        r.anadirEjercicio("Remo");
        Entrenamiento e=r.iniciar(0);
        e.actual().peso="30"; e.actual().reps="10"; e.actual().rir="2";
        e.actual().calentamiento=true;
        assertTrue(e.prepararSerie());
        e.resolver(true,100);
        assertEquals(0,e.realizadas());
        assertEquals(3,e.seriesPendientes());
        assertEquals(1,e.registradas());
        assertEquals(0,e.volumen(),0);
        assertTrue(e.cerrar(300));
        SesionGuardada s=new SesionGuardada(e.id,"A",SesionGuardada.documento(e,"R"));
        assertTrue(s.series.get(0).calentamiento);
        assertEquals(0,s.efectivas());
        assertTrue(s.cargas.isEmpty());
        assertEquals(0,s.volumen,0);
    }

    @Test public void sustitucionConservaNombreOriginalYClaveEstable() {
        Rutina r=new Rutina("A","r",false);
        r.anadirEjercicio("Remo");
        Entrenamiento e=r.iniciar(0);
        e.actual().peso="30"; e.actual().reps="10"; e.actual().rir="2";
        e.prepararSerie(); e.resolver(true,100);
        String siguiente=e.claveSerie();
        assertTrue(e.sustituir("Dominadas",TipoSerie.LIBRE,200));
        assertEquals(siguiente,e.claveSerie());
        e.actual().reps="7";e.actual().rir="1";
        e.prepararSerie();e.resolver(true,300);
        e.cerrar(400);
        SesionGuardada s=new SesionGuardada(e.id,"A",SesionGuardada.documento(e,"R"));
        assertEquals("Remo",s.series.get(0).ejercicio);
        assertEquals("Dominadas",s.series.get(1).ejercicio);
        assertEquals("Remo",r.pasos.get(0).nombre);
        assertEquals(300,s.volumen,0);
    }

    @Test public void plantillasSonIndependientes() {
        assertEquals(9,ProgramasRutinas.todos().size());
        for(ProgramasRutinas.Programa p:ProgramasRutinas.todos()) {
            for(int i=0;i<p.dias.length;i++){
                Rutina a=p.preparar("A",i), b=p.preparar("B",i);
                assertNull(a.id);assertEquals("B",b.uid);
                a.pasos.clear();
                assertFalse(b.pasos.isEmpty());
            }
        }
    }

    @Test public void comaYPuntoSonElMismoPeso() {
        assertEquals(72350,RegistroPeso.leerGramos("72,350"));
        assertEquals(72350,RegistroPeso.leerGramos("72.350"));
    }
}