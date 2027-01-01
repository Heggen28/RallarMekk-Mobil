package no.trm.mobil.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import no.trm.mobil.R
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Tegner skarpe `384×384` frostet-glass-fliser lokalt på Android Canvas (`< 15 ms`),
 * inspirert av Squeezebox Touch-flisene, slik at Android Autos 3×2-startskjerm og NRK-kanaler
 * laster øyeblikkelig uten nettverksventing.
 */
object AutoTileArtworkGenerator {

    private const val SIZE = 1024
    private const val BASE_COORD = 384f

    /** Bumped when cached tile JPEGs on disk must be regenerated (32 = Beta 9 frosted-glass neon-rim tiles). */
    private const val ART_VERSION = 32
    private const val PREFS_NAME = "trm_tile_art"
    private const val KEY_ART_VERSION = "art_version"
    private const val KEY_ART_LANG = "art_lang"

    private val CORE_SLUGS = listOf(
        "storytel",
        "history",
        "radioparadise",
        "library",
        "local_library",
        "tidal",
        "spotify",
        "youtubemusic",
        "listen_later",
        "pocket",
        "pocket_next",
        "storytel_next",
        "nrkpod",
        "nrk",
        "nrk_p1",
        "nrk_p2",
        "nrk_p3",
        "nrk_alltid_nyheter",
        "nrk_klassisk",
        "nrk_jazz"
    )

