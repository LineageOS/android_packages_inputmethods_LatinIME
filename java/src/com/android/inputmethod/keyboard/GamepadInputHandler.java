/*
 * Copyright (C) 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.inputmethod.keyboard;

import android.os.Handler;
import android.os.Looper;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;

import com.android.inputmethod.latin.common.Constants;

import java.util.HashSet;

/** The buttons that LeanbackIME, AOSP's Android TV keyboard, handles do what LeanbackIME does. */
public final class GamepadInputHandler {
    public interface Listener {
        /** Exactly one of {@code dx} and {@code dy} is non-zero. */
        void onMove(int dx, int dy);

        void onSelectDown(int repeatCount);

        void onSelectUp();

        void onBack();

        void onKey(int code, int repeatCount);

        void onMoveCursor(boolean right);
    }

    private static final float STICK_THRESHOLD = 0.5f;
    private static final float TRIGGER_PRESS_THRESHOLD = 0.6f;
    private static final float TRIGGER_RELEASE_THRESHOLD = 0.3f;
    private static final long MOVE_REPEAT_DELAY = 400;
    private static final long MOVE_REPEAT_INTERVAL = 120;

    // A controller reports a trigger as a button, as an axis or as both, so the two count as one.
    private final class Trigger {
        private final int mCode;
        private boolean mButtonDown;
        private boolean mAxisDown;

        Trigger(final int code) {
            mCode = code;
        }

        void setButton(final boolean down) {
            final boolean wasDown = mButtonDown || mAxisDown;
            mButtonDown = down;
            fireIfPressed(wasDown);
        }

        void setAxis(final float value) {
            final boolean wasDown = mButtonDown || mAxisDown;
            mAxisDown = value > (mAxisDown ? TRIGGER_RELEASE_THRESHOLD : TRIGGER_PRESS_THRESHOLD);
            fireIfPressed(wasDown);
        }

        void reset() {
            mButtonDown = false;
            mAxisDown = false;
        }

        private void fireIfPressed(final boolean wasDown) {
            if (!wasDown && (mButtonDown || mAxisDown)) {
                mListener.onKey(mCode, 0 /* repeatCount */);
            }
        }
    }

    private final Listener mListener;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final HashSet<Integer> mHeldKeyCodes = new HashSet<>();
    private final Trigger mLeftTrigger = new Trigger(Constants.CODE_SHIFT);
    private int mStickX;
    private int mStickY;
    // A controller can report one press of its D-pad as both a key and a hat direction. The one
    // that is pressed first moves the focus and the other is ignored until the first is released.
    private int mDpadKeysDown;
    private boolean mHatPressed;

    private final Runnable mRepeatMove = new Runnable() {
        @Override
        public void run() {
            mListener.onMove(mStickX, mStickY);
            mHandler.postDelayed(this, MOVE_REPEAT_INTERVAL);
        }
    };

    public GamepadInputHandler(final Listener listener) {
        mListener = listener;
    }

    public boolean onKeyDown(final KeyEvent event, final boolean isKeyboardShown) {
        if (!isFromGamepad(event)) {
            return false;
        }
        final int keyCode = event.getKeyCode();
        if (!mHeldKeyCodes.contains(keyCode)) {
            // The app keeps a button that was down before the keyboard opened.
            if (!isKeyboardShown || event.getRepeatCount() != 0 || !isGamepadKey(event)) {
                return false;
            }
            mHeldKeyCodes.add(keyCode);
        }
        if (isKeyboardShown) {
            handleKeyDown(keyCode, event.getRepeatCount());
        }
        return true;
    }

    public boolean onKeyUp(final KeyEvent event) {
        if (!isFromGamepad(event)) {
            return false;
        }
        final int keyCode = event.getKeyCode();
        // The app must not get the release of a press that the keyboard consumed.
        if (!mHeldKeyCodes.remove(keyCode)) {
            return false;
        }
        switch (keyCode) {
        case KeyEvent.KEYCODE_DPAD_UP:
        case KeyEvent.KEYCODE_DPAD_DOWN:
        case KeyEvent.KEYCODE_DPAD_LEFT:
        case KeyEvent.KEYCODE_DPAD_RIGHT:
            mDpadKeysDown = Math.max(0, mDpadKeysDown - 1);
            break;
        case KeyEvent.KEYCODE_DPAD_CENTER:
        case KeyEvent.KEYCODE_BUTTON_A:
            mListener.onSelectUp();
            break;
        case KeyEvent.KEYCODE_BUTTON_L2:
            mLeftTrigger.setButton(false);
            break;
        }
        return true;
    }

    public boolean onGenericMotionEvent(final MotionEvent event, final boolean isKeyboardShown) {
        if (!isKeyboardShown || !event.isFromSource(InputDevice.SOURCE_JOYSTICK)
                || event.getActionMasked() != MotionEvent.ACTION_MOVE) {
            return false;
        }
        updateStick(event);
        mLeftTrigger.setAxis(Math.max(event.getAxisValue(MotionEvent.AXIS_LTRIGGER),
                event.getAxisValue(MotionEvent.AXIS_BRAKE)));
        return true;
    }

    public void reset() {
        mHandler.removeCallbacks(mRepeatMove);
        mStickX = 0;
        mStickY = 0;
        mDpadKeysDown = 0;
        mHatPressed = false;
        mLeftTrigger.reset();
    }

    private static boolean isFromGamepad(final KeyEvent event) {
        return event.isFromSource(InputDevice.SOURCE_GAMEPAD)
                || event.isFromSource(InputDevice.SOURCE_JOYSTICK);
    }

