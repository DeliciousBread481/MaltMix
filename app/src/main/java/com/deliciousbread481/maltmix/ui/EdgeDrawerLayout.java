package com.deliciousbread481.maltmix.ui;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.SeekBar;

import androidx.annotation.NonNull;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.viewpager2.widget.ViewPager2;

import com.deliciousbread481.maltmix.R;

public class EdgeDrawerLayout extends DrawerLayout {

    private float downX, downY;
    private final int touchSlop;
    private boolean opened;

    public EdgeDrawerLayout(@NonNull Context context, AttributeSet attrs) {
        super(context, attrs);
        touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        switch (ev.getAction()) {
            case MotionEvent.ACTION_DOWN:
                downX = ev.getRawX();
                downY = ev.getRawY();
                opened = false;
                break;
            case MotionEvent.ACTION_MOVE:
                if (!opened) {
                    float dx = ev.getRawX() - downX;
                    float dy = ev.getRawY() - downY;
                    if (dx > touchSlop && dx > Math.abs(dy) && canOpen()) {
                        openDrawer(GravityCompat.START);
                        opened = true;
                    }
                }
                break;
        }
        return super.dispatchTouchEvent(ev);
    }

    private boolean canOpen() {
        if (isInsideSeekBar()) {
            return false;
        }
        ViewPager2 pager = findViewById(R.id.viewPager);
        if (pager == null) {
            return true;
        }
        if (pager.getCurrentItem() == 0) {
            return true;
        }
        return downX < getWidth() * 0.15f;
    }

    private boolean isInsideSeekBar() {
        View seek = findViewById(R.id.seekBar);
        if (seek == null) {
            return false;
        }
        int[] loc = new int[2];
        seek.getLocationOnScreen(loc);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        return downX >= loc[0] && downX <= loc[0] + seek.getWidth()
                && downY >= loc[1] - pad && downY <= loc[1] + seek.getHeight() + pad;
    }
}