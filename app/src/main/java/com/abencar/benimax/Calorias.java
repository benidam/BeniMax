package com.abencar.benimax;

final class Calorias {
    // Rangos PAL de Academy of Nutrition and Dietetics (AWM: Assess Energy Needs).
    private static final double[] FACTORES = {1, 1.4, 1.6, 1.9, 2.5};

    static int[] estimar(double kg, int cm, int edad, boolean formulaFemenina, int actividad) {
        if (!Double.isFinite(kg) || kg < 25 || kg > 500 || cm < 100 || cm > 250
                || edad < 18 || edad > 120 || actividad < 0 || actividad >= FACTORES.length - 1) {
            throw new IllegalArgumentException();
        }
        double reposo = 10 * kg + 6.25 * cm - 5 * edad + (formulaFemenina ? -161 : 5);
        return new int[]{(int) Math.round(reposo),
                (int) Math.round(reposo * FACTORES[actividad]),
                (int) Math.round(reposo * FACTORES[actividad + 1])};
    }

    private Calorias() {}
}
