package com.example.slider_rond;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Parcel;
import android.os.Parcelable;
import android.util.AttributeSet;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;

import androidx.annotation.Nullable;

import com.example.slider_rond.R;

public class CircularSliderView extends View {

    // --- INTERFACES ---
    public interface OnValueChangeListener {
        void onValueChanged(float value);
    }

    // --- PROPERTIES ---

    // Listener
    private OnValueChangeListener mListener;

    // Dimensions & Sizing
    private float mCenterX, mCenterY;
    private float mRadius;
    private RectF mDrawingRect;

    // Custom Attributes with defaults
    private float mTrackWidth = 20f;
    private int mDiskColor1 = Color.rgb(230, 230, 230); // Lightest grey
    private int mDiskColor2 = Color.rgb(200, 200, 200); // Mid grey
    private int mDiskColor3 = Color.rgb(170, 170, 170); // Darkest grey (will be overridden)

    // Paint Objects
    private Paint mDiskPaint1, mDiskPaint2, mDiskPaint3;
    private Paint mTrackPaint, mValueArcPaint, mGraduationPaint, mTextPaint, mThumbPaint;

    // Value
    private float mValue = 0f; // 0 to 100

    // Interaction variables
    private GestureDetector mGestureDetector;
    private float mLastAngle;
    private boolean mIsDragging = false;

    // Usability requirement: 0.25 inch minimum track radius
    private static final float MIN_TRACK_RADIUS_IN_INCHES = 0.25f;
    private float mMinTrackRadiusPixels;

    // Increase the touchable area by this many pixels on each side of the track
    private static final float TOUCH_BUFFER_WIDTH = 20f; // 20 pixels buffer

    // Animation-related properties
    private ValueAnimator mPulseAnimator;
    private float mBaseThumbRadius = 25f; // Static size for the thumb now
    private float mAnimatedDiskRadius; // NEW: Radius for the pulsing inner disk

    // Min/Max duration for a single pulse animation (in milliseconds)
    private static final long MIN_PULSE_DURATION_MS = 150; // Fastest pulse at 100%
    private static final long MAX_PULSE_DURATION_MS = 1000; // Slowest pulse at 0%


    // --- CONSTRUCTORS ---

    public CircularSliderView(Context context) {
        super(context);
        init(context, null);
    }

