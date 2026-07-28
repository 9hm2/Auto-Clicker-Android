package hu.horvath.autoclicker.data

import hu.horvath.autoclicker.engine.ClickPoint
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileSerializationTest {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun `profile survives json round trip`() {
        val profile = Profile(
            name = "Teszt",
            points = listOf(
                ClickPoint(id = 1, xNorm = 0.25f, yNorm = 0.75f, delayMs = 300, holdMs = 40),
                ClickPoint(id = 2, xNorm = 0.5f, yNorm = 0.5f, enabled = false),
            ),
        )
        val decoded = json.decodeFromString<Profile>(json.encodeToString(profile))
        assertEquals(profile, decoded)
    }

    @Test
    fun `unknown keys are ignored for forward compatibility`() {
        val raw = """
            {"name":"Régi","points":[],"schemaVersion":1,"newFieldFromFuture":true}
        """.trimIndent()
        val decoded = json.decodeFromString<Profile>(raw)
        assertEquals("Régi", decoded.name)
        assertEquals(1, decoded.schemaVersion)
    }

    @Test
    fun `missing optional fields fall back to defaults`() {
        val raw = """{"name":"Minimál"}"""
        val decoded = json.decodeFromString<Profile>(raw)
        assertEquals(Profile.CURRENT_SCHEMA_VERSION, decoded.schemaVersion)
        assertEquals(emptyList<ClickPoint>(), decoded.points)
    }
}
