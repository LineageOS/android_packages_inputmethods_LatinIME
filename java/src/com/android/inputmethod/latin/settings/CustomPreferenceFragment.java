/*
 * Copyright (C) 2020 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.inputmethod.latin.settings;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.preference.Preference;
import androidx.preference.PreferenceCategory;
import androidx.preference.PreferenceDialogFragmentCompat;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.PreferenceGroupAdapter;
import androidx.preference.PreferenceScreen;
import androidx.preference.PreferenceViewHolder;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.AppBarLayout;
import com.google.android.material.color.MaterialColors;

public abstract class CustomPreferenceFragment extends PreferenceFragmentCompat {
    private static final String DIALOG_FRAGMENT_TAG = "CustomPreferenceFragment.DIALOG";

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
    }

    @Override
    public void onViewCreated(@NonNull final View view, final Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        final AppBarLayout appBarLayout = getAppBarLayout();
        if (appBarLayout != null) {
            // Collapsed, as in Settings; pulling down at the top expands the title.
            appBarLayout.setExpanded(false, false);
            appBarLayout.setLiftOnScrollTargetView(getListView());
        }
    }

    @Override
    public void onDestroyView() {
        final AppBarLayout appBarLayout = getAppBarLayout();
        if (appBarLayout != null) {
            appBarLayout.setLiftOnScrollTargetView(null);
        }
        super.onDestroyView();
    }

    @NonNull
    @Override
    public RecyclerView onCreateRecyclerView(@NonNull final LayoutInflater inflater,
            @NonNull final ViewGroup parent, final Bundle savedInstanceState) {
        final RecyclerView recyclerView =
                super.onCreateRecyclerView(inflater, parent, savedInstanceState);
        recyclerView.setClipToPadding(false);
        recyclerView.setVerticalScrollBarEnabled(false);
        final int top = dp(recyclerView.getContext(), 8);
        final int bottom = dp(recyclerView.getContext(), 16);
        ViewCompat.setOnApplyWindowInsetsListener(recyclerView, (v, windowInsets) -> {
            final Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(insets.left, top, insets.right, insets.bottom + bottom);
            return windowInsets;
        });
        return recyclerView;
    }

    /**
     * Draws preferences as Material 3 Expressive cards: each run of preferences
     * between categories is one group, rounded at its ends, with a small gap
     * between rows. A preference without an icon starts its text at the card's
     * padding instead of after an empty icon column.
     */
    @NonNull
    @Override
    @SuppressLint("RestrictedApi")
    protected RecyclerView.Adapter<?> onCreateAdapter(
            @NonNull final PreferenceScreen preferenceScreen) {
        return new PreferenceGroupAdapter(preferenceScreen) {
            @Override
            public void onBindViewHolder(@NonNull final PreferenceViewHolder holder,
                    final int position) {
                super.onBindViewHolder(holder, position);
                final Preference pref = getItem(position);
                if (!isCard(pref)) {
                    holder.itemView.setBackground(null);
                    return;
                }
                holder.itemView.setBackground(createCardBackground(holder.itemView.getContext(),
                        position > 0 && isCard(getItem(position - 1)),
                        position + 1 < getItemCount() && isCard(getItem(position + 1))));
                View iconFrame = holder.findViewById(androidx.preference.R.id.icon_frame);
                if (iconFrame == null) iconFrame = holder.findViewById(android.R.id.icon_frame);
                if (iconFrame != null && pref.getIcon() == null) {
                    iconFrame.setVisibility(View.GONE);
                }
            }
        };
    }

    protected boolean isCard(final Preference pref) {
        return pref != null && !(pref instanceof PreferenceCategory);
    }

    private static Drawable createCardBackground(final Context context,
            final boolean joinsPrevious, final boolean joinsNext) {
        final float outer = dp(context, 20);
        final float inner = dp(context, 4);
        final float top = joinsPrevious ? inner : outer;
        final float bottom = joinsNext ? inner : outer;
        final float[] radii = { top, top, top, top, bottom, bottom, bottom, bottom };
        final GradientDrawable card = new GradientDrawable();
        card.setCornerRadii(radii);
        card.setColor(MaterialColors.getColor(context,
                com.google.android.material.R.attr.colorSurfaceBright, Color.TRANSPARENT));
        final GradientDrawable mask = new GradientDrawable();
        mask.setCornerRadii(radii);
        mask.setColor(Color.WHITE);
        final RippleDrawable ripple = new RippleDrawable(ColorStateList.valueOf(
                MaterialColors.getColor(context, android.R.attr.colorControlHighlight,
                        Color.TRANSPARENT)), card, mask);
        // Half the 2dp gap between rows on each side.
        final int side = dp(context, 16);
        final int gap = dp(context, 1);
        return new InsetDrawable(ripple, side, gap, side, gap);
    }

    private static int dp(final Context context, final int dp) {
        return Math.round(dp * context.getResources().getDisplayMetrics().density);
    }

    @Override
    public void onDisplayPreferenceDialog(@NonNull final Preference preference) {
        if (preference instanceof SeekBarDialogPreference) {
            showPreferenceDialog(SeekBarDialogPreference.SeekBarDialogFragment.newInstance(
                    preference.getKey()));
        } else if (preference instanceof CustomInputStylePreference) {
            showPreferenceDialog(CustomInputStylePreference.CustomInputStyleDialogFragment
                    .newInstance(preference.getKey()));
        } else {
            super.onDisplayPreferenceDialog(preference);
        }
    }

    @SuppressWarnings("deprecation")
    private void showPreferenceDialog(final PreferenceDialogFragmentCompat dialogFragment) {
        if (getParentFragmentManager().findFragmentByTag(DIALOG_FRAGMENT_TAG) != null) {
            return;
        }
        dialogFragment.setTargetFragment(this, 0);
        dialogFragment.show(getParentFragmentManager(), DIALOG_FRAGMENT_TAG);
    }

    private AppBarLayout getAppBarLayout() {
        return getActivity() instanceof SettingsBaseActivity
                ? ((SettingsBaseActivity) getActivity()).getAppBarLayout() : null;
    }
}
