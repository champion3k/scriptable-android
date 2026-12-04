package com.scriptable.android.widget

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Renders the widget tree produced by the JavaScript runtime to a bitmap.
 * Units coming from JavaScript are points (dp on Android).
 */
class WidgetRenderer(private val density: Float) {

    private data class FontSpec(
        val size: Float,
        val bold: Boolean,
        val italic: Boolean,
        val mono: Boolean
    )

    private data class ShadowSpec(
        val color: Int?,
        val radius: Float,
        val dx: Float,
        val dy: Float
    )

    private class TextSpec(
        val text: String,
        val font: FontSpec?,
        val color: Int?,
        val lineLimit: Int,
        val align: String,
        val minScale: Float,
        val shadow: ShadowSpec?
    )

    private data class Node(
        val type: String,
        val textSpec: TextSpec? = null,
        val image: String? = null,
        val layout: Char = 'v',
        val bg: Int? = null,
        val radius: Float = 0f,
        val spacing: Float = 0f,
        val padding: FloatArray = floatArrayOf(0f, 0f, 0f, 0f),
        val sizeW: Float = 0f,
        val sizeH: Float = 0f,
        val opacity: Float = 1f,
        val length: Float? = null,
        val contentMode: String = "fit",
        val tint: Int? = null,
        val children: List<Node> = emptyList()
    )

    fun render(tree: JSONObject, widthPx: Int, heightPx: Int): Bitmap {
        val width = widthPx.coerceAtLeast(1)
        val height = heightPx.coerceAtLeast(1)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val root = parseNode(tree) ?: return bitmap
        drawNode(canvas, root, 0f, 0f, width.toFloat(), height.toFloat(), true, true)
        return bitmap
    }

    /* ------------------------------------------------------------------ */
    /* Parsing                                                             */
    /* ------------------------------------------------------------------ */

    private fun parseNode(json: JSONObject, depth: Int = 0): Node? {
        if (depth > 60) return null
        val type = json.optString("type", "stack").ifEmpty { "stack" }
        val padding = floatArrayOf(0f, 0f, 0f, 0f)
        json.optJSONArray("padding")?.let { array ->
            for (i in 0 until min(4, array.length())) {
                padding[i] = array.optDouble(i).toFloat()
            }
        }
        val size = json.optJSONArray("size")
        val sizeW = size?.optDouble(0)?.toFloat() ?: 0f
        val sizeH = size?.optDouble(1)?.toFloat() ?: 0f

        var textSpec: TextSpec? = null
        if (type == "text") {
            val fontJson = if (json.isNull("font")) null else json.optJSONObject("font")
            val font = fontJson?.let {
                FontSpec(
                    size = it.optDouble("size", 12.0).toFloat(),
                    bold = it.optBoolean("bold", false),
                    italic = it.optBoolean("italic", false),
                    mono = it.optBoolean("mono", false)
                )
            }
            val shadowJson = if (json.isNull("shadow")) null else json.optJSONObject("shadow")
            val shadow = shadowJson?.let {
                ShadowSpec(
                    color = parseColor(it.optString("color", "#FF000000")),
                    radius = it.optDouble("radius", 0.0).toFloat(),
                    dx = it.optDouble("x", 0.0).toFloat(),
                    dy = it.optDouble("y", 0.0).toFloat()
                )
            }
            textSpec = TextSpec(
                text = json.optString("text", ""),
                font = font,
                color = parseColor(json.optString("color", "")),
                lineLimit = json.optInt("lineLimit", 0),
                align = json.optString("align", "left"),
                minScale = json.optDouble("minScale", 1.0).toFloat(),
                shadow = shadow
            )
        }

        val children = ArrayList<Node>()
        json.optJSONArray("children")?.let { array ->
            for (i in 0 until array.length()) {
                val child = array.optJSONObject(i)
                if (child != null) parseNode(child, depth + 1)?.let { children.add(it) }
            }
        }

        val length = if (json.isNull("length")) null else json.optDouble("length", 0.0).toFloat()

        return Node(
            type = type,
            textSpec = textSpec,
            image = if (json.isNull("image")) null else json.optString("image", ""),
            layout = if (json.optString("layout", "v") == "h") 'h' else 'v',
            bg = parseColor(json.optString("bg", "")),
            radius = json.optDouble("radius", 0.0).toFloat(),
            spacing = json.optDouble("spacing", 0.0).toFloat(),
            padding = padding,
            sizeW = sizeW,
            sizeH = sizeH,
            opacity = json.optDouble("opacity", 1.0).toFloat().coerceIn(0f, 1f),
            length = length,
            contentMode = json.optString("contentMode", "fit"),
            tint = parseColor(json.optString("tint", "")),
            children = children
        )
    }

