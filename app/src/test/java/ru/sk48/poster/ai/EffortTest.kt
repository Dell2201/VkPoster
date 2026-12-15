package ru.sk48.poster.ai
import org.junit.Assert.*
import org.junit.Test
import ru.sk48.poster.BuildConfig

class EffortTest {
    @Test fun oldInstall() {
        for (key in listOf(null,"disabled","none","unknown")) {
            val p = Effort.from(key).options()
            assertEquals("disabled",p.getJSONObject("thinking").getString("type"))
            assertFalse(p.has("reasoning_effort"))
            assertEquals(1200,p.getInt("max_tokens"))
        }
    }
    @Test fun supportedLevels() {
        assertEquals(listOf("none","low","high","max"),Effort.entries.map { it.key })
        for (key in listOf("low","high","max")) {
            val p = Effort.from(key).options()
            assertEquals("enabled",p.getJSONObject("thinking").getString("type"))
            assertEquals(key,p.getString("reasoning_effort"))
            assertFalse(p.has("temperature"))
            assertTrue(p.getInt("max_tokens") > 1200)
        }
    }
    @Test fun versionAvailable() { assertTrue(BuildConfig.VERSION_NAME.isNotBlank()) }
}
