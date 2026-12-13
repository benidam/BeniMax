package com.abencar.benimax;

import java.math.BigDecimal;

// El usuario escribe kilos. Restar gramos enteros evita errores de redondeo.
final class RegistroPeso {
    final int gramos;
    final long fechaMillis;

    RegistroPeso(int gramos, long fechaMillis) {
        this.gramos = gramos;
        this.fechaMillis = fechaMillis;
    }

    static int leerGramos(String entrada) {
        String kilos = entrada.trim().replace(',', '.');
        if (!kilos.matches("[0-9]{1,3}(\\.[0-9]{1,3})?")) throw new IllegalArgumentException();
        int gramos = new BigDecimal(kilos).movePointRight(3).intValueExact();
        if (gramos <= 0) throw new IllegalArgumentException();
        return gramos;
    }

    static String kilos(int gramos) {
        return BigDecimal.valueOf(gramos, 3).stripTrailingZeros().toPlainString().replace('.', ',');
    }

    String diferencia(RegistroPeso anterior) {
        int cambio = gramos - anterior.gramos;
        return (cambio > 0 ? "+" : "") + kilos(cambio);
    }
}
