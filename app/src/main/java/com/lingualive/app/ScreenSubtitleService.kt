package com.lingualive.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import com.google.mlkit.vision.text.korean.KoreanTextRecognizerOptions
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.nl.translate.TranslateLanguage
import java.nio.ByteBuffer

/** Screen capture OCR prototype. Captures user-approved screen frames and translates subtitle text. */
class ScreenSubtitleService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var imageReader: ImageReader? = null
    private var virtualDisplay: android.hardware.display.VirtualDisplay? = null
    private var windowManager: WindowManager? = null
    private var panel: TextView? = null
    private val latinOcr = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val chineseOcr = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    private val japaneseOcr = TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
    private val koreanOcr = TextRecognition.getClient(KoreanTextRecognizerOptions.Builder().build())
    private val devanagariOcr = TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
    private val languageId = LanguageIdentification.getClient()
    private var translator: Translator? = null
    private var translatorLanguage: String? = null
    private var lastScreenText = ""
    private var lastTranslation = ""
    private var frameBusy = false
    private var lastFrameTime = 0L
    private var screenWidth = 0
    private var screenHeight = 0

    override fun onCreate() {
        super.onCreate()
        makeChannel()
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setContentTitle("LinguaLive screen translation")
            .setContentText("Reading visible subtitle text")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .build()
        startForeground(NOTIFICATION_ID, notification)
        createOverlay()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        val resultData = intent?.getParcelableExtra<Intent>(EXTRA_RESULT_DATA)
        if (resultCode == 0 || resultData == null) {
            show("LinguaLive\nScreen permission was not provided. Start Screen Translation again.")
            stopSelf()
            return START_NOT_STICKY
        }
        startCapture(resultCode, resultData)
        return START_NOT_STICKY
    }

    private fun makeChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL, "LinguaLive screen translation", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun createOverlay() {
        if (!android.provider.Settings.canDrawOverlays(this)) return
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        panel = TextView(this).apply {
            text = "LinguaLive\nWaiting for screen…"
            setTextColor(0xFFFFFFFF.toInt())
            textSize = 17f
            setPadding(26, 18, 26, 18)
            setBackgroundColor(0xDD171A20.toInt())
        }
        val params = WindowManager.LayoutParams(
            (resources.displayMetrics.widthPixels * 0.92f).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_SECURE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (resources.displayMetrics.heightPixels * 0.58f).toInt()
        }
        runCatching { windowManager?.addView(panel, params) }
    }

    private fun show(value: String) {
        handler.post { panel?.text = value }
    }

    private fun startCapture(resultCode: Int, data: Intent) {
        if (projection != null) return
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = manager.getMediaProjection(resultCode, data)
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager?.defaultDisplay?.getRealMetrics(metrics) ?: run {
            metrics.widthPixels = resources.displayMetrics.widthPixels
            metrics.heightPixels = resources.displayMetrics.heightPixels
        }
        screenWidth = metrics.widthPixels
        screenHeight = metrics.heightPixels
        val density = metrics.densityDpi
        imageReader = ImageReader.newInstance(screenWidth, screenHeight, PixelFormat.RGBA_8888, 2)
        imageReader?.setOnImageAvailableListener({ reader ->
            val now = System.currentTimeMillis()
            if (frameBusy || now - lastFrameTime < FRAME_INTERVAL_MS) {
                reader.acquireLatestImage()?.close()
                return@setOnImageAvailableListener
            }
            val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
            lastFrameTime = now
            frameBusy = true
            val bitmap = imageToBitmap(image)
            image.close()
            if (bitmap == null) {
                frameBusy = false
                return@setOnImageAvailableListener
            }
            readScreen(bitmap)
        }, handler)
        projection?.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                stopSelf()
            }
        }, handler)
        virtualDisplay = projection?.createVirtualDisplay(
            "LinguaLiveScreenOCR", screenWidth, screenHeight, density,
            android.hardware.display.DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface, null, handler
        )
        show("LinguaLive\nReading on-screen subtitles…")
    }

    private fun imageToBitmap(image: Image): Bitmap? {
        val plane = image.planes.firstOrNull() ?: return null
        val buffer: ByteBuffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * screenWidth
        val paddedWidth = screenWidth + rowPadding / pixelStride
        val padded = Bitmap.createBitmap(paddedWidth, screenHeight, Bitmap.Config.ARGB_8888)
        buffer.rewind()
        padded.copyPixelsFromBuffer(buffer)
        val cropped = Bitmap.createBitmap(padded, 0, 0, screenWidth, screenHeight)
        if (cropped !== padded) padded.recycle()
        return cropped
    }

    private fun readScreen(bitmap: Bitmap) {
        // Restrict OCR to the central lower video area where captions normally appear.
        val left = (bitmap.width * 0.06f).toInt()
        val top = (bitmap.height * SUBTITLE_REGION_TOP).toInt()
        val right = (bitmap.width * 0.94f).toInt()
        val bottom = (bitmap.height * SUBTITLE_REGION_BOTTOM).toInt()
        val subtitleRegion = Bitmap.createBitmap(bitmap, left, top,
            (right - left).coerceAtLeast(1), (bottom - top).coerceAtLeast(1))
        bitmap.recycle()

        val input = InputImage.fromBitmap(subtitleRegion, 0)
        val latinTask = latinOcr.process(input)
        val chineseTask = chineseOcr.process(input)
        Tasks.whenAllComplete(listOf(latinTask, chineseTask)).addOnCompleteListener {
            val firstPass = extractSubtitleLines(
                listOfNotNull(
                    if (latinTask.isSuccessful) latinTask.result else null,
                    if (chineseTask.isSuccessful) chineseTask.result else null
                ), subtitleRegion.width, subtitleRegion.height
            )
            if (firstPass.isNotBlank()) {
                subtitleRegion.recycle()
                finishRecognition(firstPass)
            } else {
                // Fallback OCR uses the same position filter; it cannot read arbitrary UI text.
                val japaneseTask = japaneseOcr.process(input)
                val koreanTask = koreanOcr.process(input)
                val devanagariTask = devanagariOcr.process(input)
                Tasks.whenAllComplete(listOf(japaneseTask, koreanTask, devanagariTask)).addOnCompleteListener {
                    val fallback = extractSubtitleLines(
                        listOfNotNull(
                            if (japaneseTask.isSuccessful) japaneseTask.result else null,
                            if (koreanTask.isSuccessful) koreanTask.result else null,
                            if (devanagariTask.isSuccessful) devanagariTask.result else null
                        ), subtitleRegion.width, subtitleRegion.height
                    )
                    subtitleRegion.recycle()
                    finishRecognition(fallback)
                }
            }
        }
    }

    private fun extractSubtitleLines(results: List<Text>, regionWidth: Int, regionHeight: Int): String {
        val candidates = results.flatMap { it.textBlocks }.flatMap { it.lines }.mapNotNull { line ->
            val box = line.boundingBox ?: return@mapNotNull null
            val centreX = box.centerX().toFloat() / regionWidth
            val centreY = box.centerY().toFloat() / regionHeight
            val widthRatio = box.width().toFloat() / regionWidth
            val heightRatio = box.height().toFloat() / regionHeight
            if (centreX !in 0.18f..0.82f) return@mapNotNull null
            if (centreY !in 0.12f..0.96f) return@mapNotNull null
            if (widthRatio < 0.08f || heightRatio > 0.22f) return@mapNotNull null
            line to box.centerY()
        }.distinctBy { it.first.text.trim() }

        if (candidates.isEmpty()) return ""
        val lowestY = candidates.maxOf { it.second }
        return candidates
            .filter { lowestY - it.second <= regionHeight * 0.20f }
            .sortedBy { it.second }
            .map { it.first.text.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun finishRecognition(candidate: String) {
        frameBusy = false
        if (candidate.isNotBlank() && !candidate.equals(lastScreenText, ignoreCase = true)) {
            lastScreenText = candidate
            translateVisibleText(candidate)
        }
    }

    private fun extractBottomLines(latinTask: com.google.android.gms.tasks.Task<com.google.mlkit.vision.text.Text>,
                                 chineseTask: com.google.android.gms.tasks.Task<com.google.mlkit.vision.text.Text>,
                                 regionHeight: Int): String {
        val gathered = mutableListOf<Pair<Int, String>>()
        if (latinTask.isSuccessful) latinTask.result.textBlocks.forEach { block ->
            block.lines.forEach { line ->
                val box = line.boundingBox
                if (box != null && box.centerY() > regionHeight * 0.08) gathered.add(box.top to line.text)
            }
        }
        if (chineseTask.isSuccessful) chineseTask.result.textBlocks.forEach { block ->
            block.lines.forEach { line ->
                val box = line.boundingBox
                if (box != null && box.centerY() > regionHeight * 0.08) gathered.add(box.top to line.text)
            }
        }
        return gathered.sortedBy { it.first }.map { it.second }.distinct().joinToString(" ")
    }

    private fun chooseText(latin: String, chinese: String): String {
        // If both engines return text, use the longer reading as a simple first-pass heuristic.
        return if (chinese.length > latin.length) chinese else latin
    }

    private fun translateVisibleText(text: String) {
        show("Recognized:\n$text\n\nDetecting language…")
        languageId.identifyLanguage(text).addOnSuccessListener { tag ->
            if (tag == "und" || tag.isBlank()) {
                show("Text:\n$text\n\nCouldn't identify language")
                return@addOnSuccessListener
            }
            if (tag.startsWith("en")) {
                show(text)
                return@addOnSuccessListener
            }
            val source = TranslateLanguage.fromLanguageTag(tag)
            if (source == null) {
                show("Text:\n$text\n\nLanguage not supported for translation")
                return@addOnSuccessListener
            }
            if (translator == null || translatorLanguage != source) {
                translator?.close()
                translatorLanguage = source
                translator = Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(source).setTargetLanguage(TranslateLanguage.ENGLISH).build())
            }
            val active = translator ?: return@addOnSuccessListener
            show("Translating…\n$text")
            active.downloadModelIfNeeded().addOnSuccessListener {
                active.translate(text).addOnSuccessListener { translated ->
                    if (translated != lastTranslation) {
                        lastTranslation = translated
                        show(translated)
                    }
                }.addOnFailureListener { show("Translation failed\n$text") }
            }.addOnFailureListener { show("Could not download language model\nConnect to the internet and retry") }
        }.addOnFailureListener {
            show("Couldn't identify language\n$text")
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        virtualDisplay?.release()
        virtualDisplay = null
        imageReader?.setOnImageAvailableListener(null, null)
        imageReader?.close()
        imageReader = null
        projection?.stop()
        projection = null
        translator?.close()
        translator = null
        latinOcr.close()
        chineseOcr.close()
        japaneseOcr.close()
        koreanOcr.close()
        devanagariOcr.close()
        languageId.close()
        panel?.let { runCatching { windowManager?.removeView(it) } }
        panel = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val EXTRA_RESULT_CODE = "screen_result_code"
        const val EXTRA_RESULT_DATA = "screen_result_data"
        private const val CHANNEL = "lingualive_screen_ocr"
        private const val NOTIFICATION_ID = 22
        private const val SUBTITLE_REGION_TOP = 0.62f
        private const val SUBTITLE_REGION_BOTTOM = 0.96f
        private const val FRAME_INTERVAL_MS = 850L
    }
}
