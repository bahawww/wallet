package com.ivy.ui.kit.benda

import android.graphics.BlurMaskFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.nativePaint

/** Gaussian blur of whatever this paint fills. Only used on software bitmaps, so every API from 28 draws it. */
internal fun Paint.blurMask(sigma: Float) {
    nativePaint.maskFilter =
        if (sigma <= .5f) null else BlurMaskFilter((sigma - .5f) / .57735f, BlurMaskFilter.Blur.NORMAL)
}