    private static boolean isGamepadKey(final KeyEvent event) {
        // The system sends a fallback key for a button that nothing handled, which must not act.
        if ((event.getFlags() & KeyEvent.FLAG_FALLBACK) != 0) {
            return false;
        }
        switch (event.getKeyCode()) {
        case KeyEvent.KEYCODE_DPAD_UP:
        case KeyEvent.KEYCODE_DPAD_DOWN:
        case KeyEvent.KEYCODE_DPAD_LEFT:
        case KeyEvent.KEYCODE_DPAD_RIGHT:
        case KeyEvent.KEYCODE_DPAD_CENTER:
        case KeyEvent.KEYCODE_BUTTON_A:
        case KeyEvent.KEYCODE_BUTTON_B:
        case KeyEvent.KEYCODE_BUTTON_X:
        case KeyEvent.KEYCODE_BUTTON_Y:
        case KeyEvent.KEYCODE_BUTTON_L1:
        case KeyEvent.KEYCODE_BUTTON_R1:
        case KeyEvent.KEYCODE_BUTTON_L2:
        case KeyEvent.KEYCODE_BUTTON_THUMBL:
        case KeyEvent.KEYCODE_BUTTON_THUMBR:
        case KeyEvent.KEYCODE_BUTTON_START:
            return true;
        default:
            return false;
        }
    }

    private void handleKeyDown(final int keyCode, final int repeatCount) {
        final boolean isRepeat = repeatCount > 0;
        switch (keyCode) {
        case KeyEvent.KEYCODE_DPAD_UP:
            moveByDpadKey(0, -1, isRepeat);
            break;
        case KeyEvent.KEYCODE_DPAD_DOWN:
            moveByDpadKey(0, 1, isRepeat);
            break;
        case KeyEvent.KEYCODE_DPAD_LEFT:
            moveByDpadKey(-1, 0, isRepeat);
            break;
        case KeyEvent.KEYCODE_DPAD_RIGHT:
            moveByDpadKey(1, 0, isRepeat);
            break;
        case KeyEvent.KEYCODE_DPAD_CENTER:
        case KeyEvent.KEYCODE_BUTTON_A:
            mListener.onSelectDown(repeatCount);
            break;
        case KeyEvent.KEYCODE_BUTTON_B:
            if (!isRepeat) {
                mListener.onBack();
            }
            break;
        case KeyEvent.KEYCODE_BUTTON_X:
            mListener.onKey(Constants.CODE_DELETE, repeatCount);
            break;
        case KeyEvent.KEYCODE_BUTTON_Y:
            if (!isRepeat) {
                mListener.onKey(Constants.CODE_SPACE, 0 /* repeatCount */);
            }
            break;
        case KeyEvent.KEYCODE_BUTTON_L1:
            mListener.onMoveCursor(false /* right */);
            break;
        case KeyEvent.KEYCODE_BUTTON_R1:
            mListener.onMoveCursor(true /* right */);
            break;
        case KeyEvent.KEYCODE_BUTTON_L2:
            mLeftTrigger.setButton(true);
            break;
        case KeyEvent.KEYCODE_BUTTON_START:
            if (!isRepeat) {
                mListener.onKey(Constants.CODE_ENTER, 0 /* repeatCount */);
            }
            break;
        case KeyEvent.KEYCODE_BUTTON_THUMBL:
            if (!isRepeat) {
                mListener.onKey(Constants.CODE_SWITCH_ALPHA_SYMBOL, 0 /* repeatCount */);
            }
            break;
        case KeyEvent.KEYCODE_BUTTON_THUMBR:
            if (!isRepeat) {
                mListener.onKey(Constants.CODE_CAPSLOCK, 0 /* repeatCount */);
            }
            break;
        }
    }

    private void moveByDpadKey(final int dx, final int dy, final boolean isRepeat) {
        if (!isRepeat) {
            mDpadKeysDown++;
        }
        if (!mHatPressed) {
            mListener.onMove(dx, dy);
        }
    }

    private void updateStick(final MotionEvent event) {
        float x = 0.0f;
        float y = 0.0f;
        if (mHatPressed || mDpadKeysDown == 0) {
            x = event.getAxisValue(MotionEvent.AXIS_HAT_X);
            y = event.getAxisValue(MotionEvent.AXIS_HAT_Y);
        }
        mHatPressed = Math.max(Math.abs(x), Math.abs(y)) > STICK_THRESHOLD;
        if (!mHatPressed) {
            x = event.getAxisValue(MotionEvent.AXIS_X);
            y = event.getAxisValue(MotionEvent.AXIS_Y);
        }
        // Only the stronger axis counts, so a diagonal push moves the focus along one axis.
        final int newX = (Math.abs(x) >= Math.abs(y)) ? stickDirection(x) : 0;
        final int newY = (Math.abs(y) > Math.abs(x)) ? stickDirection(y) : 0;
        if (newX == mStickX && newY == mStickY) {
            return;
        }
        mStickX = newX;
        mStickY = newY;
        mHandler.removeCallbacks(mRepeatMove);
        if (newX != 0 || newY != 0) {
            mListener.onMove(newX, newY);
            mHandler.postDelayed(mRepeatMove, MOVE_REPEAT_DELAY);
        }
    }

    private static int stickDirection(final float value) {
        if (value > STICK_THRESHOLD) {
            return 1;
        }
        return (value < -STICK_THRESHOLD) ? -1 : 0;
    }
}
