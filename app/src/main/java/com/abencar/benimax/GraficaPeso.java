package com.abencar.benimax;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class GraficaPeso extends View {
    private final Paint pincel = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp = getResources().getDisplayMetrics().density;
    private final List<RegistroPeso> puntos = new ArrayList<>();
    private int minimo, maximo;
    private String inferior, superior, inicio, fin;

    public GraficaPeso(Context contexto, AttributeSet atributos) {
        super(contexto, atributos);
        pincel.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12,
                getResources().getDisplayMetrics()));
        pincel.setStrokeCap(Paint.Cap.ROUND);
    }

    void mostrar(List<RegistroPeso> recientes) {
        puntos.clear();
        // El historial empieza por el registro más nuevo. La gráfica se lee de izquierda a derecha.
        for (int i = recientes.size() - 1; i >= 0; i--) puntos.add(recientes.get(i));
        invalidate();
        if (puntos.size() < 2) return;

        minimo = maximo = puntos.get(0).gramos;
        for (RegistroPeso punto : puntos) {
            minimo = Math.min(minimo, punto.gramos);
            maximo = Math.max(maximo, punto.gramos);
        }
        inferior = RegistroPeso.kilos(minimo);
        superior = RegistroPeso.kilos(maximo);
        Date desde = new Date(puntos.get(0).fechaMillis);
        Date hasta = new Date(puntos.get(puntos.size() - 1).fechaMillis);
        SimpleDateFormat formato = new SimpleDateFormat("dd/MM/yy", Locale.ROOT);
        if (formato.format(desde).equals(formato.format(hasta))) formato.applyPattern("HH:mm:ss");
        inicio = formato.format(desde);
        fin = formato.format(hasta);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (puntos.size() < 2) return;
        float altoTexto = pincel.getTextSize();
        float izquierda = Math.max(pincel.measureText(inferior), pincel.measureText(superior)) + 12 * dp;
        float derecha = getWidth() - 6 * dp;
        float arriba = altoTexto;
        float abajo = getHeight() - altoTexto - 16 * dp;
        if (derecha <= izquierda || abajo <= arriba) return;

        if (minimo == maximo) {
            guia(canvas, izquierda, derecha, (arriba + abajo) / 2, superior);
        } else {
            guia(canvas, izquierda, derecha, arriba, superior);
            guia(canvas, izquierda, derecha, abajo, inferior);
        }
        float anchoFin = pincel.measureText(fin);
        float yFecha = getHeight() - pincel.descent();
        if (izquierda + pincel.measureText(inicio) + 6 * dp < derecha - anchoFin) {
            canvas.drawText(inicio, izquierda, yFecha, pincel);
        }
        canvas.drawText(fin, derecha - anchoFin, yFecha, pincel);

        pincel.setColor(getContext().getColor(R.color.lima));
        pincel.setStrokeWidth(2 * dp);
        long desde = puntos.get(0).fechaMillis;
        long duracion = puntos.get(puntos.size() - 1).fechaMillis - desde;
        float previoX = 0, previoY = 0;
        for (int i = 0; i < puntos.size(); i++) {
            RegistroPeso punto = puntos.get(i);
            float tiempo = duracion == 0 ? (float) i / (puntos.size() - 1)
                    : (float) (punto.fechaMillis - desde) / duracion;
            float peso = maximo == minimo ? 0.5f : (float) (punto.gramos - minimo) / (maximo - minimo);
            float x = izquierda + tiempo * (derecha - izquierda);
            float y = abajo - peso * (abajo - arriba);
            if (i > 0) canvas.drawLine(previoX, previoY, x, y, pincel);
            canvas.drawCircle(x, y, (i == puntos.size() - 1 ? 5 : 3) * dp, pincel);
            previoX = x;
            previoY = y;
        }
    }

    private void guia(Canvas canvas, float x, float finX, float y, String valor) {
        pincel.setColor(getContext().getColor(R.color.edge));
        pincel.setStrokeWidth(dp);
        canvas.drawLine(x, y, finX, y, pincel);
        pincel.setColor(getContext().getColor(R.color.muted));
        canvas.drawText(valor, 0, y - (pincel.ascent() + pincel.descent()) / 2, pincel);
    }
}
