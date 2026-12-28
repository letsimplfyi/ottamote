package dev.ottamote

import org.junit.Assert.assertEquals
import org.junit.Test

class SupportTest {
    @Test
    fun upiLinkUsesFounderVpaAndAmount() {
        assertEquals(
            "upi://pay?pa=vysakh.6294-4@waaxis&pn=Ottamote&am=50.00&cu=INR&tn=Support%20Ottamote",
            upiLink(50),
        )
    }
}
