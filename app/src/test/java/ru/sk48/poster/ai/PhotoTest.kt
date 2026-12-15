package ru.sk48.poster.ai
import org.junit.Test
import org.junit.Assert.*
import java.util.Base64
class PhotoTest {
    @Test fun fullResolution() {
        val prep = ru.sk48.poster.media.ImagePrep
        assertEquals(1920, prep.limit(true))
        assertEquals(90, prep.quality(true))
        assertEquals(88, prep.quality(false))
        for (side in listOf(1200,1920,2049,3024,3840,4032,8000)) {
            assertTrue(side / prep.sampleSize(side,true) >= minOf(1920,side))
        }
    }
    @Test fun installationDetails() {
        for (style in listOf("", "Пиши коротко")) {
            val text = DeepSeek.systemPrompt(ru.sk48.poster.COMMUNITIES[0],style)
            assertTrue(text.contains("правила компании из описания"))
            assertTrue(text.contains("каждый снимок") && text.contains("шкаф") && text.contains("балкон"))
        }
    }
    @Test fun styleAndFixedRules() {
        val group = ru.sk48.poster.COMMUNITIES[1]
        val standard = DeepSeek.systemPrompt(group, "")
        assertTrue(standard.contains("без пафоса"))
        assertFalse(standard.contains("цепляющий первый абзац"))
        assertFalse(standard.contains("12 000"))
        val custom = DeepSeek.systemPrompt(group, "Пиши одним абзацем")
        assertTrue(custom.contains("Пиши одним абзацем"))
        assertFalse(custom.contains("тефлоновой"))
        assertTrue(custom.contains(group.phone) && custom.contains(group.site) && custom.contains("не упоминай стоимость"))
        assertFalse(custom.contains(ru.sk48.poster.COMMUNITIES[0].phone))
    }
    @Test fun imagesWithoutPriceOrTopic() {
        val photos = (1..10).map { byteArrayOf(-1,-40,it.toByte(),-1,-39) }
        val blocks = DeepSeek.parts("", "  ", photos)
        assertEquals(11,blocks.length())
        assertTrue(blocks.getJSONObject(0).getString("text").contains("не упоминай стоимость"))
        photos.forEachIndexed { i, b ->
            val block = blocks.getJSONObject(i+1)
            assertEquals("image_url",block.getString("type"))
            assertEquals("data:image/jpeg;base64,"+Base64.getEncoder().encodeToString(b),block.getJSONObject("image_url").getString("url"))
        }
    }
    @Test fun optionalPrice() {
        assertTrue(DeepSeek.priceMatches("Монтаж в городе", ""))
        assertFalse(DeepSeek.priceMatches("Цена по запросу", ""))
        assertFalse(DeepSeek.priceMatches("Монтаж 10000 ₽", ""))
        assertTrue(DeepSeek.priceMatches("Монтаж 10 000 ₽", "10 000 ₽"))
        assertFalse(DeepSeek.priceMatches("Монтаж", "10 000 ₽"))
    }
    @Test fun priceMustNotBePartOfAnotherNumber() {
        for (amount in listOf("10000", "21000", "110001", "1000,50", "1000.50", "1000 000")) {
            assertFalse(amount, DeepSeek.priceMatches("Монтаж $amount ₽", "1000"))
        }
        assertFalse(DeepSeek.priceMatches("110 000 ₽", "10 000 ₽"))
        assertFalse(DeepSeek.priceMatches("1\u202f000 ₽", "000 ₽"))
        assertFalse(DeepSeek.priceMatches("Монтаж 10000 ₽", "10 000 ₽"))
        assertTrue(DeepSeek.priceMatches("10000 или 1000, включая монтаж", "1000"))
        assertTrue(DeepSeek.priceMatches("Цена: 10 000 ₽ (монтаж).", "10 000 ₽ (монтаж)"))
        assertTrue(DeepSeek.priceMatches("Цена: 1000.50.", "1000.50"))
    }
    @Test fun textOnly() {
        val parts = DeepSeek.parts("Чистка", "2 500 ₽", emptyList())
        assertEquals(1,parts.length())
        assertTrue(parts.getJSONObject(0).getString("text").contains("2 500 ₽"))
    }
}