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
                
                // نسخ النموذج من assets إلى الذاكرة الداخلية أول مرة فقط
                if (!modelFile.exists()) {
                    context.assets.open("model.bin").use { input ->
                        FileOutputStream(modelFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                }

                val options = LlmInference.LlmInferenceOptions.builder()
                    .setModelPath(modelFile.absolutePath)
                    .setMaxTokens(256)
                    .setTemperature(0.2f)
                    .setTopK(40)
                    .build()

                llmInference = LlmInference.createFromOptions(context, options)
                isReady = true
                onStatus("النموذج المحلي جاهز للعمل بدون إنترنت!")
            } catch (e: Exception) {
                isReady = false
                onStatus("خطأ في تحميل النموذج المحلي: تأكد من وجود model.bin في مجلد assets")
            }
        }
    }

    fun getResponse(prompt: String, callback: (String) -> Unit) {
        if (!isReady || llmInference == null) {
            callback("""{"action": "speak", "text": "النموذج لسه بيجهز، استنى ثواني."}""")
            return
        }

        executor.execute {
            try {
                val systemPrompt = """
                    أنت مساعد ذكي اسمك AlphaBot تعمل محلياً على الهاتف وتفهم العامية المصرية.
                    رد بصيغة JSON فقط بدون أي شرح إضافي:
                    - لفتح تطبيق: {"action": "open", "target": "اسم التطبيق"}
                    - لإرسال رسالة: {"action": "send_msg", "contact": "اسم الشخص", "msg": "نص الرسالة"}
                    - للكتابة في الخانة الحالية: {"action": "type", "text": "النص"}
                    - للضغط على عنصر بالشاشة: {"action": "click", "target": "اسم الزر"}
                    - لحقن لمسة بالإحداثيات: {"action": "tap", "x": 500, "y": 1000}
                    - لقراءة الشاشة: {"action": "read"}
                    - للرجوع للخلف: {"action": "back"}
                    - للرد الصوتي العادي: {"action": "speak", "text": "الرد"}
                    
                    أمر المستخدم: $prompt
                    JSON:
                """.trimIndent()

                val rawResult = llmInference?.generateResponse(systemPrompt) ?: ""
                val cleanJson = rawResult
                    .substringAfter("{", "")
                    .substringBeforeLast("}", "")
                
                if (cleanJson.isNotEmpty()) {
                    callback("{$cleanJson}")
                } else {
                    callback("""{"action": "speak", "text": "${rawResult.replace("\"", "'")}"}""")
                }
            } catch (e: Exception) {
                callback("""{"action": "speak", "text": "حصل خطأ أثناء التفكير."}""")
            }
        }
    }
}
