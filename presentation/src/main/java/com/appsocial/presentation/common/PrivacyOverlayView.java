package com.appsocial.presentation.common;

import android.content.Context;
import android.graphics.Color;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.appsocial.domain.model.PrivacyState;

/**
 * Opaque black touch-blocking overlay protecting sensitive content when PROTECTED (NF2.5, NF4.2).
 */
public final class PrivacyOverlayView extends FrameLayout {

    public PrivacyOverlayView(@NonNull Context context) {
        super(context);
        init(context);
    }

    public PrivacyOverlayView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public PrivacyOverlayView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        setBackgroundColor(Color.BLACK);
        setAlpha(1.0f);
        setClickable(true);
        setFocusable(true);
        setFocusableInTouchMode(true);

        TextView label = new TextView(context);
        label.setText("Nội dung đang được bảo vệ");
        label.setTextColor(0xFF888888);
        label.setTextSize(13f);
        LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        lp.gravity = android.view.Gravity.CENTER;
        addView(label, lp);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        // Consume 100% of touch events so views underneath cannot be tapped (NF4.2)
        return true;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        return true;
    }

    public void applyState(@NonNull PrivacyState state, @Nullable View protectedContentContainer) {
        boolean isProtected = state == PrivacyState.PROTECTED;
        setVisibility(isProtected ? VISIBLE : GONE);
        if (protectedContentContainer != null) {
            protectedContentContainer.setVisibility(isProtected ? INVISIBLE : VISIBLE);
            protectedContentContainer.setImportantForAccessibility(
                    isProtected
                            ? IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                            : IMPORTANT_FOR_ACCESSIBILITY_AUTO
            );
        }
    }
}
