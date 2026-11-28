package com.avicp2023.budgetmanager;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

import java.util.List;
import java.util.Locale;

public final class DonutChartView extends View {
    private final List<BudgetDb.CategoryTotal> totals;
    private final long totalAmount;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int[] palette = {
            0xFF268952, 0xFFC59D4C, 0xFF69915F, 0xFF27523E,
            0xFFCA7753, 0xFF5B8481, 0xFF8B6F97
    };

    public DonutChartView(Context context, List<BudgetDb.CategoryTotal> totals, long totalAmount) {
        super(context);
        this.totals = totals;
        this.totalAmount = totalAmount;
        setContentDescription("תרשים חלוקת הוצאות לפי קטגוריה");
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (totals == null || totals.isEmpty() || totalAmount <= 0) return;
        float density = getResources().getDisplayMetrics().density;
        float stroke = 25f * density;
        float radius = Math.min(getWidth(), getHeight()) * 0.37f;
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        RectF bounds = new RectF(cx-radius,cy-radius,cx+radius,cy+radius);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(stroke);
        paint.setStrokeCap(Paint.Cap.BUTT);
        paint.setColor(0xFFE8E4D8);
        canvas.drawArc(bounds,0,360,false,paint);
        float start=-90f;
        for(int i=0;i<totals.size();i++){
            BudgetDb.CategoryTotal item=totals.get(i);
            float sweep=(float)(item.total*360.0/totalAmount);
            if(sweep<=0)continue;
            paint.setColor(palette[i%palette.length]);
            canvas.drawArc(bounds,start,sweep,false,paint);
            start+=sweep;
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setColor(0xFF26372B);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT,Typeface.BOLD));
        paint.setTextSize(18f*density);
        canvas.drawText("₪"+String.format(Locale.US,"%,.2f",totalAmount/100.0),cx,cy+2f*density,paint);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT,Typeface.NORMAL));
        paint.setTextSize(11f*density);
        paint.setColor(0xFF687461);
        canvas.drawText("סה״כ הוצאות החודש",cx,cy+22f*density,paint);
    }
}
