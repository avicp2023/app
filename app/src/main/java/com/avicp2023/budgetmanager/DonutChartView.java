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
            0xFF1F67D2, 0xFF8DBBFF, 0xFF174F9E, 0xFF3D86DF,
            0xFF6DA8E8, 0xFF2A78D1, 0xFF588FD0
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
        paint.setColor(0xFFE3EEFC);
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
        paint.setColor(0xFF122D56);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT,Typeface.BOLD));
        String totalLabel="₪"+String.format(Locale.US,"%,.2f",totalAmount/100.0);
        float textSize=18f*density;
        float maxTextWidth=Math.max(70f*density,radius*1.48f);
        while(textSize>11f*density) {
            paint.setTextSize(textSize);
            if(paint.measureText(totalLabel)<=maxTextWidth)break;
            textSize-=density;
        }
        paint.setTextSize(textSize);
        canvas.drawText(totalLabel,cx,cy+2f*density,paint);
        paint.setTypeface(Typeface.create(Typeface.DEFAULT,Typeface.NORMAL));
        paint.setTextSize(11f*density);
        paint.setColor(0xFF677A94);
        canvas.drawText("סה״כ הוצאות החודש",cx,cy+22f*density,paint);
    }
}
