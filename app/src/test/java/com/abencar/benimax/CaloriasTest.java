package com.abencar.benimax;

import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertThrows;

public class CaloriasTest {
    @Test public void aplicaLaFormulaYElRangoDeActividad() {
        assertArrayEquals(new int[]{1706, 2389, 2730}, Calorias.estimar(75, 177, 31, false, 1));
        assertArrayEquals(new int[]{1540, 2464, 2926}, Calorias.estimar(75, 177, 31, true, 2));
    }

    @Test public void rechazaMenoresYDatosFueraDelRango() {
        assertThrows(IllegalArgumentException.class, () -> Calorias.estimar(75, 177, 17, false, 0));
        assertThrows(IllegalArgumentException.class, () -> Calorias.estimar(Double.NaN, 177, 31, false, 0));
        assertThrows(IllegalArgumentException.class, () -> Calorias.estimar(75, 177, 31, false, 4));
    }
}
