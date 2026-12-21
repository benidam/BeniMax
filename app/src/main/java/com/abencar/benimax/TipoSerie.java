package com.abencar.benimax;

import java.util.Map;

// El cero conserva el comportamiento de documentos y borradores antiguos.
final class TipoSerie {
    static final int CARGA = 0, LIBRE = 1, TIEMPO = 2;
    static final String[] NOMBRES = {"Peso y repeticiones", "Solo repeticiones", "Duración en segundos"};

    static int leer(Map<?, ?> datos) {
        Object tipo = datos.get("tipo");
        if (tipo == null) return CARGA;
        if ("tiempo".equals(tipo)) return TIEMPO;
        if ("libre".equals(tipo)) return LIBRE;
        throw new IllegalArgumentException();
    }

    static void escribir(Map<String, Object> datos, int tipo) {
        if (tipo == TIEMPO) datos.put("tipo", "tiempo");
        if (tipo == LIBRE) datos.put("tipo", "libre");
    }

    static String detalle(int tipo, double kg, long reps, long segundos, long rir) {
        if (tipo == TIEMPO) return segundos + " s";
        String carga = tipo == CARGA ? java.text.NumberFormat.getInstance().format(kg) + " kg × " : "";
        return carga + reps + " rep · RIR " + rir;
    }
}
