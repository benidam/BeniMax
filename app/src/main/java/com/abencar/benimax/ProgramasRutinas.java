package com.abencar.benimax;

import java.util.*;

final class ProgramasRutinas {
    static final class Programa {
        final String nombre, detalle;
        final String[][] dias;
        Programa(String nombre, String detalle, String[]... dias) {
            this.nombre = nombre; this.detalle = detalle; this.dias = dias;
        }
        Rutina preparar(String uid, int dia) {
            Rutina r = new Rutina(uid, null, false);
            r.nombre = nombre + (dias.length > 1 ? " · Día " + (dia+1) : "");
            for (String n : dias[dia]) {
                int tipo = n.startsWith("Plancha") ? TipoSerie.TIEMPO :
                        n.equals("Sentadilla sin Peso") || n.equals("Crunch Inverso") || n.equals("Flexiones de Brazos") || n.equals("Puente de Glúteos") || n.equals("Dead Bug") || n.equals("Crunch Abdominal") ? TipoSerie.LIBRE : TipoSerie.CARGA;
                r.pasos.add(new Rutina.Paso(n, 2, tipo == TipoSerie.TIEMPO ? "20" : "10", 90, tipo));
            }
            return r;
        }
    }

    static List<Programa> todos() {
        String[] full={"Sentadilla Libre","Press de Banca Plano","Remo con Barra","Peso Muerto Rumano","Plancha Frontal"};
        String[] torso={"Press Inclinado con Mancuernas","Jalón al Pecho","Press Militar con Mancuernas","Curl Martillo"};
        String[] pierna={"Prensa Inclinada","Curl Femoral Tumbado","Hip Thrust con Barra","Elevación de Talones de Pie"};
        String[] push={"Press de Banca Plano","Press Militar con Mancuernas","Elevaciones Laterales","Extensión de Tríceps en Polea"};
        String[] pull={"Jalón al Pecho","Remo Unilateral en Máquina","Pájaros en Máquina","Curl de Bíceps con Barra"};
        String[] legs={"Sentadilla Libre","Curl Femoral Sentado","Extensiones de Cuádriceps","Elevación de Talones Sentado"};
        return Arrays.asList(
            new Programa("Full Body · 3 días","Inicial · 30–45 min · gimnasio · fuerza · cuerpo completo",full,full,full),
            new Programa("Torso/Pierna · 4 días","Intermedio · 30–45 min · gimnasio · fuerza · torso y piernas",torso,pierna,torso,pierna),
            new Programa("Push/Pull/Legs · 3 días","Intermedio · 30–45 min · gimnasio · fuerza · pecho espalda piernas",push,pull,legs),
            new Programa("Push/Pull/Legs · 6 días","Avanzado · 30–45 min · gimnasio · fuerza · pecho espalda piernas",push,pull,legs,push,pull,legs),
            new Programa("Entrenamiento en casa","Inicial · 1 día · 15–25 min · sin equipo · cuerpo completo",new String[]{"Sentadilla sin Peso","Flexiones de Brazos","Puente de Glúteos","Dead Bug","Plancha Frontal"}),
            new Programa("Mancuernas","Inicial · 1 día · 25–40 min · mancuernas · fuerza · cuerpo completo",new String[]{"Press Inclinado con Mancuernas","Remo Unilateral con Mancuerna","Sentadilla Goblet","Zancada Inversa con Mancuernas","Press Militar con Mancuernas","Curl Martillo"}),
            new Programa("Abdomen","Inicial · 1 día · 15–25 min · sin equipo · estabilidad",new String[]{"Plancha Frontal","Plancha Lateral","Dead Bug","Crunch Inverso"}),
            new Programa("Tren superior","Intermedio · 1 día · 30–45 min · gimnasio · fuerza · torso",torso),
            new Programa("Tren inferior","Intermedio · 1 día · 30–45 min · gimnasio · fuerza · piernas glúteos",pierna));
    }
}