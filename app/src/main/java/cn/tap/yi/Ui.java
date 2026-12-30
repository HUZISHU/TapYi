package cn.tap.yi;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import com.google.mlkit.nl.translate.*;

class Ui {
    static final int GREEN=0xff10685d, INK=0xff142e2b, GRAY=0xff506763, MINT=0xffe1f4ed, WHITE=0xffffffff;
    final Context c;
    Ui(Context c){this.c=c;}
    int dp(int n){return Math.round(n*c.getResources().getDisplayMetrics().density);}
    GradientDrawable bg(int color,int radius){
        GradientDrawable b=new GradientDrawable();
        b.setColor(color); b.setCornerRadius(dp(radius)); return b;
    }
    LinearLayout box(int pad,int color){
        LinearLayout l=new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        int p=dp(pad); l.setPadding(p,p,p,p); l.setBackground(bg(color,22)); return l;
    }
    TextView label(LinearLayout parent,String s,int size,int color){
        TextView t=new TextView(c);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setLineSpacing(dp(3),1); t.setPadding(0,dp(5),0,dp(5));
        if(parent!=null) parent.addView(t,-1,-2);
        return t;
    }
    TextView button(LinearLayout parent,String text,boolean solid,View.OnClickListener fn){
        TextView t=label(null,text,16,solid?WHITE:GREEN);
        t.setGravity(Gravity.CENTER); t.setBackground(bg(solid?GREEN:MINT,15));
        t.setOnClickListener(fn); t.setFocusable(true);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(50));
        lp.topMargin=dp(12);parent.addView(t,lp);return t;
    }
    static Translator translator(){
        return Translation.getClient(new TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.ENGLISH).setTargetLanguage(TranslateLanguage.CHINESE).build());
    }
}