    private fun parseColor(value: String?): Int? {
        if (value.isNullOrBlank()) return null
        val text = value.trim()
        if (!text.startsWith("#")) return null
        val hex = text.substring(1)
        return try {
            when (hex.length) {
                3 -> {
                    val r = hex.substring(0, 1).repeat(2)
                    val g = hex.substring(1, 2).repeat(2)
                    val b = hex.substring(2, 3).repeat(2)
                    (0xFF000000.toLong() or (r + g + b).toLong(16)).toInt()
                }
                6 -> (0xFF000000L or hex.toLong(16)).toInt()
                8 -> hex.toLong(16).toInt()
                else -> null
            }
        } catch (e: NumberFormatException) {
            null
        }
    }

    /* ------------------------------------------------------------------ */
    /* Measurement                                                         */
    /* ------------------------------------------------------------------ */

    private fun dp(value: Float): Float = value * density

    private fun textPaint(spec: TextSpec): TextPaint {
        val paint = TextPaint(Paint.ANTI_ALIAS_FLAG)
        paint.isSubpixelText = true
        paint.textSize = dp(spec.font?.size ?: 12f)
        val style = when {
            spec.font?.bold == true && spec.font.italic -> Typeface.BOLD_ITALIC
            spec.font?.bold == true -> Typeface.BOLD
            spec.font?.italic == true -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        val base = if (spec.font?.mono == true) Typeface.MONOSPACE else Typeface.SANS_SERIF
        paint.typeface = Typeface.create(base, style)
        paint.color = spec.color ?: Color.WHITE
        spec.shadow?.let { shadow ->
            if (shadow.radius > 0f) {
                paint.setShadowLayer(
                    dp(shadow.radius),
                    dp(shadow.dx),
                    dp(shadow.dy),
                    shadow.color ?: Color.BLACK
                )
            }
        }
        return paint
    }

    private fun buildText(spec: TextSpec, width: Float, paint: TextPaint? = null): StaticLayout {
        val textPaint = paint ?: textPaint(spec)
        val maxWidth = max(1, width.roundToInt())
        val alignment = when (spec.align) {
            "center" -> Layout.Alignment.ALIGN_CENTER
            "right" -> Layout.Alignment.ALIGN_OPPOSITE
            else -> Layout.Alignment.ALIGN_NORMAL
        }
        val maxLines = if (spec.lineLimit > 0) spec.lineLimit else 1000
        val builder = StaticLayout.Builder
            .obtain(spec.text, 0, spec.text.length, textPaint, maxWidth)
            .setAlignment(alignment)
            .setLineSpacing(0f, 1f)
            .setMaxLines(maxLines)
            .setEllipsize(if (spec.lineLimit > 0) TextUtils.TruncateAt.END else null)
            .setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NONE)
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            builder.setIncludePad(false)
        }
        return builder.build()
    }

    private fun maxLineWidth(layout: StaticLayout): Float {
        var maxWidth = 0f
        for (i in 0 until layout.lineCount) {
            maxWidth = max(maxWidth, layout.getLineWidth(i))
        }
        return maxWidth
    }

    private fun canStretch(node: Node, axis: Char): Boolean {
        if (node.type == "spacer" && node.length == null) return true
        return node.children.any { canStretch(it, axis) }
    }

    private fun padH(node: Node): Float = dp(node.padding[1]) + dp(node.padding[3])
    private fun padV(node: Node): Float = dp(node.padding[0]) + dp(node.padding[2])

    /** Width of the content when the stack is not forced to fill its parent. */
    private fun contentWidth(node: Node, availW: Float): Float {
        val available = max(1f, availW)
        if (node.type == "spacer") return node.length?.let { dp(it) } ?: 0f
        if (node.type == "text") {
            val spec = node.textSpec ?: return 0f
            val layout = buildText(spec, available)
            return min(maxLineWidth(layout) + dp(2f), available)
        }
        if (node.type == "image") return imageSize(node, available).first
        if (node.sizeW > 0f) return dp(node.sizeW)

        val innerAvail = max(1f, available - padH(node))
        return if (node.layout == 'v') {
            var content = 0f
            for (child in node.children) content = max(content, childWidthProbe(child, innerAvail))
            content + padH(node)
        } else {
            var content = 0f
            for (child in node.children) {
                val childWidth = when {
                    child.sizeW > 0f -> dp(child.sizeW)
                    child.type == "spacer" -> child.length?.let { dp(it) } ?: 0f
                    else -> min(childWidthProbe(child, innerAvail), innerAvail)
                }
                content += childWidth
            }
            content += dp(node.spacing) * max(0, node.children.size - 1)
            content + padH(node)
        }
    }

    private fun childWidthProbe(node: Node, availW: Float): Float = contentWidth(node, availW)

    /** Height of the node when it is laid out with the given width. */
    private fun intrinsicHeight(node: Node, width: Float): Float {
        if (node.sizeH > 0f) return dp(node.sizeH)
        when (node.type) {
            "spacer" -> return node.length?.let { dp(it) } ?: 0f
            "text" -> {
                val spec = node.textSpec ?: return 0f
                return buildText(spec, max(1f, width - 0f)).height.toFloat()
            }
            "image" -> {
                val (w, h) = imageSize(node, width)
                return if (w > 0f) h else 0f
            }
        }

        val innerW = max(1f, width - padH(node))
        var height = 0f
        if (node.layout == 'v') {
            for (child in node.children) {
                val childWidth = if (child.sizeW > 0f) dp(child.sizeW) else innerW
                height += intrinsicHeight(child, childWidth)
            }
            height += dp(node.spacing) * max(0, node.children.size - 1)
        } else {
            var used = 0f
            for (child in node.children) {
                val childWidth = when {
                    child.sizeW > 0f -> dp(child.sizeW)
                    child.type == "spacer" -> child.length?.let { dp(it) } ?: 0f
                    else -> min(contentWidth(child, max(1f, innerW - used)), max(1f, innerW - used))
                }
                used += childWidth
                height = max(height, intrinsicHeight(child, childWidth))
            }
        }
        return height + padV(node)
    }

    private fun imageSize(node: Node, availW: Float): Pair<Float, Float> {
        val bitmap = decodeImage(node.image) ?: return 0f to 0f
        val maxW = if (node.sizeW > 0f) dp(node.sizeW) else availW
        val maxH = if (node.sizeH > 0f) dp(node.sizeH) else Float.MAX_VALUE
        val scale = min(maxW / bitmap.width, maxH / bitmap.height)
        val scaleSafe = if (scale.isInfinite() || scale <= 0f) 1f else scale
        return bitmap.width * scaleSafe to bitmap.height * scaleSafe
    }

    private fun decodeImage(data: String?): Bitmap? {
        if (data.isNullOrBlank()) return null
        return try {
            val comma = data.indexOf(',')
            val encoded = if (comma >= 0) data.substring(comma + 1) else data
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (e: Throwable) {
            null
        }
    }

    /* ------------------------------------------------------------------ */
    /* Drawing                                                             */
    /* ------------------------------------------------------------------ */

    private fun drawNode(
        canvas: Canvas,
        node: Node,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        isRoot: Boolean,
        widthFixed: Boolean
    ) {
        if (width <= 0f || height <= 0f) return
        val baseSave = canvas.save()
        if (node.opacity < 1f) {
            canvas.saveLayerAlpha(x, y, x + width, y + height, (node.opacity * 255).toInt())
        }

        // Background
        node.bg?.let { color ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.color = color
            val radius = dp(node.radius)
            if (radius > 0f) {
                canvas.drawRoundRect(x, y, x + width, y + height, radius, radius, paint)
            } else {
                canvas.drawRect(x, y, x + width, y + height, paint)
            }
        }

        // Clip content to the rounded box
        val clipSave = canvas.save()
        val radius = dp(node.radius)
        if (radius > 0f) {
            val path = Path()
            path.addRoundRect(
                RectF(x, y, x + width, y + height),
                radius,
                radius,
                Path.Direction.CW
            )
            canvas.clipPath(path)
        }

        when (node.type) {
            "text" -> drawText(canvas, node, x, y, width, height)
            "image" -> drawImage(canvas, node, x, y, width, height)
            "spacer" -> Unit
            else -> drawStack(canvas, node, x, y, width, height, isRoot, widthFixed)
        }

        canvas.restoreToCount(clipSave)
        if (node.opacity < 1f) canvas.restore()
        canvas.restoreToCount(baseSave)
    }

    private fun drawStack(
        canvas: Canvas,
        node: Node,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        isRoot: Boolean,
        widthFixed: Boolean
    ) {
        val left = x + dp(node.padding[1])
        val top = y + dp(node.padding[0])
        val innerW = max(0f, width - padH(node))
        val innerH = max(0f, height - padV(node))
        val spacing = dp(node.spacing)

        if (node.layout == 'v') {
            val count = node.children.size
            if (count == 0) return

            val widths = FloatArray(count)
            val heights = FloatArray(count)
            val fixedFlags = BooleanArray(count)
            var fixedHeight = 0f
            var flexCount = 0

            for (i in 0 until count) {
                val child = node.children[i]
                val childFixed = child.sizeW > 0f || child.type == "text" ||
                    (child.type == "stack" && (isRoot || canStretch(child, 'v')))
                fixedFlags[i] = childFixed
                val childWidth = when {
                    child.sizeW > 0f -> dp(child.sizeW)
                    child.type == "text" -> innerW
                    child.type == "stack" && childFixed -> innerW
                    else -> min(contentWidth(child, innerW), innerW)
                }
                widths[i] = childWidth
                heights[i] = intrinsicHeight(child, childWidth)
                fixedHeight += heights[i]
                val flexible = (child.type == "spacer" && child.length == null) ||
                    (child.type == "stack" && child.sizeH <= 0f && canStretch(child, 'v'))
                if (flexible) flexCount++
            }

            fixedHeight += spacing * max(0, count - 1)
            val free = innerH - fixedHeight
            val share = if (flexCount > 0 && free > 0f) free / flexCount else 0f

            var cursor = top
            for (i in 0 until count) {
                val child = node.children[i]
                val flexible = (child.type == "spacer" && child.length == null) ||
                    (child.type == "stack" && child.sizeH <= 0f && canStretch(child, 'v'))
                val childHeight = if (flexible) max(0f, heights[i] + share) else heights[i]
                drawNode(canvas, child, left, cursor, widths[i], childHeight, false, fixedFlags[i])
                cursor += childHeight + spacing
            }
        } else {
            val count = node.children.size
            if (count == 0) return

            val widths = FloatArray(count)
            val fixedFlags = BooleanArray(count)
            val determined = widthFixed
            var fixedWidth = 0f
            var flexCount = 0

            // Pass 1: explicit widths and spacers.
            for (i in 0 until count) {
                val child = node.children[i]
                when {
                    child.sizeW > 0f -> {
                        widths[i] = dp(child.sizeW)
                        fixedWidth += widths[i]
                    }
                    child.type == "spacer" && child.length != null -> {
                        widths[i] = dp(child.length ?: 0f)
                        fixedWidth += widths[i]
                    }
                    child.type == "spacer" -> flexCount++
                    child.type == "stack" && determined -> flexCount++
                }
            }

            // Pass 2: intrinsic widths get the space that is left over.
            val spacingTotal = spacing * max(0, count - 1)
            val contentSpace = max(0f, innerW - fixedWidth - spacingTotal)
            var used = 0f
            for (i in 0 until count) {
                val child = node.children[i]
                val flexible = (child.type == "spacer" && child.length == null) ||
                    (child.type == "stack" && determined && child.sizeW <= 0f)
                if (flexible || child.sizeW > 0f || (child.type == "spacer" && child.length != null)) {
                    continue
                }
                val remaining = max(1f, contentSpace - used)
                widths[i] = min(contentWidth(child, remaining), remaining)
                used += widths[i]
            }

            val free = max(0f, contentSpace - used)
            val share = if (flexCount > 0) free / flexCount else 0f
            for (i in 0 until count) {
                val child = node.children[i]
                val flexible = (child.type == "spacer" && child.length == null) ||
                    (child.type == "stack" && determined && child.sizeW <= 0f)
                if (flexible) widths[i] = share
                fixedFlags[i] = child.sizeW > 0f || child.type == "text" || child.type == "image" ||
                    (child.type == "stack" && determined)
            }

            var maxBaseline = 0f
            val baselines = FloatArray(count) { -1f }
            val childHeights = FloatArray(count)
            for (i in 0 until count) {
                val child = node.children[i]
                val childWidth = widths[i]
                val naturalHeight = intrinsicHeight(child, childWidth)
                val flexibleHeight = child.type == "stack" && canStretch(child, 'v')
                val childHeight = if (flexibleHeight) innerH else min(naturalHeight, innerH)
                childHeights[i] = childHeight
                if (child.type == "text" && childWidth > 0f) {
                    val spec = child.textSpec
                    if (spec != null) {
                        val layout = buildText(spec, childWidth)
                        if (layout.lineCount == 1) {
                            val baseline = layout.getLineBaseline(0).toFloat()
                            baselines[i] = baseline
                            maxBaseline = max(maxBaseline, baseline)
                        }
                    }
                }
            }

            var cursor = left
            for (i in 0 until count) {
                val child = node.children[i]
                var childY = top
                if (baselines[i] >= 0f) {
                    childY += maxBaseline - baselines[i]
                }
                val childHeight = childHeights[i]
                drawNode(canvas, child, cursor, childY, widths[i], childHeight, false, fixedFlags[i])
                cursor += widths[i] + spacing
            }
        }
    }

    private fun drawText(
        canvas: Canvas,
        node: Node,
        x: Float,
        y: Float,
        width: Float,
        height: Float
    ) {
        val spec = node.textSpec ?: return
        if (spec.text.isEmpty()) return
        val paint = textPaint(spec)
        val layout = buildText(spec, width, paint)
        val save = canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restoreToCount(save)
    }

    private fun drawImage(
        canvas: Canvas,
        node: Node,
        x: Float,
        y: Float,
        width: Float,
        height: Float
    ) {
        val bitmap = decodeImage(node.image) ?: return
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        if (node.tint != null) paint.colorFilter = android.graphics.PorterDuffColorFilter(
            node.tint,
            android.graphics.PorterDuff.Mode.SRC_IN
        )

        val srcRect = android.graphics.Rect(0, 0, bitmap.width, bitmap.height)
        val dst = RectF(x, y, x + width, y + height)
        if (node.contentMode == "fill") {
            canvas.drawBitmap(bitmap, srcRect, dst, paint)
            return
        }

        val scale = if (node.contentMode == "fit") {
            min(width / bitmap.width, height / bitmap.height)
        } else {
            max(width / bitmap.width, height / bitmap.height)
        }
        val drawW = bitmap.width * scale
        val drawH = bitmap.height * scale
        val left = x + (width - drawW) / 2f
        val top = y + (height - drawH) / 2f
        val dst2 = RectF(left, top, left + drawW, top + drawH)
        if (node.contentMode == "fit") {
            canvas.drawBitmap(bitmap, srcRect, dst2, paint)
        } else {
            val save = canvas.save()
            canvas.clipRect(x, y, x + width, y + height)
            canvas.drawBitmap(bitmap, srcRect, dst2, paint)
            canvas.restoreToCount(save)
        }
    }
}
