package com.example.fishertech;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ViewParent;
import android.widget.FrameLayout;

/**
 * Pantakip sa mapa para hindi maagaw ng NestedScrollView / SwipeRefreshLayout
 * ang pag-drag, pag-zoom at pag-pan ng Google Map.
 *
 * Habang nakahawak ang daliri sa mapa, sinasabihan nito ang lahat ng parent
 * na "huwag munang mag-intercept". Pag-angat ng daliri, ibabalik sa normal.
 */
public class MapTouchFrameLayout extends FrameLayout {
    private boolean mapGestureInProgress;


    public MapTouchFrameLayout(Context context) {
        super(context);
    }

    public MapTouchFrameLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    public MapTouchFrameLayout(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        ViewParent parent = getParent();
        if (parent != null) {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                case MotionEvent.ACTION_POINTER_DOWN:
                case MotionEvent.ACTION_MOVE:
                    mapGestureInProgress = true;
                    // Hawak ang mapa: huwag payagang mag-scroll ang page / mag-refresh
                    parent.requestDisallowInterceptTouchEvent(true);
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    mapGestureInProgress = false;
                    parent.requestDisallowInterceptTouchEvent(false);
                    break;
            }
        }
        return super.dispatchTouchEvent(ev);
    }

    public boolean isMapGestureInProgress() {
        return mapGestureInProgress;
    }
}