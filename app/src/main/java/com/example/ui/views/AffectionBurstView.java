package com.example.ui.views;

import android.animation.ValueAnimator;
import android.content.Context;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.R;

public class AffectionBurstView extends LinearLayout {
    private ValueAnimator animator;
    private int lastTick = 0;

    public AffectionBurstView(Context context) {
        super(context);
        init(context);
    }

    public AffectionBurstView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public AffectionBurstView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER);
        setAlpha(0f);
        setVisibility(GONE);

        float dp = context.getResources().getDisplayMetrics().density;

        ImageView heart = new ImageView(context);
        heart.setImageResource(R.drawable.ic_favorite);
        heart.setColorFilter(ContextCompat.getColor(context, R.color.nursery_blush));
        LayoutParams heartLp = new LayoutParams((int) (22 * dp), (int) (22 * dp));
        heartLp.rightMargin = (int) (8 * dp);
        addView(heart, heartLp);

        ImageView sparkle = new ImageView(context);
        sparkle.setImageResource(R.drawable.ic_auto_awesome);
        sparkle.setColorFilter(ContextCompat.getColor(context, R.color.nursery_butter));
        LayoutParams sparkleLp = new LayoutParams((int) (18 * dp), (int) (18 * dp));
        addView(sparkle, sparkleLp);
    }

    public void triggerIfChanged(int tick) {
        if (tick <= 0 || tick == lastTick) return;
        lastTick = tick;
        if (animator != null) animator.cancel();

        float dp = getResources().getDisplayMetrics().density;
        setVisibility(VISIBLE);
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(900L);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(anim -> {
            float p = (float) anim.getAnimatedValue();
            float alpha;
            if (p < 0.2f) alpha = p / 0.2f;
            else if (p < 0.7f) alpha = 1f;
            else alpha = (1f - p) / 0.3f;
            setAlpha(Math.max(0f, Math.min(1f, alpha)));
            setTranslationY(-40f * dp * p);
            float scale = 0.8f + 0.3f * (float) Math.sin(p * Math.PI);
            setScaleX(scale);
            setScaleY(scale);
            if (p >= 1f) setVisibility(GONE);
        });
        animator.start();
    }
}
