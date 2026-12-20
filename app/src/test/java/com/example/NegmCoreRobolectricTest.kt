package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ai.PocketPalConnector
import com.example.model.IntentCategory
import com.example.system.ActionEngine
import com.example.system.NegmAccessibilityService
import com.example.system.PermissionManager
import com.example.system.ScreenUnderstanding
import com.example.voice.WakeWordEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NegmCoreRobolectricTest {

    private lateinit var context: Context
    private lateinit var actionEngine: ActionEngine
    private lateinit var pocketPal: PocketPalConnector

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        actionEngine = ActionEngine(
            context = context,
            screenUnderstanding = ScreenUnderstanding(),
            permissionManager = PermissionManager(context),
        )
        pocketPal = PocketPalConnector()
    }

    @Test
    fun `app name matches NEGM AI`() {
        assertEquals("NEGM AI", context.getString(R.string.app_name))
    }

    @Test
    fun `wake word detects English and Egyptian Arabic phrases`() {
        assertEquals("", WakeWordEngine.extractTrailingAfterWakeWord("Hey NEGM"))
        assertEquals("افتح واتساب", WakeWordEngine.extractTrailingAfterWakeWord("يا نجم افتح واتساب"))
        assertEquals("الساعة كام", WakeWordEngine.extractTrailingAfterWakeWord("هاي نجم، الساعة كام؟"))
        assertNull(WakeWordEngine.extractTrailingAfterWakeWord("عايز اشوف فيلم نجمات الليل"))
        assertNull(WakeWordEngine.extractTrailingAfterWakeWord("ازيك النهارده"))
    }

    @Test
    fun `intent detection classifies Egyptian Arabic requests accurately`() {
        assertEquals(IntentCategory.SCREEN_ANALYSIS, actionEngine.detectCategory("اقرأ الشاشة"))
        assertEquals(IntentCategory.SCREEN_ANALYSIS, actionEngine.detectCategory("ايه اللي على الشاشة"))
        assertEquals(IntentCategory.NOTIFICATIONS, actionEngine.detectCategory("اقرأ الإشعارات"))
        assertEquals(IntentCategory.STOP_LISTENING, actionEngine.detectCategory("وقف الاستماع"))
        assertEquals(IntentCategory.COMMAND, actionEngine.detectCategory("افتح واتساب"))
        assertEquals(IntentCategory.SEARCH, actionEngine.detectCategory("ابحث عن الذكاء الاصطناعي"))
        assertEquals(IntentCategory.QUESTION, actionEngine.detectCategory("اشرح لي نظرية النسبية"))
    }

    @Test
    fun `sensitive call and message actions require explicit confirmation`() {
        val callResult = actionEngine.tryHandleDirectCommand("اتصل بـ 01012345678", allowWebSearch = false)
        assertNotNull(callResult)
        assertNotNull(callResult?.pendingConfirmation)
        assertEquals(ActionEngine.ACTION_DIAL, callResult?.pendingConfirmation?.actionType)

        val smsResult = actionEngine.tryHandleDirectCommand("ابعت رسالة لأحمد", allowWebSearch = false)
        assertNotNull(smsResult)
        assertNotNull(smsResult?.pendingConfirmation)
        assertEquals(ActionEngine.ACTION_SMS, smsResult?.pendingConfirmation?.actionType)

        val deleteResult = actionEngine.tryHandleDirectCommand("احذف الملف ده", allowWebSearch = false)
        assertNotNull(deleteResult)
        assertFalse(deleteResult!!.success)
    }

    @Test
    fun `alarm parser handles Arabic colon and evening hours`() {
        assertEquals(7 to 30, actionEngine.extractHourMinute("اضبط منبه 7:30"))
        assertEquals(21 to 0, actionEngine.extractHourMinute("منبه الساعة 9 بالليل"))
        assertEquals(6 to 0, actionEngine.extractHourMinute("اضبط منبه 6"))
    }

    @Test
    fun `pocketpal url validation and openai json parsers work cleanly`() {
        assertTrue(pocketPal.isValidUrl("http://127.0.0.1:8080/v1"))
        assertTrue(pocketPal.isValidUrl("192.168.1.50:8080/v1"))
        assertFalse(pocketPal.isValidUrl("ftp://invalid-host"))

        val models = pocketPal.parseModelsResponse(
            """{"data":[{"id":"qwen2.5-3b-instruct"},{"id":"gemma-2b"}]}""",
        )
        assertEquals(listOf("qwen2.5-3b-instruct", "gemma-2b"), models)

        val reply = pocketPal.parseCompletionText(
            """{"choices":[{"message":{"role":"assistant","content":"أهلاً بيك يا نجم!"}}]}""",
        )
        assertEquals("أهلاً بيك يا نجم!", reply)
    }

    @Test
    fun `accessibility blocks banking and password manager packages`() {
        assertTrue(NegmAccessibilityService.isSensitivePackage("com.egypt.instapay.app"))
        assertTrue(NegmAccessibilityService.isSensitivePackage("com.cib.mobilebanking"))
        assertTrue(NegmAccessibilityService.isSensitivePackage("com.x8bit.bitwarden"))
        assertFalse(NegmAccessibilityService.isSensitivePackage("com.google.android.youtube"))
    }
}
