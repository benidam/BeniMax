package com.abencar.benimax;

import org.junit.Test;

import static org.junit.Assert.*;

public class RegistroPesoTest {
    @Test
    public void admitePuntoComaYEnteros() {
        assertEquals(72500, RegistroPeso.leerGramos(" 72,5 "));
        assertEquals(72500, RegistroPeso.leerGramos("72.500"));
        assertEquals(72000, RegistroPeso.leerGramos("72"));
        assertEquals(72005, RegistroPeso.leerGramos("72,005"));
    }

    @Test
    public void respetaLosLimitesDeLaPropuesta() {
        assertEquals(1, RegistroPeso.leerGramos("0,001"));
        assertEquals(999999, RegistroPeso.leerGramos("999.999"));
        assertThrows(IllegalArgumentException.class, () -> RegistroPeso.leerGramos("1000"));
    }

    @Test
    public void noCorrigeNiRedondeaUnPesoInvalido() {
        for (String texto : new String[]{"", " ", "0", "0,000", "-72", "72.", "72,",
                "70,1234", "72.1,2", "7 2", "1e2", "NaN", "72kg", "Infinity"}) {
            assertThrows(IllegalArgumentException.class, () -> RegistroPeso.leerGramos(texto));
        }
    }

    @Test
    public void muestraLosKilosSinCerosSobrantes() {
        assertEquals("70", RegistroPeso.kilos(70000));
        assertEquals("70,2", RegistroPeso.kilos(70200));
        assertEquals("0,001", RegistroPeso.kilos(1));
    }

    @Test
    public void diferenciaExactaEnAmbosSentidosYConPesosIguales() {
        RegistroPeso primero = new RegistroPeso(70200, 1000);
        RegistroPeso segundo = new RegistroPeso(70300, 2000);
        assertEquals("+0,1", segundo.diferencia(primero));
        assertEquals("-0,1", primero.diferencia(segundo));
        assertEquals("0", segundo.diferencia(new RegistroPeso(70300, 3000)));
        assertEquals("-0,001", primero.diferencia(new RegistroPeso(70201, 500)));
    }
}
