/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.inputmethod.latin.suggestions;

import static org.junit.Assert.assertEquals;

import androidx.test.filters.SmallTest;
import androidx.test.runner.AndroidJUnit4;

import org.junit.Test;
import org.junit.runner.RunWith;

@SmallTest
@RunWith(AndroidJUnit4.class)
public class SuggestionSelectionTests {
    @Test
    public void testSelectionMovesWithinStrip() {
        assertEquals(0, SuggestionStripView.moveSelection(1, -1, 3));
        assertEquals(2, SuggestionStripView.moveSelection(1, 1, 3));
    }

    @Test
    public void testSelectionStopsAtStripEdges() {
        assertEquals(0, SuggestionStripView.moveSelection(0, -1, 3));
        assertEquals(2, SuggestionStripView.moveSelection(2, 1, 3));
    }

    @Test
    public void testSelectionEndsWhenStripIsEmpty() {
        assertEquals(SuggestionStripView.NO_SELECTION,
                SuggestionStripView.moveSelection(1, 1, 0));
    }

    @Test
    public void testNoSelectionStaysUnselected() {
        assertEquals(SuggestionStripView.NO_SELECTION,
                SuggestionStripView.moveSelection(SuggestionStripView.NO_SELECTION, 1, 3));
    }
}
