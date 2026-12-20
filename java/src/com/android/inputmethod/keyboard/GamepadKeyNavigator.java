/*
 * Copyright (C) 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.inputmethod.keyboard;

import com.android.inputmethod.annotations.UsedForTesting;
import com.android.inputmethod.latin.common.Constants;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

public final class GamepadKeyNavigator {
    private static final long KEY_FLASH_DURATION = 120;

    private final MainKeyboardView mView;
    private KeyboardActionListener mListener = KeyboardActionListener.EMPTY_LISTENER;

    @Nullable
    private Key mFocusedKey;
    // A keyboard change puts the focus on the key closest to this point, where the last move aimed.
    private int mAnchorX;
    private int mAnchorY;

    @Nullable
    private Key mPressedKey;
    private int mPressedX;
    private int mPressedY;
    private boolean mPressedHasRepeated;
    private boolean mPressedIsLongPressed;

    @Nullable
    private MoreKeysKeyboardView mMoreKeysPanel;
    @Nullable
    private Key mMoreKeysSelectedKey;

    // The keys that are drawn pressed for a moment after a controller button input their code.
    private final ArrayList<Key> mFlashedKeys = new ArrayList<>();
    private final Runnable mEndKeyFlash = new Runnable() {
        @Override
        public void run() {
            endKeyFlash();
        }
    };

    GamepadKeyNavigator(final MainKeyboardView view) {
        mView = view;
    }

    void setKeyboardActionListener(final KeyboardActionListener listener) {
        mListener = listener;
    }

    @Nullable
    Key getFocusedKey() {
        return mFocusedKey;
    }

    public void move(final int dx, final int dy) {
        final Keyboard keyboard = mView.getKeyboard();
        if (keyboard == null || !mView.isShown()) {
            return;
        }
        if (isShowingMoreKeysPanel()) {
            final Key selected = mMoreKeysSelectedKey;
            if (selected != null) {
                selectMoreKey(neighborOf(mMoreKeysPanel.getKeyboard().getSortedKeys(), selected,
                        dx, dy, centerX(selected)));
            }
            return;
        }
        if (revealFocus(keyboard)) {
            return;
        }
        final Key next = neighborOf(keyboard.getSortedKeys(), mFocusedKey, dx, dy, mAnchorX);
        setFocus(next, dy != 0 /* keepAnchorX */);
    }

    public void selectDown(final int repeatCount) {
        final Keyboard keyboard = mView.getKeyboard();
        if (keyboard == null || !mView.isShown()) {
            return;
        }
        if (repeatCount > 0) {
            onSelectHeld(repeatCount);
            return;
        }
        if (isShowingMoreKeysPanel()) {
            commitMoreKey();
            return;
        }
        if (revealFocus(keyboard)) {
            return;
        }
        final Key key = mFocusedKey;
        if (key == null || !key.isEnabled()) {
            return;
        }
        mPressedKey = key;
        mPressedHasRepeated = false;
        mPressedIsLongPressed = false;
        // The listener takes a point in the view's coordinates, which is what a touch gives.
        mPressedX = centerX(key) - mView.getKeyX(0);
        mPressedY = centerY(key) - mView.getKeyY(0);
        mView.onKeyPressed(key, false /* withPreview */);
        mListener.onPressKey(key.getCode(), 0 /* repeatCount */, true /* isSinglePointer */);
    }

    public void selectUp() {
        final Key key = mPressedKey;
        if (key == null) {
            return;
        }
        mPressedKey = null;
        mView.onKeyReleased(key, false /* withAnimation */);
        if (!mPressedHasRepeated) {
            inputKey(key, false /* isKeyRepeat */);
        }
        mListener.onReleaseKey(key.getCode(), false /* withSliding */);
    }

    public void cancelPress() {
        final Key key = mPressedKey;
        if (key != null) {
            mPressedKey = null;
            mView.onKeyReleased(key, false /* withAnimation */);
        }
        endKeyFlash();
    }

    public void pressKey(final int code, final int repeatCount) {
        final Keyboard keyboard = mView.getKeyboard();
        if (keyboard == null || isShowingMoreKeysPanel()) {
            return;
        }
        final Key key = findKey(keyboard, code);
        if (key == null || !key.isEnabled()) {
            return;
        }
        // Caps lock has no key, so the listener gets the code and the shift key is drawn pressed.
        final int keyCode = (code == Constants.CODE_CAPSLOCK) ? code : key.getCode();
        // A controller button always toggles shift, so its presses must not count as a double tap.
        final boolean isShift = keyCode == Constants.CODE_SHIFT;
        if (isShift) {
            mView.cancelDoubleTapShiftKeyTimer();
        }
        mListener.onPressKey(keyCode, repeatCount, true /* isSinglePointer */);
        mListener.onCodeInput(keyCode, Constants.NOT_A_COORDINATE, Constants.NOT_A_COORDINATE,
                repeatCount > 0 /* isKeyRepeat */);
        mListener.onReleaseKey(keyCode, false /* withSliding */);
        if (isShift) {
            mView.cancelDoubleTapShiftKeyTimer();
        }
        // The press can replace the keyboard, so the key is looked up in the current keyboard.
        final Keyboard currentKeyboard = mView.getKeyboard();
        if (currentKeyboard != null) {
            flashKeys(currentKeyboard, findKey(currentKeyboard, code));
        }
    }

    /** @return whether the panel was open */
    public boolean closeMoreKeysPanel() {
        if (!isShowingMoreKeysPanel()) {
            return false;
        }
        final MoreKeysKeyboardView panel = mMoreKeysPanel;
        mMoreKeysPanel = null;
        mMoreKeysSelectedKey = null;
        // The keyboard of a panel is cached, so the selected key must not stay drawn pressed.
        panel.clearSelection();
        panel.dismissMoreKeysPanel();
        return true;
    }

    void onTouch() {
        closeMoreKeysPanel();
        cancelPress();
        if (mFocusedKey != null) {
            mFocusedKey = null;
            mView.invalidateAllKeys();
        }
    }

    void onKeyboardChanged() {
        closeMoreKeysPanel();
        endKeyFlash();
        if (mPressedKey != null) {
            // The press goes on, but the cached old keyboard must not keep the key drawn pressed.
            mPressedKey.onReleased();
        }
        final Keyboard keyboard = mView.getKeyboard();
        if (mFocusedKey != null && keyboard != null) {
            mFocusedKey = closestTo(keyboard.getSortedKeys(), mAnchorX, mAnchorY);
        }
    }

    private void onSelectHeld(final int repeatCount) {
        final Key key = mPressedKey;
        if (key == null) {
            return;
        }
        if (key.isRepeatable()) {
            mPressedHasRepeated = true;
            mListener.onPressKey(key.getCode(), repeatCount, true /* isSinglePointer */);
            inputKey(key, true /* isKeyRepeat */);
        } else if (!mPressedIsLongPressed && key.isLongPressEnabled()) {
            mPressedIsLongPressed = true;
            onLongPress(key);
        }
    }

    // Does what {@link PointerTracker#onLongPressed} does, except for a long press of space.
    private void onLongPress(@Nonnull final Key key) {
        if (key.getMoreKeys() == null) {
            return;
        }
        if (key.hasNoPanelAutoMoreKey()) {
            cancelPress();
            final int moreKeyCode = key.getMoreKeys()[0].mCode;
            mListener.onPressKey(moreKeyCode, 0 /* repeatCount */, true /* isSinglePointer */);
            mListener.onCodeInput(moreKeyCode, Constants.NOT_A_COORDINATE,
                    Constants.NOT_A_COORDINATE, false /* isKeyRepeat */);
            mListener.onReleaseKey(moreKeyCode, false /* withSliding */);
            return;
        }
        final MoreKeysKeyboardView panel = mView.showMoreKeysKeyboard(key, centerX(key));
        if (panel == null) {
            return;
        }
        cancelPress();
        mMoreKeysPanel = panel;
        final Keyboard moreKeysKeyboard = panel.getKeyboard();
        // A touch starts on the key at this point, so the selection starts on the same key.
        final int defaultX = ((MoreKeysKeyboard)moreKeysKeyboard).getDefaultCoordX();
        selectMoreKey(closestTo(moreKeysKeyboard.getSortedKeys(), defaultX,
                moreKeysKeyboard.mOccupiedHeight));
    }

    private boolean isShowingMoreKeysPanel() {
        // A touch can have dismissed the panel.
        if (mMoreKeysPanel != null && !mMoreKeysPanel.isShowingInParent()) {
            mMoreKeysPanel = null;
            mMoreKeysSelectedKey = null;
        }
        return mMoreKeysPanel != null;
    }

    private void selectMoreKey(@Nullable final Key key) {
        final MoreKeysKeyboardView panel = mMoreKeysPanel;
        if (panel == null || key == null) {
            return;
        }
        mMoreKeysSelectedKey = key;
        panel.selectKey(key);
    }

    private void commitMoreKey() {
        final MoreKeysKeyboardView panel = mMoreKeysPanel;
        mMoreKeysPanel = null;
        mMoreKeysSelectedKey = null;
        if (panel == null) {
            return;
        }
        panel.inputSelectedKey();
        panel.dismissMoreKeysPanel();
    }

    // Sends what {@link PointerTracker} sends for a touch on the key.
    private void inputKey(@Nonnull final Key key, final boolean isKeyRepeat) {
        final int code = key.getCode();
        final Keyboard keyboard = mView.getKeyboard();
        if (code == Constants.CODE_OUTPUT_TEXT) {
            mListener.onTextInput(key.getOutputText());
        } else if (code != Constants.CODE_UNSPECIFIED) {
            if (keyboard != null && keyboard.hasProximityCharsCorrection(code)) {
                mListener.onCodeInput(code, mPressedX, mPressedY, isKeyRepeat);
            } else {
                mListener.onCodeInput(code, Constants.NOT_A_COORDINATE,
                        Constants.NOT_A_COORDINATE, isKeyRepeat);
            }
        }
    }

    @Nullable
    private static Key findKey(@Nonnull final Keyboard keyboard, final int code) {
        if (code == Constants.CODE_CAPSLOCK) {
            // Caps lock is drawn on the shift key, which only the alphabet keyboards have.
            return keyboard.getKey(Constants.CODE_SHIFT);
        }
        if (code == Constants.CODE_ENTER) {
            for (final Key key : keyboard.getSortedKeys()) {
                if (key.isActionKey()) {
                    return key;
                }
            }
        }
        final Key key = keyboard.getKey(code);
        if (key == null && code == Constants.CODE_SHIFT) {
            // The symbols keyboards have the key that switches between them in the place of shift.
            return keyboard.getKey(Constants.CODE_SYMBOL_SHIFT);
        }
        return key;
    }

    // A wide keyboard has two shift keys, and a controller button presses both alike.
    private void flashKeys(@Nonnull final Keyboard keyboard, @Nullable final Key key) {
        if (key == null) {
            return;
        }
        if (mFlashedKeys.isEmpty() || mFlashedKeys.get(0).getCode() != key.getCode()) {
            endKeyFlash();
            for (final Key other : keyboard.getSortedKeys()) {
                if (other.getCode() == key.getCode()) {
                    mFlashedKeys.add(other);
                    mView.onKeyPressed(other, false /* withPreview */);
                }
            }
        }
        mView.removeCallbacks(mEndKeyFlash);
        // Each repeat of a held button postpones the end, so the keys stay pressed during repeats.
        mView.postDelayed(mEndKeyFlash, KEY_FLASH_DURATION);
    }

    private void endKeyFlash() {
        mView.removeCallbacks(mEndKeyFlash);
        for (final Key key : mFlashedKeys) {
            mView.onKeyReleased(key, false /* withAnimation */);
        }
        mFlashedKeys.clear();
    }

    /** @return true if the focus was hidden: the input that shows the focus does nothing else */
    private boolean revealFocus(@Nonnull final Keyboard keyboard) {
        if (mFocusedKey != null && keyboard.hasKey(mFocusedKey)) {
            return false;
        }
        setFocus(closestTo(keyboard.getSortedKeys(), keyboard.mOccupiedWidth / 2,
                keyboard.mOccupiedHeight / 2), false /* keepAnchorX */);
        return true;
    }

    private void setFocus(@Nullable final Key key, final boolean keepAnchorX) {
        mFocusedKey = key;
        if (key != null) {
            mAnchorY = centerY(key);
            if (!keepAnchorX) {
                mAnchorX = centerX(key);
            }
        }
        // The focus is drawn outside its key, so the keys beside the old and new key are redrawn.
        mView.invalidateAllKeys();
    }

    private static int centerX(@Nonnull final Key key) {
        return key.getX() + key.getWidth() / 2;
    }

    private static int centerY(@Nonnull final Key key) {
        return key.getY() + key.getHeight() / 2;
    }

    /** Vertical moves that keep one anchorX return the focus to its column after a wide key. */
    @UsedForTesting
    @Nullable
    static Key neighborOf(@Nonnull final List<Key> keys, @Nullable final Key from,
            final int dx, final int dy, final int anchorX) {
        if (from == null) {
            return null;
        }
        if (dy == 0) {
            final List<Key> row = rowAt(keys, from.getY());
            final int index = row.indexOf(from);
            return (index < 0) ? from : row.get(Math.floorMod(index + dx, row.size()));
        }
        final TreeSet<Integer> rows = new TreeSet<>();
        for (final Key key : keys) {
            if (!key.isSpacer()) {
                rows.add(key.getY());
            }
        }
        final List<Integer> rowYs = new ArrayList<>(rows);
        final int index = rowYs.indexOf(from.getY());
        if (index < 0) {
            return from;
        }
        return closestInRow(keys, rowYs.get(Math.floorMod(index + dy, rowYs.size())), anchorX);
    }

    /** Picks a key the way a vertical move does, so the point a move aimed for leads to its key. */
    @UsedForTesting
    @Nullable
    static Key closestTo(@Nonnull final List<Key> keys, final int x, final int y) {
        Key closest = null;
        for (final Key key : keys) {
            if (!key.isSpacer() && (closest == null
                    || Math.abs(centerY(key) - y) < Math.abs(centerY(closest) - y))) {
                closest = key;
            }
        }
        return (closest == null) ? null : closestInRow(keys, closest.getY(), x);
    }

    @Nullable
    private static Key closestInRow(@Nonnull final List<Key> keys, final int rowY, final int x) {
        Key closest = null;
        int closestDistance = Integer.MAX_VALUE;
        for (final Key key : rowAt(keys, rowY)) {
            final int distance;
            if (x < key.getX()) {
                distance = key.getX() - x;
            } else if (x > key.getX() + key.getWidth()) {
                distance = x - (key.getX() + key.getWidth());
            } else {
                distance = 0;
            }
            if (distance < closestDistance) {
                closest = key;
                closestDistance = distance;
            }
        }
        return closest;
    }

    @Nonnull
    private static List<Key> rowAt(@Nonnull final List<Key> keys, final int rowY) {
        final ArrayList<Key> row = new ArrayList<>();
        for (final Key key : keys) {
            if (!key.isSpacer() && key.getY() == rowY) {
                row.add(key);
            }
        }
        row.sort((a, b) -> Integer.compare(a.getX(), b.getX()));
        return row;
    }
}
