package com.abencar.benimax;

import org.junit.Test;

import java.util.Collections;

import static org.junit.Assert.*;

public class DescansoTest {
    @Test public void reducirNoReiniciaYSaltarCancelaElVencimiento() {
        Entrenamiento.Descanso descanso = new Entrenamiento.Descanso();
        descanso.iniciar(90_000, 1_000);
        descanso.reducir(11_000);
        assertEquals(61_000, descanso.vencimiento());
        assertEquals(50_000, descanso.restante(11_000));
        descanso.ampliar(21_000);
        assertEquals(91_000, descanso.vencimiento());
        descanso.saltar();
        assertEquals(0, descanso.vencimiento());
        assertEquals(0, descanso.restante(21_000));
    }

    @Test public void reducirEnPausaConservaLaPausaYSeLimitaACero() {
        Entrenamiento.Descanso descanso = new Entrenamiento.Descanso();
        descanso.iniciar(65_000, 1_000);
        descanso.pausar(6_000);
        descanso.reducir(100_000);
        assertFalse(descanso.activo());
        assertEquals(30_000, descanso.restante(500_000));
        descanso.reducir(500_000);
        assertEquals(0, descanso.restante(510_000));
        descanso.reducir(510_000);
        assertEquals(0, descanso.restante(520_000));
    }

    @Test public void cambioDeHoraEnElMismoArranqueNoAfectaAlDescanso() {
        Entrenamiento sesion = new Entrenamiento("cuenta", "rutina", Collections.singletonList("Press"), 1000);
        sesion.descanso.iniciar(90_000, 2_000);
        sesion.guardarReloj(2_000, 700_000, 3);
        sesion.ajustarReloj(7_000, 4_305_000, 3);
        assertEquals(85_000, sesion.descanso.restante(7_000));
    }

    @Test public void despuesDeReiniciarDescuentaElTiempoFuera() {
        Entrenamiento sesion = new Entrenamiento("cuenta", "rutina", Collections.singletonList("Press"), 1000);
        sesion.descanso.iniciar(60_000, 2_000);
        sesion.guardarReloj(2_000, 700_000, 3);
        sesion.ajustarReloj(500, 717_000, 4);
        assertEquals(43_000, sesion.descanso.restante(500));
    }
}
