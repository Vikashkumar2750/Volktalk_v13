package com.example

import com.example.data.moderation.HindiProfanityFilter
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatLanguageFilterTest {

    private fun blocked(text: String) = HindiProfanityFilter.checkChatMessage(text).isBlocked

    private fun assertAllBlocked(vararg samples: String) =
        assertEquals("These should be blocked", emptyList<String>(), samples.filterNot(::blocked))

    private fun assertAllAllowed(vararg samples: String) =
        assertEquals("These should be allowed", emptyList<String>(), samples.filter(::blocked))

    @Test
    fun blocksEnglishAbuse() = assertAllBlocked(
        "fuck you", "What the FUCK", "you son of a bitch", "asshole", "you are a bastard", "bullshit",
        "shut up dickhead", "motherfuckers", "stfu", "such a slut", "nigga please", "kill yourself"
    )

    @Test
    fun blocksAdultWordsInEnglishAndHindi() = assertAllBlocked(
        "send nudes", "sex chat karoge", "sexy girl", "porn dekho", "show boobs", "nangi photo bhejo",
        "blue film", "सेक्स करोगी", "नंगी फोटो", "पोर्न देखो", "call girl chahiye"
    )

    @Test
    fun blocksDisguisedSpellings() = assertAllBlocked(
        "f*ck off", "s*x", "b**ch", "f u c k", "f.u.c.k", "fu ck", "fuuuuck", "5ex", "s3xy", "a\$\$hole", "@ss",
        "sh1t", "p0rn", "bi\u200Btch", "@Aarav fuck you", "@bc"
    )

    @Test
    fun blocksHindiAbuseInBothScripts() = assertAllBlocked(
        "chodunga tujhe", "sale chup", "साले चुप", "गांड", "लंड", "भोसड़ीके", "भोसड\u093Cीके", "madarchod", "randi"
    )

    @Test
    fun allowsOrdinaryMessages() = assertAllAllowed(
        "class assignment pass ho gaya", "cocktail party", "Sussex and Essex", "breast cancer awareness",
        "bhabhi ji namaste", "chhod do yaar", "chhodo na", "bus chhut gayi", "garmi ki chuttiyan", "chhutti hai aaj",
        "Flipkart sale today", "branding and marketing", "Laura is here", "score is 455", "4 5 5", "call me at 98745 55123",
        "pakki baat hai", "thorny rose", "popcorn khaoge", "@Aarav gaana gao", "@Neha Sharma kaisi ho?", "5*3 kitna hota hai",
        "*hello* everyone", "मसाला डोसा", "ब्रांड नया है", "लंडन जा रहा हूँ", "गांडीव धनुष", "फकीर बाबा", "इंग्लंड जीत गया"
    )
}
