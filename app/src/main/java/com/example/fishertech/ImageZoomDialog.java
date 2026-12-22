package com.example.fishertech;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.Canvas;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.appcompat.widget.AppCompatImageView;

import com.bumptech.glide.Glide;

public final class ImageZoomDialog {

    private ImageZoomDialog() {
    }

    public static void show(Context context, String imageUrl) {
        Dialog dialog = new Dialog(context, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout container = new FrameLayout(context);
        container.setBackgroundColor(Color.BLACK);

        ZoomableImageView imageView = new ZoomableImageView(context);
        imageView.setContentDescription("Zoomable image");
        FrameLayout.LayoutParams imageParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT);
        container.addView(imageView, imageParams);

        TextView closeButton = new TextView(context);
        closeButton.setText("X");
        closeButton.setTextColor(Color.WHITE);
        closeButton.setTextSize(20);
        closeButton.setGravity(Gravity.CENTER);
        closeButton.setContentDescription("Close image");
        closeButton.setClickable(true);
        closeButton.setFocusable(true);
        closeButton.setBackground(createCloseButtonBackground());
        int buttonSize = dp(context, 48);
        FrameLayout.LayoutParams closeParams = new FrameLayout.LayoutParams(buttonSize, buttonSize,
                Gravity.TOP | Gravity.END);
        closeParams.setMargins(0, dp(context, 24), dp(context, 20), 0);
        container.addView(closeButton, closeParams);

        dialog.setContentView(container);
        closeButton.setOnClickListener(view -> dialog.dismiss());

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.BLACK));
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT);
        }

        Glide.with(context)
                .load(imageUrl)
                .placeholder(android.R.drawable.ic_menu_gallery)
                .error(android.R.drawable.stat_notify_error)
                .into(imageView);
        dialog.show();
    }

    private static GradientDrawable createCloseButtonBackground() {
        GradientDrawable background = new GradientDrawable();
        background.setShape(GradientDrawable.OVAL);
        background.setColor(0x99000000);
        background.setStroke(1, 0x99FFFFFF);
        return background;
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    private static final class ZoomableImageView extends AppCompatImageView {
        private final Matrix imageMatrix = new Matrix();
        private final ScaleGestureDetector scaleDetector;
        private final GestureDetector gestureDetector;
        private Drawable matrixDrawable;
        private float baseScale = 1f;
        private float currentScale = 1f;

        ZoomableImageView(Context context) {
            super(context);
            setScaleType(ImageView.ScaleType.MATRIX);
            scaleDetector = new ScaleGestureDetector(context,
                    new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                        @Override
                        public boolean onScale(ScaleGestureDetector detector) {
                            float targetScale = Math.max(baseScale,
                                    Math.min(baseScale * 5f, currentScale * detector.getScaleFactor()));
                            float scaleFactor = targetScale / currentScale;
                            imageMatrix.postScale(scaleFactor, scaleFactor,
                                    detector.getFocusX(), detector.getFocusY());
                            currentScale = targetScale;
                            constrainTranslation();
                            setImageMatrix(imageMatrix);
                            return true;
                        }
                    });
            gestureDetector = new GestureDetector(context,
                    new GestureDetector.SimpleOnGestureListener() {
                        @Override
                        public boolean onDown(MotionEvent event) {
                            return true;
                        }

                        @Override
                        public boolean onScroll(MotionEvent first, MotionEvent current,
                                                float distanceX, float distanceY) {
                            if (!scaleDetector.isInProgress()) {
                                imageMatrix.postTranslate(-distanceX, -distanceY);
                                constrainTranslation();
                                setImageMatrix(imageMatrix);
                            }
                            return true;
                        }

                        @Override
                        public boolean onDoubleTap(MotionEvent event) {
                            if (currentScale > baseScale * 1.01f) {
                                updateBaseMatrix();
                            } else {
                                float targetScale = baseScale * 2.5f;
                                imageMatrix.postScale(targetScale / currentScale,
                                        targetScale / currentScale, event.getX(), event.getY());
                                currentScale = targetScale;
                                constrainTranslation();
                                setImageMatrix(imageMatrix);
                            }
                            return true;
                        }
                    });
            setClickable(true);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            scaleDetector.onTouchEvent(event);
            gestureDetector.onTouchEvent(event);
            return true;
        }

        @Override
        protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
            super.onSizeChanged(width, height, oldWidth, oldHeight);
            updateBaseMatrix();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            Drawable drawable = getDrawable();
            if (drawable != matrixDrawable) {
                matrixDrawable = drawable;
                updateBaseMatrix();
            }
            super.onDraw(canvas);
        }

        private void updateBaseMatrix() {
            Drawable drawable = getDrawable();
            int viewWidth = getWidth() - getPaddingLeft() - getPaddingRight();
            int viewHeight = getHeight() - getPaddingTop() - getPaddingBottom();
            if (drawable == null || drawable.getIntrinsicWidth() <= 0
                    || drawable.getIntrinsicHeight() <= 0 || viewWidth <= 0 || viewHeight <= 0) {
                return;
            }

            baseScale = Math.min((float) viewWidth / drawable.getIntrinsicWidth(),
                    (float) viewHeight / drawable.getIntrinsicHeight());
            currentScale = baseScale;
            imageMatrix.setScale(baseScale, baseScale);
            float left = getPaddingLeft()
                    + (viewWidth - drawable.getIntrinsicWidth() * baseScale) / 2f;
            float top = getPaddingTop()
                    + (viewHeight - drawable.getIntrinsicHeight() * baseScale) / 2f;
            imageMatrix.postTranslate(left, top);
            setImageMatrix(imageMatrix);
        }

        private void constrainTranslation() {
            Drawable drawable = getDrawable();
            if (drawable == null) return;

            RectF bounds = new RectF(0, 0, getWidth(), getHeight());
            RectF imageBounds = new RectF(0, 0, drawable.getIntrinsicWidth(),
                    drawable.getIntrinsicHeight());
            imageMatrix.mapRect(imageBounds);

            float deltaX = imageBounds.width() <= bounds.width()
                    ? bounds.centerX() - imageBounds.centerX()
                    : imageBounds.left > bounds.left ? bounds.left - imageBounds.left
                    : imageBounds.right < bounds.right ? bounds.right - imageBounds.right : 0f;
            float deltaY = imageBounds.height() <= bounds.height()
                    ? bounds.centerY() - imageBounds.centerY()
                    : imageBounds.top > bounds.top ? bounds.top - imageBounds.top
                    : imageBounds.bottom < bounds.bottom ? bounds.bottom - imageBounds.bottom : 0f;
            if (deltaX != 0f || deltaY != 0f) {
                imageMatrix.postTranslate(deltaX, deltaY);
            }
        }
    }
}
