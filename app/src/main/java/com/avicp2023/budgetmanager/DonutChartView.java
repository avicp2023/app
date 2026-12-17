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
    private final String periodCaption;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    public DonutChartView(Context context, List<BudgetDb.CategoryTotal> totals, long totalAmount) {
        this(context,totals,totalAmount,"החודש");
    }
    public DonutChartView(Context context, List<BudgetDb.CategoryTotal> totals, long totalAmount,
                          String periodCaption) {
        super(context);
        this.totals = totals;
        this.totalAmount = totalAmount;
        this.periodCaption=periodCaption==null?"בתקופה":periodCaption;
        setContentDescription("תרשים חלוקת הוצאות לפי קטגוריה "+this.periodCaption);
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
            paint.setColor(CategoryColorPalette.colorForIndex(i));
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
        String caption="סה״כ הוצאות "+periodCaption;
        float captionSize=11f*density;
        float captionMaxWidth=Math.max(76f*density,radius*1.55f);
        while(captionSize>8f*density) {
            paint.setTextSize(captionSize);
            if(paint.measureText(caption)<=captionMaxWidth)break;
            captionSize-=density;
        }
        paint.setTextSize(captionSize);
        paint.setColor(0xFF677A94);
        canvas.drawText(caption,cx,cy+22f*density,paint);
    }
}
