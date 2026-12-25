package com.example.data.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import com.example.R

/**
 * Shared SENTRIX brand styling & logo stamping helper for every generated PDF report.
 * Colors match the official SENTRIX shield logo: deep navy, electric royal blue, and safety lime.
 */
object SentrixPdfBranding {
    val NAVY_PRIMARY: Int = Color.rgb(3, 35, 64)        // #032340
    val ELECTRIC_BLUE: Int = Color.rgb(0, 112, 209)     // #0070D1
    val SAFETY_LIME: Int = Color.rgb(126, 217, 0)       // #7ED900
    val ICE_TABLE_HEADER: Int = Color.rgb(230, 242, 252)// #E6F2FC
    val ICE_SUBTITLE: Int = Color.rgb(212, 232, 248)    // #D4E8F8
    val COOL_BORDER: Int = Color.rgb(190, 208, 226)     // #BED0E2
    val BODY_INK: Int = Color.rgb(18, 36, 54)           // #122436
    val MUTED_INK: Int = Color.rgb(90, 108, 128)        // #5A6C80
    val SOFT_BG: Int = Color.rgb(244, 248, 252)         // #F4F8FC

    @Volatile
    private var appContextRef: Context? = null

    @Volatile
    private var cachedShieldBitmap: Bitmap? = null

    fun initContext(context: Context) {
        if (appContextRef == null) {
            appContextRef = context.applicationContext
        }
    }

    fun getShieldBitmap(context: Context? = appContextRef): Bitmap? {
        cachedShieldBitmap?.takeIf { !it.isRecycled }?.let { return it }
        val ctx = context?.applicationContext ?: return null
        return synchronized(this) {
            cachedShieldBitmap?.takeIf { !it.isRecycled } ?: runCatching {
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                BitmapFactory.decodeResource(ctx.resources, R.drawable.ic_sentrix_shield_mark, opts)
                    ?.also { cachedShieldBitmap = it }
            }.getOrNull()
        }
    }

    /**
     * Draws a crisp navy header bar with electric-blue bottom accent stripe,
     * safety-lime corner tag, and the official SENTRIX shield emblem on a white rounded badge.
     */
    fun drawHeader(
        canvas: Canvas,
        pageWidth: Float,
        headerHeight: Float,
        title: String,
        subtitle: String,
        margin: Float,
        titlePaint: Paint,
        subtitlePaint: Paint,
        context: Context? = appContextRef
    ) {
        val navyBg = Paint().apply { color = NAVY_PRIMARY }
        val blueStripe = Paint().apply { color = ELECTRIC_BLUE }
        val limeStripe = Paint().apply { color = SAFETY_LIME }
        val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }

        canvas.drawRect(0f, 0f, pageWidth, headerHeight, navyBg)
        canvas.drawRect(0f, headerHeight - 3.5f, pageWidth, headerHeight, blueStripe)
        canvas.drawRect(0f, headerHeight - 3.5f, margin + 62f, headerHeight, limeStripe)

        val badgeSize = (headerHeight - 16f).coerceIn(28f, 40f)
        val badgeTop = (headerHeight - 3.5f - badgeSize) / 2f
        val badgeRect = RectF(margin, badgeTop, margin + badgeSize, badgeTop + badgeSize)
        val shield = getShieldBitmap(context)
        val textStartX = if (shield != null) {
            canvas.drawRoundRect(badgeRect, 6f, 6f, badgeBg)
            val pad = 3f
            val dst = Rect(
                (badgeRect.left + pad).toInt(),
                (badgeRect.top + pad).toInt(),
                (badgeRect.right - pad).toInt(),
                (badgeRect.bottom - pad).toInt()
            )
            canvas.drawBitmap(shield, null, dst, Paint(Paint.FILTER_BITMAP_FLAG))
            badgeRect.right + 10f
        } else {
            margin
        }

        val titleY = headerHeight * 0.44f
        val subY = headerHeight * 0.74f
        canvas.drawText(title, textStartX, titleY, titlePaint)
        canvas.drawText(subtitle, textStartX, subY, subtitlePaint)
    }

    /**
     * Draws a clean branded footer line at the bottom of each PDF page.
     */
    fun drawFooter(
        canvas: Canvas,
        pageWidth: Float,
        pageHeight: Float,
        margin: Float,
        pageNumber: Int,
        totalPages: Int? = null
    ) {
        val rulePaint = Paint().apply {
            color = COOL_BORDER
            strokeWidth = 0.6f
        }
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = NAVY_PRIMARY
            textSize = 7.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = MUTED_INK
            textSize = 7.5f
            textAlign = Paint.Align.RIGHT
        }
        val lineY = pageHeight - 20f
        canvas.drawLine(margin, lineY, pageWidth - margin, lineY, rulePaint)
        canvas.drawText("SENTRIX · Intelligent EHS Management", margin, pageHeight - 9f, brandPaint)
        val pageLabel = if (totalPages != null && totalPages > 0) "Page $pageNumber of $totalPages" else "Page $pageNumber"
        canvas.drawText(pageLabel, pageWidth - margin, pageHeight - 9f, rightPaint)
    }
}
