package hu.horvath.autoclicker.data

import hu.horvath.autoclicker.engine.ClickPoint
import kotlinx.serialization.Serializable

@Serializable
data class Profile(
    val name: String,
    val points: List<ClickPoint> = emptyList(),
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        const val DEFAULT_NAME = "Alapértelmezett"
    }
}
