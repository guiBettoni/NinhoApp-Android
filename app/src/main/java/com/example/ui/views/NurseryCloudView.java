package com.example.ui.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;

import com.example.R;

public class NurseryCloudView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public NurseryCloudView(Context context) {
        super(context);
        init(context);
    }

    public NurseryCloudView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public NurseryCloudView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        int base = ContextCompat.getColor(context, R.color.nursery_blush);
        paint.setColor(ColorUtils.setAlphaComponent(base, 84));
        paint.setStyle(Paint.Style.FILL);
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        float dp = getResources().getDisplayMetrics().density;
        canvas.drawCircle(w * 0.28f, h * 0.65f, h * 0.36f, paint);
        canvas.drawCircle(w * 0.52f, h * 0.48f, h * 0.46f, paint);
        canvas.drawCircle(w * 0.74f, h * 0.66f, h * 0.34f, paint);
        canvas.drawCircle(w * 0.90f, h * 0.24f, 3f * dp, paint);
        canvas.drawCircle(w * 0.12f, h * 0.32f, 2.5f * dp, paint);
    }
}
