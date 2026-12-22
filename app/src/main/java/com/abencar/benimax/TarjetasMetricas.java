package com.abencar.benimax;

import android.view.View;
import android.view.LayoutInflater;
import android.widget.*;
import android.content.res.ColorStateList;

final class TarjetasMetricas {
    static void pintar(LinearLayout panel, String... pares) {
        panel.removeAllViews();
        LinearLayout fila=null;
        for(int i=0;i<pares.length;i+=2) {
            if(i%4==0) {
                fila=new LinearLayout(panel.getContext());
                panel.addView(fila,new LinearLayout.LayoutParams(-1,-2));
            }
            View tarjeta=LayoutInflater.from(panel.getContext()).inflate(R.layout.tarjeta_metrica,fila,false);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
            lp.setMargins(4,4,4,8);
            fila.addView(tarjeta,lp);
            ((TextView)tarjeta.findViewById(R.id.metricaEtiqueta)).setText(pares[i]);
            ((TextView)tarjeta.findViewById(R.id.metricaValor)).setText(pares[i+1]);
        }
    }

    static void barra(LinearLayout panel,String etiqueta,int valor,int total) {
        TextView t=new TextView(panel.getContext()); t.setText(etiqueta+" · "+valor);
        t.setTextColor(panel.getContext().getColor(R.color.ink)); t.setPadding(6,12,6,6); panel.addView(t);
        ProgressBar b=new ProgressBar(panel.getContext(),null,android.R.attr.progressBarStyleHorizontal);
        b.setMax(Math.max(1,total)); b.setProgress(valor);
        b.setProgressTintList(ColorStateList.valueOf(panel.getContext().getColor(R.color.lima)));
        panel.addView(b,new LinearLayout.LayoutParams(-1,18));
    }
}