    private val seedExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "TrmTileArtSeed").apply { isDaemon = true }
    }

    private var seededInProcessForLang: String? = null

    fun currentLanguageTag(context: Context): String {
        val locales = context.resources.configuration.locales
        val locale = if (!locales.isEmpty) locales[0] else null
        return (locale ?: Locale.getDefault()).toLanguageTag()
    }

    fun preseedCoreTilesAsync(context: Context) {
        ensureTilesForCurrentLocaleAsync(context)
    }

    /**
     * Ensures core tile JPEGs exist on disk for the current artwork version and locale.
     * When the version or locale has changed, invalidates cached local tiles and regenerates them.
     */
    fun ensureTilesForCurrentLocaleAsync(context: Context) {
        val appCtx = context.applicationContext
        seedExecutor.execute {
            // Fliser tegnet av en eldre versjon ligger på disk og må erstattes én gang.
            val lang = currentLanguageTag(appCtx)
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val redraw = prefs.getInt(KEY_ART_VERSION, 0) != ART_VERSION ||
                prefs.getString(KEY_ART_LANG, null) != lang
            if (!redraw && seededInProcessForLang == lang) return@execute
            if (redraw) {
                ArtworkContentProvider.invalidateLocalTileFiles(appCtx)
            }
            // Generate unified frosted-glass neon-rim JPEGs for all core Android Auto Coolwalk tiles.
            for (slug in CORE_SLUGS) {
                runCatching {
                    ArtworkContentProvider.seedCachedJpeg(
                        appCtx,
                        "local://tile/$slug",
                        generateTileJpeg(appCtx, slug),
                        overwrite = redraw
                    )
                }
            }
            if (redraw) {
                prefs.edit()
                    .putInt(KEY_ART_VERSION, ART_VERSION)
                    .putString(KEY_ART_LANG, lang)
                    .apply()
            }
            seededInProcessForLang = lang
        }
    }

    fun slugForNrkChannel(channelId: String): String {
        val clean = channelId.trim().lowercase().replace(Regex("[^a-z0-9_-]"), "_")
        if (clean.isEmpty()) return "nrk"
        return when {
            clean == "nyheter" || clean == "alltid_nyheter" -> "nrk_alltid_nyheter"
            clean == "klassisk" -> "nrk_klassisk"
            clean == "jazz" -> "nrk_jazz"
            clean == "mp3" -> "nrk_mp3"
            clean == "sapmi" -> "nrk_sapmi"
            clean == "folk" || clean == "folkemusikk" -> "nrk_folk"
            clean == "super" || clean == "radio_super" -> "nrk_super"
            clean == "sport" -> "nrk_sport"
            clean.length <= 40 -> "nrk_$clean"
            else -> "nrk"
        }
    }

    fun generateTileJpeg(context: Context, rawSlug: String): ByteArray {
        val slug = rawSlug.trim().lowercase()
        val spec = resolveVisualSpec(context, slug)
        val bmp = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.save()
        val scale = SIZE.toFloat() / BASE_COORD
        canvas.scale(scale, scale)
        drawGlassTile(canvas, spec)
        canvas.restore()
        val baos = ByteArrayOutputStream(32 * 1024)
        bmp.compress(Bitmap.CompressFormat.JPEG, 96, baos)
        bmp.recycle()
        return baos.toByteArray()
    }

    private enum class IconKind {
        SOUND_BARS,
        NOTES,
        YOUTUBE_MUSIC,
        HEADPHONES,
        MICROPHONE,
        BOOK,
        HISTORY,
        SOUND_WAVES,
        LIBRARY,
        LISTEN_LATER,
        NRK_CHANNEL
    }

    private data class TileVisualSpec(
        val iconKind: IconKind,
        val accentHex: Int,
        val accentSoftHex: Int,
        val bgTopHex: Int,
        val bgBottomHex: Int,
        val label: String,
        val channelCode: String = ""
    )

    private fun resolveVisualSpec(context: Context, slug: String): TileVisualSpec {
        return when (slug) {
            "nrkpod" -> resolveVisualSpec(context, "nrk").copy(label = context.getString(R.string.tileart_nrk_podcasts))
            "storytel_next" -> resolveVisualSpec(context, "storytel").copy(label = context.getString(R.string.tileart_storytel_next))
            "local_library" -> resolveVisualSpec(context, "library").copy(label = context.getString(R.string.tileart_local_music))
            "pocket_next" -> resolveVisualSpec(context, "pocket").copy(label = context.getString(R.string.tileart_pocket_casts_next))
            "tidal" -> TileVisualSpec(
                iconKind = IconKind.SOUND_BARS,
                accentHex = Color.parseColor("#38BDF8"),
                accentSoftHex = Color.parseColor("#660EA5E9"),
                bgTopHex = Color.parseColor("#132030"),
                bgBottomHex = Color.parseColor("#0D131D"),
                label = "TIDAL"
            )
            "spotify" -> TileVisualSpec(
                iconKind = IconKind.NOTES,
                accentHex = Color.parseColor("#1ED760"),
                accentSoftHex = Color.parseColor("#661DB954"),
                bgTopHex = Color.parseColor("#11241A"),
                bgBottomHex = Color.parseColor("#0C1511"),
                label = "Spotify"
            )
            "youtubemusic", "ytmusic" -> TileVisualSpec(
                iconKind = IconKind.YOUTUBE_MUSIC,
                accentHex = Color.parseColor("#FF4E45"),
                accentSoftHex = Color.parseColor("#66FF4E45"),
                bgTopHex = Color.parseColor("#251417"),
                bgBottomHex = Color.parseColor("#130D10"),
                label = "YouTube Music"
            )
            "pocket" -> TileVisualSpec(
                iconKind = IconKind.HEADPHONES,
                accentHex = Color.parseColor("#F43E37"),
                accentSoftHex = Color.parseColor("#66F43E37"),
                bgTopHex = Color.parseColor("#261418"),
                bgBottomHex = Color.parseColor("#140D11"),
                label = "Pocket Casts"
            )
            "nrk" -> TileVisualSpec(
                iconKind = IconKind.MICROPHONE,
                accentHex = Color.parseColor("#3B82F6"),
                accentSoftHex = Color.parseColor("#662563EB"),
                bgTopHex = Color.parseColor("#131D34"),
                bgBottomHex = Color.parseColor("#0D1220"),
                label = "NRK Radio"
            )
            "storytel" -> TileVisualSpec(
                iconKind = IconKind.BOOK,
                accentHex = Color.parseColor("#FF6B2C"),
                accentSoftHex = Color.parseColor("#66FF5500"),
                bgTopHex = Color.parseColor("#281812"),
                bgBottomHex = Color.parseColor("#151010"),
                label = "Storytel"
            )
            "history" -> TileVisualSpec(
                iconKind = IconKind.HISTORY,
                accentHex = Color.parseColor("#F59E0B"),
                accentSoftHex = Color.parseColor("#66D97706"),
                bgTopHex = Color.parseColor("#241B10"),
                bgBottomHex = Color.parseColor("#14110D"),
                label = context.getString(R.string.tileart_listening_history)
            )
            "radioparadise" -> TileVisualSpec(
                iconKind = IconKind.SOUND_WAVES,
                accentHex = Color.parseColor("#22D3EE"),
                accentSoftHex = Color.parseColor("#6606B6D4"),
                bgTopHex = Color.parseColor("#11242D"),
                bgBottomHex = Color.parseColor("#0C141A"),
                label = "Radio Paradise"
            )
            "library" -> TileVisualSpec(
                iconKind = IconKind.LIBRARY,
                accentHex = Color.parseColor("#A78BFA"),
                accentSoftHex = Color.parseColor("#667C3AED"),
                bgTopHex = Color.parseColor("#1B1630"),
                bgBottomHex = Color.parseColor("#110F1D"),
                label = context.getString(R.string.tileart_library)
            )
            "listen_later" -> TileVisualSpec(
                iconKind = IconKind.LISTEN_LATER,
                accentHex = Color.parseColor("#2DD4BF"),
                accentSoftHex = Color.parseColor("#6614B8A6"),
                bgTopHex = Color.parseColor("#122426"),
                bgBottomHex = Color.parseColor("#0D1418"),
                label = "Listen Later"
            )
            else -> {
                val ch = slug.removePrefix("nrk_")
                val (code, label, accent) = when {
                    ch == "p1" || ch.startsWith("p1_") -> Triple("P1", "NRK P1", "#3B82F6")
                    ch == "p1pluss" -> Triple("P1+", "NRK P1+", "#60A5FA")
                    ch == "p2" -> Triple("P2", "NRK P2", "#38BDF8")
                    ch == "p3" -> Triple("P3", "NRK P3", "#10B981")
                    ch == "alltid_nyheter" || ch == "nyheter" -> Triple("NYH", "Alltid Nyheter", "#EF4444")
                    ch == "klassisk" -> Triple("KLA", "NRK Klassisk", "#A78BFA")
                    ch == "jazz" -> Triple("JAZZ", "NRK Jazz", "#F59E0B")
                    ch == "mp3" -> Triple("mP3", "NRK mP3", "#EC4899")
                    ch == "sapmi" -> Triple("SÁP", "NRK Sápmi", "#38BDF8")
                    ch == "folk" -> Triple("FOLK", "NRK Folkemusikk", "#14B8A6")
                    ch == "super" -> Triple("SUP", "NRK Super", "#FB923C")
                    ch == "sport" -> Triple("SPT", "NRK Sport", "#22C55E")
                    else -> Triple("NRK", "NRK Radio", "#3B82F6")
                }
                val parsedAccent = Color.parseColor(accent)
                TileVisualSpec(
                    iconKind = IconKind.NRK_CHANNEL,
                    accentHex = parsedAccent,
                    accentSoftHex = withAlpha(parsedAccent, 96),
                    bgTopHex = Color.parseColor("#131C30"),
                    bgBottomHex = Color.parseColor("#0D121F"),
                    label = label,
                    channelCode = code
                )
            }
        }
    }

    private fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    private fun drawGlassTile(canvas: Canvas, spec: TileVisualSpec) {
        val w = BASE_COORD
        val h = BASE_COORD

        // 1. Deep matte obsidian outer canvas so neon rim glow blooms cleanly without edge clipping.
        val obsidianPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0E1015")
        }
        canvas.drawRect(0f, 0f, w, h, obsidianPaint)

        // 2. Rounded frosted-glass inner card with dark vertical glass gradient and ambient glow.
        val inset = 22f
        val corner = 52f
        val cardRect = RectF(inset, inset, w - inset, h - inset)
        val cardPath = Path().apply {
            addRoundRect(cardRect, corner, corner, Path.Direction.CW)
        }

        canvas.save()
        canvas.clipPath(cardPath)

        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, inset, 0f, h - inset, spec.bgTopHex, spec.bgBottomHex, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(cardRect, cardBgPaint)

        val ambientGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.36f,
                h * 0.20f,
                w * 0.70f,
                intArrayOf(spec.accentSoftHex, Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(cardRect, ambientGlowPaint)

        val iconHaloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.50f,
                h * 0.40f,
                w * 0.40f,
                intArrayOf(withAlpha(spec.accentHex, 34), Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(cardRect, iconHaloPaint)

        val frostedSheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                inset,
                0f,
                h * 0.56f,
                Color.argb(22, 255, 255, 255),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(cardRect, frostedSheenPaint)

        canvas.restore()

        // 3. Crisp glowing colored neon rim border (outer soft bloom + sharp 4.5f rim + top specular highlight).
        val wideHaloRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 18f
            color = withAlpha(spec.accentHex, 40)
        }
        canvas.drawRoundRect(cardRect, corner, corner, wideHaloRim)

        val outerGlowRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 10.5f
            color = withAlpha(spec.accentHex, 115)
        }
        canvas.drawRoundRect(cardRect, corner, corner, outerGlowRim)

        val sharpInnerRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4.5f
            color = withAlpha(spec.accentHex, 230)
        }
        canvas.drawRoundRect(cardRect, corner, corner, sharpInnerRim)

        val topSpecularRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.8f
            shader = LinearGradient(
                0f,
                inset,
                0f,
                h * 0.50f,
                Color.argb(128, 255, 255, 255),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(cardRect, corner, corner, topSpecularRim)

        // 4. Sentralt tjenestesymbol
        val cx = w * 0.5f
        val cy = h * 0.40f
        when (spec.iconKind) {
            IconKind.SOUND_BARS -> drawSoundBarsIcon(canvas, cx, cy, spec.accentHex)
            IconKind.NOTES -> drawNotesIcon(canvas, cx, cy, spec.accentHex)
            IconKind.YOUTUBE_MUSIC -> drawYouTubeMusicIcon(canvas, cx, cy, spec.accentHex)
            IconKind.HEADPHONES -> drawHeadphonesIcon(canvas, cx, cy, spec.accentHex)
            IconKind.MICROPHONE -> drawMicrophoneIcon(canvas, cx, cy, spec.accentHex)
            IconKind.BOOK -> drawBookIcon(canvas, cx, cy, spec.accentHex)
            IconKind.HISTORY -> drawHistoryIcon(canvas, cx, cy, spec.accentHex)
            IconKind.SOUND_WAVES -> drawSoundWavesIcon(canvas, cx, cy, spec.accentHex)
            IconKind.LIBRARY -> drawLibraryIcon(canvas, cx, cy, spec.accentHex)
            IconKind.LISTEN_LATER -> drawHistoryIcon(canvas, cx, cy, spec.accentHex)
            IconKind.NRK_CHANNEL -> drawNrkChannelBadge(canvas, cx, cy, spec.accentHex, spec.channelCode)
        }

        // 5. Clean bold white label at h * 0.80f.
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = when {
                spec.label.length > 13 -> 28f
                spec.label.length > 9 -> 31f
                else -> 34f
            }
            letterSpacing = 0.01f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(8f, 0f, 3f, Color.argb(175, 0, 0, 0))
        }
        canvas.drawText(spec.label, cx, h * 0.80f, labelPaint)
    }

    // Symbolene er nøytrale og tegnet her. De skal ikke ligne logoene til tjenestene.

    private fun strokePaint(color: Int, width: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        this.color = color
    }

    private fun fillPaint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    /** Lydbølge som stolper. */
    private fun drawSoundBarsIcon(canvas: Canvas, cx: Float, cy: Float, accent: Int) {
        val halfHeights = floatArrayOf(16f, 34f, 54f, 28f, 46f, 22f, 12f)
        for ((i, half) in halfHeights.withIndex()) {
            val x = cx + (i - halfHeights.size / 2) * 20f
            canvas.drawLine(x, cy - half, x, cy + half, strokePaint(if (i % 2 == 0) accent else Color.WHITE, 10f))
        }
    }

    /** To noter med bjelke. */
    private fun drawNotesIcon(canvas: Canvas, cx: Float, cy: Float, accent: Int) {
        val stem = strokePaint(Color.WHITE, 9f)
        canvas.drawLine(cx - 24f, cy + 34f, cx - 24f, cy - 38f, stem)
        canvas.drawLine(cx + 40f, cy + 22f, cx + 40f, cy - 50f, stem)
        canvas.drawLine(cx - 24f, cy - 38f, cx + 40f, cy - 50f, strokePaint(Color.WHITE, 16f))
        canvas.drawOval(RectF(cx - 56f, cy + 20f, cx - 20f, cy + 50f), fillPaint(accent))
        canvas.drawOval(RectF(cx + 8f, cy + 8f, cx + 44f, cy + 38f), fillPaint(accent))
    }

    /** Play disc icon for YouTube Music tile. */
    private fun drawYouTubeMusicIcon(canvas: Canvas, cx: Float, cy: Float, accent: Int) {
        val discPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawCircle(cx, cy, 50f, discPaint)

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3.8f
            color = Color.WHITE
        }
        canvas.drawCircle(cx, cy, 29f, ringPaint)

        val playPath = Path().apply {
            moveTo(cx - 8.5f, cy - 13f)
            lineTo(cx + 14.5f, cy)
            lineTo(cx - 8.5f, cy + 13f)
            close()
        }
        canvas.drawPath(playPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
    }

    /** Hodetelefoner. */
    private fun drawHeadphonesIcon(canvas: Canvas, cx: Float, cy: Float, accent: Int) {
        canvas.drawArc(RectF(cx - 48f, cy - 50f, cx + 48f, cy + 46f), 180f, 180f, false, strokePaint(Color.WHITE, 10f))
        val cup = fillPaint(accent)
        canvas.drawRoundRect(RectF(cx - 60f, cy - 2f, cx - 32f, cy + 50f), 12f, 12f, cup)
        canvas.drawRoundRect(RectF(cx + 32f, cy - 2f, cx + 60f, cy + 50f), 12f, 12f, cup)
    }

    /** Mikrofon på stativ. */
    private fun drawMicrophoneIcon(canvas: Canvas, cx: Float, cy: Float, accent: Int) {
        canvas.drawRoundRect(RectF(cx - 22f, cy - 60f, cx + 22f, cy + 14f), 22f, 22f, fillPaint(accent))
        val stand = strokePaint(Color.WHITE, 9f)
        canvas.drawArc(RectF(cx - 40f, cy - 46f, cx + 40f, cy + 34f), 0f, 180f, false, stand)
        canvas.drawLine(cx, cy + 34f, cx, cy + 56f, stand)
        canvas.drawLine(cx - 24f, cy + 56f, cx + 24f, cy + 56f, stand)
    }

    /** Åpen bok. */
    private fun drawBookIcon(canvas: Canvas, cx: Float, cy: Float, accent: Int) {
        fun page(dir: Float) = Path().apply {
            moveTo(cx, cy - 34f)
            quadTo(cx + dir * 30f, cy - 52f, cx + dir * 64f, cy - 42f)
            lineTo(cx + dir * 64f, cy + 36f)
            quadTo(cx + dir * 30f, cy + 26f, cx, cy + 44f)
            close()
        }
        canvas.drawPath(page(-1f), fillPaint(accent))
        canvas.drawPath(page(1f), fillPaint(Color.WHITE))
        canvas.drawLine(cx, cy - 34f, cx, cy + 44f, strokePaint(Color.argb(150, 0, 0, 0), 4f))
    }

    private fun drawHistoryIcon(canvas: Canvas, cx: Float, cy: Float, accent: Int) {
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 10f
            strokeCap = Paint.Cap.ROUND
            color = accent
        }
        canvas.drawArc(RectF(cx - 48f, cy - 48f, cx + 48f, cy + 48f), -50f, 290f, false, ring)
        val arrow = Path().apply {
            moveTo(cx - 60f, cy - 22f)
            lineTo(cx - 38f, cy - 42f)
            lineTo(cx - 34f, cy - 12f)
            close()
        }
        canvas.drawPath(arrow, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })

        // Play-trekant i midten
        val play = Path().apply {
            moveTo(cx - 14f, cy - 22f)
            lineTo(cx + 26f, cy)
            lineTo(cx - 14f, cy + 22f)
            close()
        }
        canvas.drawPath(play, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
    }

    /** Lydkilde med bølger ut til høyre. */
    private fun drawSoundWavesIcon(canvas: Canvas, cx: Float, cy: Float, accent: Int) {
        val x = cx - 36f
        canvas.drawCircle(x, cy, 13f, fillPaint(Color.WHITE))
        for ((i, r) in floatArrayOf(34f, 58f, 82f).withIndex()) {
            val color = if (i == 1) Color.WHITE else accent
            canvas.drawArc(RectF(x - r, cy - r, x + r, cy + r), -42f, 84f, false, strokePaint(color, 10f))
        }
    }

    private fun drawLibraryIcon(canvas: Canvas, cx: Float, cy: Float, accent: Int) {
        val discOuter = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        canvas.drawCircle(cx, cy, 52f, discOuter)
        val groove = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = Color.argb(140, 20, 16, 36)
        }
        canvas.drawCircle(cx, cy, 36f, groove)
        val centerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawCircle(cx, cy, 17f, centerFill)
        val spindle = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#141024") }
        canvas.drawCircle(cx, cy, 6f, spindle)
    }

    private fun drawNrkChannelBadge(canvas: Canvas, cx: Float, cy: Float, accent: Int, code: String) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
        val r = RectF(cx - 68f, cy - 40f, cx + 68f, cy + 40f)
        canvas.drawRoundRect(r, 20f, 20f, fill)
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = if (code.length >= 4) 36f else 44f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(code, cx, cy + (tp.textSize * 0.35f), tp)
    }
}
