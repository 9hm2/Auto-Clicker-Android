package hu.horvath.autoclicker.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessibilityUtilsTest {
    private val pkg = "hu.horvath.autoclicker"
    private val cls = "hu.horvath.autoclicker.service.ClickAccessibilityService"
    private val flat = "$pkg/$cls"

    @Test
    fun `null string is not enabled`() {
        assertFalse(AccessibilityUtils.isServiceEnabled(null, pkg, cls))
    }

    @Test
    fun `empty string is not enabled`() {
        assertFalse(AccessibilityUtils.isServiceEnabled("", pkg, cls))
    }

    @Test
    fun `blank string is not enabled`() {
        assertFalse(AccessibilityUtils.isServiceEnabled("   ", pkg, cls))
    }

    @Test
    fun `exact match is enabled`() {
        assertTrue(AccessibilityUtils.isServiceEnabled(flat, pkg, cls))
    }

    @Test
    fun `trailing colon is tolerated`() {
        assertTrue(AccessibilityUtils.isServiceEnabled("$flat:", pkg, cls))
    }

    @Test
    fun `leading colon is tolerated`() {
        assertTrue(AccessibilityUtils.isServiceEnabled(":$flat", pkg, cls))
    }

    @Test
    fun `match among multiple entries`() {
        val value = "com.example.other/com.example.other.Service:$flat:com.foo/.Bar"
        assertTrue(AccessibilityUtils.isServiceEnabled(value, pkg, cls))
    }

    @Test
    fun `relative class name matches`() {
        val relative = "$pkg/.service.ClickAccessibilityService"
        assertTrue(AccessibilityUtils.isServiceEnabled(relative, pkg, cls))
    }

    @Test
    fun `other package with same prefix does not match`() {
        val impostor = "hu.horvath.autoclicker2/hu.horvath.autoclicker2.Service"
        assertFalse(AccessibilityUtils.isServiceEnabled(impostor, pkg, cls))
    }

    @Test
    fun `our package prefix inside another entry does not match`() {
        val value = "$pkg.evil/$cls"
        assertFalse(AccessibilityUtils.isServiceEnabled(value, pkg, cls))
    }

    @Test
    fun `entry without slash does not match`() {
        assertFalse(AccessibilityUtils.isServiceEnabled(pkg, pkg, cls))
    }

    @Test
    fun `entry with trailing slash does not match`() {
        assertFalse(AccessibilityUtils.isServiceEnabled("$pkg/", pkg, cls))
    }

    @Test
    fun `different class in same package does not match`() {
        assertFalse(AccessibilityUtils.isServiceEnabled("$pkg/$pkg.OtherService", pkg, cls))
    }
}
