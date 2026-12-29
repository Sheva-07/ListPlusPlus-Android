package de.myxes.listplusplus.ui.preview

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.core.graphics.createBitmap

/** A painted landscape, so that no real photo has to be stored in the project. */
internal fun previewPhoto(): Bitmap {
    val photo = createBitmap(600, 800)
    val canvas = Canvas(photo)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    fun color(value: String) = paint.apply { color = Color.parseColor(value) }
    canvas.drawColor(Color.parseColor("#BFE3F5"))
    canvas.drawCircle(440f, 190f, 70f, color("#FFD66B"))
    canvas.drawOval(-200f, 430f, 480f, 1000f, color("#7DB58A"))
    canvas.drawOval(180f, 500f, 900f, 1100f, color("#4F9270"))
    return photo
}
