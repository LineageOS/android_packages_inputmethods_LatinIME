/*
 * Copyright (C) 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.inputmethod.keyboard;

import static org.junit.Assert.assertEquals;

import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;

import androidx.test.filters.SmallTest;
import androidx.test.runner.AndroidJUnit4;

import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@SmallTest
@RunWith(AndroidJUnit4.class)
public class GamepadInputHandlerTests {
    private static final String RIGHT = "1,0";
    private static final String DOWN = "0,1";

    private final List<String> mMoves = new ArrayList<>();
    private final GamepadInputHandler mHandler = new GamepadInputHandler(
            new GamepadInputHandler.Listener() {
                @Override
                public void onMove(final int dx, final int dy) {
                    mMoves.add(dx + "," + dy);
                }

                @Override
                public void onSelectDown(final int repeatCount) {}

                @Override
                public void onSelectUp() {}

                @Override
                public void onBack() {}

                @Override
                public void onKey(final int code, final int repeatCount) {}

                @Override
                public void onMoveCursor(final boolean right) {}
            });

    // The handler repeats a move while the hat is pressed.
    @After
    public void tearDown() {
        mHandler.reset();
    }

    private void key(final int action, final int keyCode, final int repeatCount) {
        final KeyEvent event = new KeyEvent(0 /* downTime */, 0 /* eventTime */, action, keyCode,
                repeatCount, 0 /* metaState */, 0 /* deviceId */, 0 /* scancode */, 0 /* flags */,
                InputDevice.SOURCE_GAMEPAD);
        if (action == KeyEvent.ACTION_DOWN) {
            mHandler.onKeyDown(event, true /* isKeyboardShown */);
        } else {
            mHandler.onKeyUp(event);
        }
    }

    private void keyDown(final int keyCode) {
        key(KeyEvent.ACTION_DOWN, keyCode, 0 /* repeatCount */);
    }

    private void keyUp(final int keyCode) {
        key(KeyEvent.ACTION_UP, keyCode, 0 /* repeatCount */);
    }

    private void hat(final float x, final float y) {
        final MotionEvent.PointerProperties[] properties = {new MotionEvent.PointerProperties()};
        final MotionEvent.PointerCoords[] coords = {new MotionEvent.PointerCoords()};
        coords[0].setAxisValue(MotionEvent.AXIS_HAT_X, x);
        coords[0].setAxisValue(MotionEvent.AXIS_HAT_Y, y);
        final MotionEvent event = MotionEvent.obtain(0 /* downTime */, 0 /* eventTime */,
                MotionEvent.ACTION_MOVE, 1 /* pointerCount */, properties, coords,
                0 /* metaState */, 0 /* buttonState */, 1.0f /* xPrecision */,
                1.0f /* yPrecision */, 0 /* deviceId */, 0 /* edgeFlags */,
                InputDevice.SOURCE_JOYSTICK, 0 /* flags */);
        mHandler.onGenericMotionEvent(event, true /* isKeyboardShown */);
        event.recycle();
    }

    private void assertMoves(final String... expected) {
        assertEquals(Arrays.asList(expected), mMoves);
    }

    @Test
    public void testDpadKeyMovesOnce() {
        keyDown(KeyEvent.KEYCODE_DPAD_RIGHT);
        keyUp(KeyEvent.KEYCODE_DPAD_RIGHT);
        assertMoves(RIGHT);
    }

    @Test
    public void testHatMovesOnce() {
        hat(1.0f, 0.0f);
        hat(0.0f, 0.0f);
        assertMoves(RIGHT);
    }

    @Test
    public void testKeyThenHatOfOnePressMovesOnce() {
        keyDown(KeyEvent.KEYCODE_DPAD_RIGHT);
        hat(1.0f, 0.0f);
        keyUp(KeyEvent.KEYCODE_DPAD_RIGHT);
        hat(0.0f, 0.0f);
        assertMoves(RIGHT);
    }

    @Test
    public void testHatThenKeyOfOnePressMovesOnce() {
        hat(1.0f, 0.0f);
        keyDown(KeyEvent.KEYCODE_DPAD_RIGHT);
        hat(0.0f, 0.0f);
        keyUp(KeyEvent.KEYCODE_DPAD_RIGHT);
        assertMoves(RIGHT);
    }

    @Test
    public void testKeyRepeatsMoveWhileHatOfTheSamePressIsIgnored() {
        keyDown(KeyEvent.KEYCODE_DPAD_RIGHT);
        hat(1.0f, 0.0f);
        key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT, 1 /* repeatCount */);
        key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT, 2 /* repeatCount */);
        keyUp(KeyEvent.KEYCODE_DPAD_RIGHT);
        hat(0.0f, 0.0f);
        assertMoves(RIGHT, RIGHT, RIGHT);
    }

    @Test
    public void testKeyRepeatsAreIgnoredWhileHatIsPressedFirst() {
        hat(1.0f, 0.0f);
        keyDown(KeyEvent.KEYCODE_DPAD_RIGHT);
        key(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT, 1 /* repeatCount */);
        hat(0.0f, 0.0f);
        keyUp(KeyEvent.KEYCODE_DPAD_RIGHT);
        assertMoves(RIGHT);
    }

    @Test
    public void testEachFormMovesAgainAfterAPressOfBoth() {
        keyDown(KeyEvent.KEYCODE_DPAD_RIGHT);
        hat(1.0f, 0.0f);
        keyUp(KeyEvent.KEYCODE_DPAD_RIGHT);
        hat(0.0f, 0.0f);
        hat(0.0f, 1.0f);
        hat(0.0f, 0.0f);
        keyDown(KeyEvent.KEYCODE_DPAD_DOWN);
        keyUp(KeyEvent.KEYCODE_DPAD_DOWN);
        assertMoves(RIGHT, DOWN, DOWN);
    }

    @Test
    public void testHatMovesAfterResetWithDpadKeyDown() {
        keyDown(KeyEvent.KEYCODE_DPAD_RIGHT);
        mHandler.reset();
        hat(0.0f, 1.0f);
        hat(0.0f, 0.0f);
        assertMoves(RIGHT, DOWN);
    }
}