    public CircularSliderView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context, attrs);
    }

    public CircularSliderView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context, attrs);
    }

    // --- INITIALIZATION ---

    private void init(Context context, @Nullable AttributeSet attrs) {
        // Ensure the view has an ID for state saving
        if (getId() == View.NO_ID) {
            setId(View.generateViewId());
        }

        if (attrs != null) {
            TypedArray a = getContext().obtainStyledAttributes(attrs, R.styleable.CircularSliderView);
            mTrackWidth = a.getDimension(R.styleable.CircularSliderView_trackWidth, mTrackWidth);
            mDiskColor1 = a.getColor(R.styleable.CircularSliderView_diskColor1, mDiskColor1);
            mDiskColor2 = a.getColor(R.styleable.CircularSliderView_diskColor2, mDiskColor2);
            mDiskColor3 = a.getColor(R.styleable.CircularSliderView_diskColor3, mDiskColor3);
            a.recycle();
        }

        mGestureDetector = new GestureDetector(getContext(), new GestureListener());
        mMinTrackRadiusPixels = MIN_TRACK_RADIUS_IN_INCHES * getResources().getDisplayMetrics().xdpi;

        // --- Initialize Paint Objects ---
        mDiskPaint1 = new Paint(Paint.ANTI_ALIAS_FLAG);
        mDiskPaint1.setColor(mDiskColor1);
        mDiskPaint2 = new Paint(Paint.ANTI_ALIAS_FLAG);
        mDiskPaint2.setColor(mDiskColor2);
        mDiskPaint3 = new Paint(Paint.ANTI_ALIAS_FLAG);
        mDiskPaint3.setColor(mDiskColor3);

        mTrackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mTrackPaint.setStyle(Paint.Style.STROKE);
        mTrackPaint.setStrokeWidth(mTrackWidth);
        mTrackPaint.setColor(Color.LTGRAY);

        mValueArcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mValueArcPaint.setStyle(Paint.Style.STROKE);
        mValueArcPaint.setStrokeWidth(mTrackWidth);

        mGraduationPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mGraduationPaint.setStrokeWidth(2f);
        mGraduationPaint.setColor(Color.BLACK);

        mTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mTextPaint.setColor(Color.BLACK);
        mTextPaint.setTextSize(60f);
        mTextPaint.setTextAlign(Paint.Align.CENTER);

        mThumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        mThumbPaint.setStyle(Paint.Style.FILL);

        mDrawingRect = new RectF();

        // --- Initialize Animator for Inner Disk ---
        mPulseAnimator = ValueAnimator.ofFloat(0f, 1f, 0f);
        mPulseAnimator.setRepeatCount(ValueAnimator.INFINITE);
        mPulseAnimator.setInterpolator(new AccelerateDecelerateInterpolator());

        mPulseAnimator.addUpdateListener(animation -> {
            // This listener now controls the inner disk's radius, not the thumb's
            float pulseFraction = (float) animation.getAnimatedValue();
            float pulseAmount = pulseFraction * 15f; // Inner disk grows by up to 15 pixels

            // Calculate the base radius for the inner disk
            float baseDiskRadius = (mRadius - (mTrackWidth / 2f)) * 0.7f;
            mAnimatedDiskRadius = baseDiskRadius - pulseAmount; // Pulse inward for a "heartbeat" effect

            invalidate();
        });

        updatePulseSpeed(mValue);
    }

    // --- ACCESSORS ---

    public float getValue() {
        return mValue;
    }

    public void setValue(float value) {
        float clampedValue = Math.max(0f, Math.min(100f, value));
        if (mValue != clampedValue) {
            mValue = clampedValue;
            updatePulseSpeed(mValue); // Update animation speed
            if (mListener != null) {
                mListener.onValueChanged(mValue);
            }
            invalidate(); // Trigger a redraw
        }
    }

    public void setOnValueChangeListener(OnValueChangeListener listener) {
        this.mListener = listener;
    }

    // --- MEASUREMENT AND SIZING ---

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int minDim = Math.min(MeasureSpec.getSize(widthMeasureSpec), MeasureSpec.getSize(heightMeasureSpec));
        setMeasuredDimension(minDim, minDim);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        mCenterX = w / 2f;
        mCenterY = h / 2f;
        float idealRadius = Math.min(mCenterX, mCenterY) - (mTrackWidth / 2f);
        mRadius = Math.max(idealRadius, mMinTrackRadiusPixels);
        mDrawingRect.set(mCenterX - mRadius, mCenterY - mRadius, mCenterX + mRadius, mCenterY + mRadius);

        // Initialize animated radius here too
        mAnimatedDiskRadius = (mRadius - (mTrackWidth / 2f)) * 0.7f;
    }

    // --- DRAWING ---

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        // 1. Calculate dynamic color (Green -> Yellow -> Red)
        float hue = 120f * (1f - (mValue / 100f));
        int dynamicColor = Color.HSVToColor(new float[]{hue, 1f, 1f});

        // 2. Apply dynamic color
        mValueArcPaint.setColor(dynamicColor);
        mDiskPaint3.setColor(dynamicColor);
        // mThumbPaint.setColor(dynamicColor); // No longer needed

        // 3. Draw concentric disks (disk 3 is now animated)
        canvas.drawCircle(mCenterX, mCenterY, mRadius + (mTrackWidth / 2f), mDiskPaint1);
        float diskRadius2 = mRadius - (mTrackWidth / 2f);
        canvas.drawCircle(mCenterX, mCenterY, diskRadius2, mDiskPaint2);
        // Use the animated radius to draw the inner disk
        canvas.drawCircle(mCenterX, mCenterY, mAnimatedDiskRadius, mDiskPaint3);

        // 4. Draw full track and value arc
        canvas.drawOval(mDrawingRect, mTrackPaint);
        float sweepAngle = (mValue / 100f) * 360f;
        canvas.drawArc(mDrawingRect, 270f, sweepAngle, false, mValueArcPaint);

        // 5. Draw graduations
        for (int i = 0; i < 16; i++) {
            double angleRad = Math.toRadians((i * (360f / 16f)) + 270f);
            boolean isLong = (i % 2 == 0);
            float rStart = isLong ? mRadius - (mTrackWidth / 2f) : mRadius - (mTrackWidth * 0.3f / 2f);
            float rEnd = isLong ? mRadius + (mTrackWidth / 2f) : mRadius + (mTrackWidth * 0.3f / 2f);
            canvas.drawLine(mCenterX + (float) (rStart * Math.cos(angleRad)), mCenterY + (float) (rStart * Math.sin(angleRad)),
                    mCenterX + (float) (rEnd * Math.cos(angleRad)), mCenterY + (float) (rEnd * Math.sin(angleRad)), mGraduationPaint);
        }

        // 6. Draw center text
        String text = String.format("%.0f%%", mValue);
        canvas.drawText(text, mCenterX, mCenterY - ((mTextPaint.descent() + mTextPaint.ascent()) / 2), mTextPaint);

        // 7. The thumb drawing logic has been completely removed.
    }


    // --- INTERACTION HANDLING ---

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (mGestureDetector.onTouchEvent(event)) {
            return true;
        }

        float x = event.getX();
        float y = event.getY();
        float deltaX = x - mCenterX;
        float deltaY = y - mCenterY;
        float angle = (float) Math.toDegrees(Math.atan2(deltaY, deltaX));
        if (angle < 0) angle += 360;
        angle = (angle + 90) % 360; // Remap so top is 0

        float distanceToCenter = (float) Math.sqrt(deltaX * deltaX + deltaY * deltaY);
        float minTrackRadiusCheck = mRadius - (mTrackWidth / 2f) - TOUCH_BUFFER_WIDTH;
        float maxTrackRadiusCheck = mRadius + (mTrackWidth / 2f) + TOUCH_BUFFER_WIDTH;

        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                // --- NEW LOGIC TO EXCLUDE THE THUMB ---
                // Calculate the thumb's current position to check against the touch event.
                double thumbAngleRad = Math.toRadians((mValue / 100f) * 360f - 90);
                float thumbX = mCenterX + (float) (mRadius * Math.cos(thumbAngleRad));
                float thumbY = mCenterY + (float) (mRadius * Math.sin(thumbAngleRad));

                // Calculate the distance from the touch point to the thumb's center.
                float distanceToThumb = (float) Math.sqrt(Math.pow(x - thumbX, 2) + Math.pow(y - thumbY, 2));

                // If the touch is on the thumb, do not start dragging.
                if (distanceToThumb <= mBaseThumbRadius) {
                    mIsDragging = false;
                    // We still return true to consume the event, preventing other gestures.
                    return true;
                }
                // --- END OF NEW LOGIC ---

                if (distanceToCenter <= maxTrackRadiusCheck) {
                    if (distanceToCenter >= minTrackRadiusCheck) {
                        mIsDragging = true;
                    }
                    mLastAngle = angle;
                    return true;
                }
                break;
            case MotionEvent.ACTION_MOVE:
                if (!mIsDragging) break;
                float angleDelta = angle - mLastAngle;
                if (angleDelta > 180) angleDelta -= 360;
                else if (angleDelta < -180) angleDelta += 360;

                float newValue = mValue + (angleDelta / 360f) * 100f;
                setValue(newValue);
                mLastAngle = angle;
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                mIsDragging = false;
                break;
        }
        return super.onTouchEvent(event);
    }


    private class GestureListener extends GestureDetector.SimpleOnGestureListener {
        @Override
        public boolean onDoubleTap(MotionEvent e) {
            // Check if the double tap is inside the pulsing disk area
            float distanceToCenter = (float) Math.sqrt(Math.pow(e.getX() - mCenterX, 2) + Math.pow(e.getY() - mCenterY, 2));
            if (distanceToCenter <= mAnimatedDiskRadius) {
                setValue(0f);
                return true;
            }
            return false;
        }
    }

    private void updatePulseSpeed(float currentValue) {
        if (mPulseAnimator == null) return;
        float valueFraction = currentValue / 100f;
        long newDuration = (long) (MAX_PULSE_DURATION_MS - (MAX_PULSE_DURATION_MS - MIN_PULSE_DURATION_MS) * valueFraction);
        mPulseAnimator.setDuration(newDuration);
        if (!mPulseAnimator.isRunning()) {
            mPulseAnimator.start();
        }
    }

    // --- STATE CONSERVATION ---

    @Override
    protected Parcelable onSaveInstanceState() {
        Parcelable superState = super.onSaveInstanceState();
        SavedState ss = new SavedState(superState);
        ss.value = mValue;
        return ss;
    }

    @Override
    protected void onRestoreInstanceState(Parcelable state) {
        if (!(state instanceof SavedState)) {
            super.onRestoreInstanceState(state);
            return;
        }
        SavedState ss = (SavedState) state;
        super.onRestoreInstanceState(ss.getSuperState());
        setValue(ss.value);
    }

    private static class SavedState extends BaseSavedState {
        float value;
        SavedState(Parcelable superState) { super(superState); }
        private SavedState(Parcel in) {
            super(in);
            this.value = in.readFloat();
        }
        @Override
        public void writeToParcel(Parcel out, int flags) {
            super.writeToParcel(out, flags);
            out.writeFloat(this.value);
        }
        public static final Creator<SavedState> CREATOR = new Creator<SavedState>() {
            public SavedState createFromParcel(Parcel in) { return new SavedState(in); }
            public SavedState[] newArray(int size) { return new SavedState[size]; }
        };
    }
}
