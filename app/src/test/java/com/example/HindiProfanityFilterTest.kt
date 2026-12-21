package com.example

import com.example.data.moderation.HindiProfanityFilter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HindiProfanityFilterTest {

    @Test
    fun blocksDirectRomanizedHindiAbuse() {
        val abusiveSamples = listOf(
            "tu madarchod hai",
            "bhenchod mat bol",
            "bhosdike chup reh",
            "chutiya room hai",
            "harami insaan",
            "kamina dost",
            "gandu kahin ka",
            "kutta hai tu",
            "randi mat bol",
            "saale chup",
            "bc kya kar raha hai",
            "mc band kar",
            "bsdk nikal"
        )
        abusiveSamples.forEach { sample ->
            val res = HindiProfanityFilter.checkChatMessage(sample)
            assertTrue("Expected '$sample' to be blocked", res.isBlocked)
        }
    }

    @Test
    fun blocksDevanagariHindiAbuse() {
        val devanagariSamples = listOf(
            "मादरचोद चुप रह",
            "बहनचोद क्या बोल रहा है",
            "चूतिया है क्या",
            "भोसड़ीके बाहर जा",
            "कमीना आदमी",
            "हरामी कहीं का",
            "रंडी मत बोल",
            "गांडू चुप कर"
        )
        devanagariSamples.forEach { sample ->
            val res = HindiProfanityFilter.checkChatMessage(sample)
            assertTrue("Expected Devanagari '$sample' to be blocked", res.isBlocked)
        }
    }

    @Test
    fun blocksObfuscatedLeetspeakElongatedAndSpacedEvasion() {
        val evasionSamples = listOf(
            "chutiiiiyaaa",
            "m@darch0d",
            "b5dk",
            "b.c",
            "m c",
            "b-h-o-s-d-i",
            "chut1ya",
            "bhench00d",
            "bcccc",
            "teri maa ki",
            "behen ke lode"
        )
        evasionSamples.forEach { sample ->
            val res = HindiProfanityFilter.checkChatMessage(sample)
            assertTrue("Expected obfuscated '$sample' to be blocked", res.isBlocked)
        }
    }

    @Test
    fun allowsNormalCleanHindiAndEnglishMessages() {
        val cleanSamples = listOf(
            "Namaste bhai kaise ho?",
            "Aaj raat music room mein milte hain!",
            "Welcome to our public music class because sales are growing",
            "Salary aur document dono ready hain",
            "Good evening friends, let's sing Bollywood songs together",
            "नमस्ते दोस्तों, आज का दिन बहुत अच्छा है!",
            "Super fun room! Thank you host",
            "👍🔥🎉"
        )
        cleanSamples.forEach { sample ->
            val res = HindiProfanityFilter.checkChatMessage(sample)
            assertFalse("Expected clean message '$sample' NOT to be blocked", res.isBlocked)
        }
    }

    @Test
    fun blocksAbusiveRoomTitleAndDescription() {
        assertTrue(HindiProfanityFilter.checkRoomMetadata("Madarchod Club", "Chill").isBlocked)
        assertTrue(HindiProfanityFilter.checkRoomMetadata("Chill Lounge", "No chutiya allowed").isBlocked)
        assertFalse(HindiProfanityFilter.checkRoomMetadata("Bollywood Acoustic Night", "Friendly late night songs & chai").isBlocked)
    }
}
