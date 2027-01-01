/*
 * Copyright (C) 2015 The Android Open Source Project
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
package com.android.launcher3.allapps.search;

import android.graphics.Rect;
import android.os.SystemClock;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.style.SuggestionSpan;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;
import android.widget.TextView.OnEditorActionListener;

import com.android.launcher3.ExtendedEditText;
import com.android.launcher3.Utilities;
import com.android.launcher3.allapps.ActivityAllAppsContainerView;
import com.android.launcher3.allapps.BaseAllAppsAdapter.AdapterItem;
import com.android.launcher3.allapps.SearchRecyclerView;
import com.android.launcher3.model.data.AppInfo;
import com.android.launcher3.search.SearchAlgorithm;
import com.android.launcher3.search.SearchCallback;
import com.android.launcher3.views.ActivityContext;

/**
 * An interface to a search box that AllApps can command.
 */
public class AllAppsSearchBarController
        implements TextWatcher, OnEditorActionListener, ExtendedEditText.OnBackKeyListener,
        View.OnKeyListener, Runnable {

    // Allow an immediate Enter after the final keystroke to wait for the results layout.
    private static final long SUBMIT_TIMEOUT_MS = 500;
    private boolean mResultsReady;
    private long mSubmitDeadline;
    protected ActivityContext mLauncher;
    protected SearchCallback<AdapterItem> mCallback;
    protected ExtendedEditText mInput;
    protected String mQuery;
    private String[] mTextConversions;

    protected SearchAlgorithm<AdapterItem> mSearchAlgorithm;

    public void setVisibility(int visibility) {
        mInput.setVisibility(visibility);
    }

    /**
     * Sets the references to the apps model and the search result callback.
     */
    public final void initialize(
            SearchAlgorithm<AdapterItem> searchAlgorithm, ExtendedEditText input,
            ActivityContext launcher, SearchCallback<AdapterItem> callback) {
        mCallback = callback;
        mLauncher = launcher;

        mInput = input;
        mInput.addTextChangedListener(this);
        mInput.setOnEditorActionListener(this);
        mInput.setOnKeyListener(this);
        mInput.setOnBackKeyListener(this);
        mSearchAlgorithm = searchAlgorithm;
    }

    @Override
    public void beforeTextChanged(CharSequence charSequence, int i, int i1, int i2) {
        // Do nothing
    }

    @Override
    public void onTextChanged(CharSequence s, int start, int before, int count) {
        mTextConversions = extractTextConversions(s);
    }

    /**
     * Extract text conversions from composing text and send them for search.
     */
    public static String[] extractTextConversions(CharSequence text) {
        if (text instanceof SpannableStringBuilder) {
            SpannableStringBuilder spanned = (SpannableStringBuilder) text;
            SuggestionSpan[] suggestionSpans =
                spanned.getSpans(0, text.length(), SuggestionSpan.class);
            if (suggestionSpans != null && suggestionSpans.length > 0) {
                spanned.removeSpan(suggestionSpans[0]);
                return suggestionSpans[0].getSuggestions();
            }
        }
        return null;
    }

    @Override
    public void afterTextChanged(final Editable s) {
        invalidateResults();
        mQuery = Utilities.trim(s);
        if (mQuery.isEmpty()) {
            mCallback.clearSearchResult();
        } else {
            mSearchAlgorithm.cancel(false);
            mSearchAlgorithm.doSearch(mQuery, mTextConversions, mCallback);
        }
    }

    public void refreshSearchResult() {
        if (TextUtils.isEmpty(mQuery)) {
            return;
        }
        // If play store continues auto updating an app, we want to show partial result.
        mSearchAlgorithm.cancel(false);
        mSearchAlgorithm.doSearch(mQuery, mCallback);
    }

    public void invalidateResults() {
        mResultsReady = false;
        mSubmitDeadline = 0;
        mInput.removeCallbacks(this);
    }

    /** Ignore callbacks for a query the user already edited or cleared. */
    public boolean acceptSearchResults(String query) {
        if (query == null || !query.equals(Utilities.trim(mInput.getText()))) {
            return false;
        }
        // Zero-state history can render, but it cannot launch an app on Enter.
        mResultsReady = !query.isEmpty() && query.equals(mQuery);
        return true;
    }

    @Override
    public boolean onKey(View v, int keyCode, KeyEvent event) {
        return onEditorAction(mInput, EditorInfo.IME_NULL, event);
    }

    @Override
    public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
        if (event != null) {
            int code = event.getKeyCode();
            if ((code != KeyEvent.KEYCODE_ENTER && code != KeyEvent.KEYCODE_NUMPAD_ENTER)
                    || !event.hasNoModifiers()) {
                return false;
            }
            if (event.getAction() != KeyEvent.ACTION_DOWN || event.getRepeatCount() != 0
                    || event.isCanceled()) {
                return true;
            }
        } else if (actionId != EditorInfo.IME_ACTION_SEARCH && actionId != EditorInfo.IME_ACTION_GO
                && actionId != EditorInfo.IME_ACTION_DONE) {
            return false;
        }
        if (v != mInput || TextUtils.isEmpty(mQuery) || !mInput.isFocused()) {
            return false;
        }
        mInput.removeCallbacks(this);
        mSubmitDeadline = SystemClock.uptimeMillis() + SUBMIT_TIMEOUT_MS;
        run();
        return true;
    }

    @Override
    public void run() {
        if (SystemClock.uptimeMillis() >= mSubmitDeadline || !mInput.isFocused()
                || !mInput.hasWindowFocus() || !mInput.isShown()
                || !Utilities.trim(mInput.getText()).equals(mQuery)) {
            return;
        }
        ActivityAllAppsContainerView<?> apps = mLauncher.getAppsView();
        if (apps == null || apps.mSearchRecyclerView == null) {
            return;
        }
        SearchRecyclerView results = apps.mSearchRecyclerView;
        if (!mResultsReady || results.hasPendingAdapterUpdates() || !results.isShown()
                || results.getChildCount() == 0) {
            mInput.postOnAnimation(this);
            return;
        }

        // setSearchResults clears the highlight even if DiffUtil keeps the same bound row.
        // Only click a visible application in the current results, never a web or store action.
        View highlighted = apps.getMainAdapterProvider().getHighlightedItem();
        View candidate = null;
        boolean fadingIn = false;
        int bestPosition = Integer.MAX_VALUE;
        Rect visible = new Rect();
        for (int i = 0; i < results.getChildCount(); i++) {
            View child = results.getChildAt(i);
            int position = results.getChildAdapterPosition(child);
            Object tag = child.getTag();
            if (position < 0 || !(tag instanceof AppInfo) || ((AppInfo) tag).getIntent() == null
                    || !child.isEnabled() || !child.isClickable() || !child.isShown()
                    || !child.getGlobalVisibleRect(visible)) {
                continue;
            }
            if (child.getAlpha() <= 0f) {
                fadingIn = true;
                continue;
            }
            if (child == highlighted) {
                candidate = child;
                break;
            }
            if (position < bestPosition) {
                candidate = child;
                bestPosition = position;
            }
        }
        if (candidate == null && fadingIn) {
            mInput.postOnAnimation(this);
            return;
        }
        mSubmitDeadline = 0;
        if (candidate != null) {
            candidate.performClick();
        }
    }

    @Override
    public boolean onBackKey() {
        // Only hide the search field if there is no query
        String query = Utilities.trim(mInput.getEditableText().toString());
        if (!query.isEmpty()) {
            reset();
            return true;
        }
        return false;
    }

    /**
     * Resets the search bar state.
     */
    public void reset() {
        // Cancel any in-flight search so a late-arriving result can't re-enter the search
        // state after the drawer has closed (see afterTextChanged/refreshSearchResult, which
        // also cancel before starting a new search).
        if (mSearchAlgorithm != null) {
            mSearchAlgorithm.cancel(true);
        }
        mCallback.clearSearchResult();
        mInput.reset();
        mInput.clearFocus();
        mInput.hideKeyboard();
        mQuery = null;
    }

    /**
     * Focuses the search field to handle key events.
     */
    public void focusSearchField() {
        mInput.showKeyboard();
    }

    /**
     * Returns whether the search field is focused.
     */
    public boolean isSearchFieldFocused() {
        return mInput.isFocused();
    }
}
