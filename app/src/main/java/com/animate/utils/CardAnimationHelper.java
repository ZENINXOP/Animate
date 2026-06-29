package com.animate.utils;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/**
 * Helper class for smooth card show/hide animations.
 */
public class CardAnimationHelper {

    private static final int DURATION_SHOW = 250;
    private static final int DURATION_HIDE = 200;

    public static void showCard(View card) {
        if (card == null) return;
        card.setVisibility(View.VISIBLE);
        card.setAlpha(0f);
        card.setScaleX(0.85f);
        card.setScaleY(0.85f);

        AnimatorSet set = new AnimatorSet();
        set.playTogether(
                ObjectAnimator.ofFloat(card, "alpha", 0f, 1f),
                ObjectAnimator.ofFloat(card, "scaleX", 0.85f, 1f),
                ObjectAnimator.ofFloat(card, "scaleY", 0.85f, 1f)
        );
        set.setDuration(DURATION_SHOW);
        set.setInterpolator(new OvershootInterpolator(1.2f));
        set.start();
    }

    public static void hideCard(View card) {
        if (card == null || card.getVisibility() != View.VISIBLE) return;

        AnimatorSet set = new AnimatorSet();
        set.playTogether(
                ObjectAnimator.ofFloat(card, "alpha", 1f, 0f),
                ObjectAnimator.ofFloat(card, "scaleX", 1f, 0.85f),
                ObjectAnimator.ofFloat(card, "scaleY", 1f, 0.85f)
        );
        set.setDuration(DURATION_HIDE);
        set.setInterpolator(new DecelerateInterpolator());
        set.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                card.setVisibility(View.GONE);
            }
        });
        set.start();
    }

    public static void hideAllCards(View... cards) {
        for (View card : cards) {
            if (card != null && card.getVisibility() == View.VISIBLE) {
                hideCard(card);
            }
        }
    }
}
