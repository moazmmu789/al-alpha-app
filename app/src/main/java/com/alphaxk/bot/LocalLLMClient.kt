package com.alphaxk.bot

import android.content.Context
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

class LocalLLMClient(private val context: Context) {
    private var llmInference: LlmInference? = null
    private val executor = Executors.newSingleThreadExecutor()
    var isReady = false
        private set

    fun initialize(onStatus: (String) -> Unit) {
        executor.execute {
            try {
                onStatus("جاري تجهيز نموذج الذكاء الاصطناعي المحلي...")
                val modelFile = File(context.filesDir, "model.bin")

                if (!modelFile.exists()) {
                    onStatus("جاري نسخ نموذج الـ AI من الـ assets...")
                    context.assets.open("model.bin").use { input ->
                        FileOutputStream(modelFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                }

                val options = LlmInference.LlmInferenceOptions.builder()
                    .setModelPath(modelFile.absolutePath)
                    .setMaxTokens(256)
                    .setTemperature(0.7f)
                    .setTopK(40)
                    .build()

                llmInference = LlmInference.createFromOptions(context, options)
                isReady = true
                onStatus("النموذج اصبح جاهز للعمل بدون إنترنت!")
            } catch (e: Exception) {
                isReady = false
                onStatus("خطأ في تحميل النموذج: ${e.localizedMessage}")
            }
        }
    }

    fun getResponse(prompt: String, callback: (String) -> Unit) {
        if (!isReady || llmInference == null) {
            callback("{\"action\": \"speak\", \"text\": \"النموذج لم يستعد بعد، انتظر ثواني...\"}")
            return
        }

        executor.execute {
            try {
                val systemPrompt = """
                    أنت مساعد ذكي على الهاتف، وتفهم العامية المصرية. أنت مساعد آلي لفتح التطبيقات وقراءة الشاشة.
                    أجب فقط بدون أي شرح إضافي، فقط بصيغة JSON يد بسيطة:
                    - لفتح تطبيق: {"action": "open", "target": "اسم التطبيق"}
                    - لإرسال رسالة: {"action": "send_msg", "contact": "اسم الشخص", "msg": "نص الرسالة"}
                    - للاتصال: {"action": "type", "text": "الكتابة في الخانة الحالية"}
                    - للضغط على عنصر بالكاميرا: {"action": "click", "target": "اسم الزر"}
                    - للضغط بإحداثيات: {"action": "tap", "x": 500, "y": 1000}
                    - لقراءة الشاشة: {"action": "read"}
                    - للرجوع للخلف: {"action": "back"}
                    - للرد الصوتي العادي: {"action": "speak", "text": "الرد الصوتي العادي"}
                    
                    إذن المستخدم: $prompt
                    JSON:
                """.trimIndent()

                val rawResult = llmInference?.generateResponse(systemPrompt) ?: ""
                val cleanJson = rawResult
                    .substringAfter("{", "{")
                    .substringBeforeLast("}", "}")

                if (cleanJson.isNotEmpty()) {
                    callback(cleanJson)
                } else {
                    callback("{\"action\": \"speak\", \"text\": \"${rawResult.replace("\"", "'")}\"}")
                }
            } catch (e: Exception) {
                callback("{\"action\": \"speak\", \"text\": \"حصل خطأ أثناء المعالجة\"}")
            }
        }
    }
}
