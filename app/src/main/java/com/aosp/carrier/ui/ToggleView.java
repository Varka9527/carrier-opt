package com.aosp.carrier.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.TypedValue;
import android.view.View;

/**
 * 自绘开关：Settings 里 new 出来的 SwitchCompat 缺少主题的 textOn/textOff，
 * measure 时 StaticLayout 会拿 null 去取 length 直接 NPE。
 * 这里画一个 M3 样式的轨道 + 圆点，不依赖任何开关主题属性。
 */
public class ToggleView extends View {

    private boolean checked;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final int trackOn;
    private final int trackOff;
    private final int thumbOn;
    private final int thumbOff;

    public ToggleView(Context ctx) {
        super(ctx);
        trackOn = themeColor(ctx, android.R.attr.colorAccent, 0xFF3F6EA8);
        trackOff = 0x1F000000;
        thumbOn = 0xFFFFFFFF;
        thumbOff = 0xFF8E9199;
        setClickable(true);
        setFocusable(true);
    }

    public void setChecked(boolean c) {
        checked = c;
        invalidate();
    }

    public boolean isChecked() {
        return checked;
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        setMeasuredDimension(dp(52), dp(32));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        float pad = dp(3);
        float radius = (h - pad * 2) / 2f;
        rect.set(pad, pad, w - pad, h - pad);
        paint.setColor(checked ? trackOn : trackOff);
        canvas.drawRoundRect(rect, radius, radius, paint);

        float thumbR = radius - dp(2);
        float cx = checked ? (w - pad - radius) : (pad + radius);
        float cy = h / 2f;
        paint.setColor(checked ? thumbOn : thumbOff);
        canvas.drawCircle(cx, cy, thumbR, paint);
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private static int themeColor(Context ctx, int attr, int def) {
        try {
            TypedValue tv = new TypedValue();
            if (ctx.getTheme().resolveAttribute(attr, tv, true)
                    && tv.type >= TypedValue.TYPE_FIRST_COLOR_INT
                    && tv.type <= TypedValue.TYPE_LAST_COLOR_INT) {
                return tv.data;
            }
        } catch (Throwable ignored) {
        }
        return def;
    }
}
