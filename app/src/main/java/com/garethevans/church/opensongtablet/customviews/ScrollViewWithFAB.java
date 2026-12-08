package com.garethevans.church.opensongtablet.customviews;

import android.annotation.SuppressLint;
import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.widget.ScrollView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public class ScrollViewWithFAB extends ScrollView {

    private MyFloatingActionButton fab = null;
    private MyFloatingActionButton fab2 = null;
    private MyFloatingActionButton fab3 = null;
    private MyExtendedFloatingActionButton extendedFab = null;
    private MyExtendedFloatingActionButton extendedFab2 = null;
    @SuppressWarnings({"unused","FieldCanBeLocal"})
    private final String TAG = "ScrollViewWithFAB";

    public ScrollViewWithFAB(@NonNull Context context) {
        super(context);
        //new ScrollView(context);
    }

    public ScrollViewWithFAB(@NonNull Context context, @Nullable @org.jetbrains.annotations.Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(@NonNull MotionEvent event) {
        if (fab!=null || fab2!=null || fab3!=null ||  extendedFab!=null) {
            switch (event.getAction()) {
                case MotionEvent.ACTION_SCROLL:
                case MotionEvent.ACTION_MOVE:
                    if (fab!=null) {
                        fab.hide();
                    }
                    if (fab2!=null) {
                        fab2.hide();
                    }
                    if (fab3!=null) {
                        fab3.hide();
                    }
                    if (extendedFab!=null) {
                        extendedFab.hide();
                    }
                    if (extendedFab2!=null) {
                        extendedFab2.hide();
                    }
                    break;
                case MotionEvent.ACTION_CANCEL:
                case MotionEvent.ACTION_UP:
                    if (fab!=null) {
                        fab.show();
                    }
                    if (fab2!=null) {
                        fab2.show();
                    }
                    if (fab3!=null) {
                        fab3.show();
                    }
                    if (extendedFab!=null) {
                        extendedFab.show();
                    }
                    if (extendedFab2!=null) {
                        extendedFab2.show();
                    }
                    break;
            }
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    public void setFabToAnimate(MyFloatingActionButton fab) {
        this.fab = fab;
    }
    public void setFab2ToAnimate(MyFloatingActionButton fab2) {
        this.fab2 = fab2;
    }
    public void setFab3ToAnimate(MyFloatingActionButton fab3) {
        this.fab3 = fab3;
    }

    public void setExtendedFabToAnimate(MyExtendedFloatingActionButton extendedFab) {
        this.extendedFab = extendedFab;
    }
    public void setExtendedFab2ToAnimate(MyExtendedFloatingActionButton extendedFab2) {
        this.extendedFab2 = extendedFab2;
    }

}
