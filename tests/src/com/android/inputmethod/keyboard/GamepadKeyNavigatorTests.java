/*
 * Copyright (C) 2026 The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.inputmethod.keyboard;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import androidx.test.filters.SmallTest;
import androidx.test.runner.AndroidJUnit4;

import com.android.inputmethod.keyboard.internal.KeyboardIconsSet;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@SmallTest
@RunWith(AndroidJUnit4.class)
public class GamepadKeyNavigatorTests {
    private static final int KEY_SIZE = 10;

    // The second row starts half a key in, as the second row of a QWERTY keyboard does.
    private final Key mQ = key("q", 0, 0);
    private final Key mW = key("w", 10, 0);
    private final Key mE = key("e", 20, 0);
    private final Key mR = key("r", 30, 0);
    private final Key mT = key("t", 40, 0);
    private final Key mA = key("a", 5, 10);
    private final Key mS = key("s", 15, 10);
    private final Key mD = key("d", 25, 10);
    private final Key mF = key("f", 35, 10);
    private final Key mZ = key("z", 0, 20);
    private final Key mX = key("x", 10, 20);
    private final Key mC = key("c", 20, 20);
    private final Key mV = key("v", 30, 20);
    private final Key mB = key("b", 40, 20);
    private final Key mSpace = key(" ", 10, 30, 30);
    private final List<Key> mStaggered = Arrays.asList(
            mQ, mW, mE, mR, mT, mA, mS, mD, mF, mZ, mX, mC, mV, mB, mSpace);

    private static Key key(final String label, final int x, final int y) {
        return key(label, x, y, KEY_SIZE);
    }

    private static Key key(final String label, final int x, final int y, final int width) {
        return new Key(label, KeyboardIconsSet.ICON_UNDEFINED, label.codePointAt(0),
                null /* outputText */, null /* hintLabel */, 0 /* labelFlags */,
                Key.BACKGROUND_TYPE_NORMAL, x, y, width, KEY_SIZE, 0 /* horizontalGap */,
                0 /* verticalGap */);
    }

    private static int centerX(final Key key) {
        return key.getX() + key.getWidth() / 2;
    }

    private static int centerY(final Key key) {
        return key.getY() + key.getHeight() / 2;
    }

    @Test
    public void testHorizontalMoveGoesToTheNextKeyOfTheRow() {
        assertSame(mE, GamepadKeyNavigator.neighborOf(mStaggered, mW, 1, 0, centerX(mW)));
        assertSame(mQ, GamepadKeyNavigator.neighborOf(mStaggered, mW, -1, 0, centerX(mW)));
    }

    @Test
    public void testHorizontalMoveWrapsAtTheEndsOfTheRow() {
        assertSame(mQ, GamepadKeyNavigator.neighborOf(mStaggered, mT, 1, 0, centerX(mT)));
        assertSame(mT, GamepadKeyNavigator.neighborOf(mStaggered, mQ, -1, 0, centerX(mQ)));
        assertSame(mSpace, GamepadKeyNavigator.neighborOf(mStaggered, mSpace, 1, 0, 0));
    }

    @Test
    public void testVerticalMoveGoesToTheKeyAtAnchorX() {
        assertSame(mA, GamepadKeyNavigator.neighborOf(mStaggered, mQ, 0, 1, centerX(mA)));
        assertSame(mF, GamepadKeyNavigator.neighborOf(mStaggered, mQ, 0, 1, centerX(mF)));
        assertSame(mV, GamepadKeyNavigator.neighborOf(mStaggered, mF, 0, 1, centerX(mV)));
        assertSame(mW, GamepadKeyNavigator.neighborOf(mStaggered, mS, 0, -1, centerX(mW)));
    }

    @Test
    public void testVerticalMoveGoesToTheClosestKeyIfNoKeyIsAtAnchorX() {
        assertSame(mA, GamepadKeyNavigator.neighborOf(mStaggered, mQ, 0, 1, 0));
        assertSame(mSpace, GamepadKeyNavigator.neighborOf(mStaggered, mB, 0, 1, centerX(mB)));
    }

    @Test
    public void testVerticalMoveWrapsAtTheTopAndTheBottom() {
        assertSame(mSpace, GamepadKeyNavigator.neighborOf(mStaggered, mE, 0, -1, centerX(mE)));
        assertSame(mE, GamepadKeyNavigator.neighborOf(mStaggered, mSpace, 0, 1, centerX(mE)));
    }

    @Test
    public void testVerticalMovesWithOneAnchorXReturnToTheKeyTheyStartedFrom() {
        for (final Key start : mStaggered) {
            final int anchorX = centerX(start);
            Key key = start;
            for (int row = 0; row < 4; row++) {
                key = GamepadKeyNavigator.neighborOf(mStaggered, key, 0, 1, anchorX);
            }
            assertSame(start, key);
        }
    }

    @Test
    public void testClosestToTheCenterOfAKeyIsThatKey() {
        for (final Key key : mStaggered) {
            assertSame(key, GamepadKeyNavigator.closestTo(mStaggered, centerX(key), centerY(key)));
        }
    }

    @Test
    public void testClosestToAPointOutsideEveryKeyIsTheClosestKeyOfTheClosestRow() {
        assertSame(mQ, GamepadKeyNavigator.closestTo(mStaggered, -100, -100));
        assertSame(mSpace, GamepadKeyNavigator.closestTo(mStaggered, 100, 100));
        assertSame(mF, GamepadKeyNavigator.closestTo(mStaggered, 100, centerY(mF)));
    }

    @Test
    public void testClosestToThePointAMoveAimedForIsTheKeyTheMoveReached() {
        for (final Key start : mStaggered) {
            for (final Key aim : mStaggered) {
                final int anchorX = centerX(aim);
                final Key reached =
                        GamepadKeyNavigator.neighborOf(mStaggered, start, 0, 1, anchorX);
                assertSame(reached,
                        GamepadKeyNavigator.closestTo(mStaggered, anchorX, centerY(reached)));
            }
        }
    }

    @Test
    public void testNoKeys() {
        final List<Key> noKeys = new ArrayList<>();
        assertNull(GamepadKeyNavigator.closestTo(noKeys, 0, 0));
        assertNull(GamepadKeyNavigator.neighborOf(noKeys, null, 1, 0, 0));
    }
}
