package com.onefilm.android.tv.compose.host

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** D19：子页面返回拦截注册表 LIFO 优先级与消费短路规则。 */
class BackInterceptRegistryTest {

    @Test
    fun lastRegisteredConsumesFirstWithoutCallingOthers() {
        val registry = BackInterceptRegistry()
        val calls = mutableListOf<String>()
        val unregA = registry.register { calls.add("A"); true }
        val unregB = registry.register { calls.add("B"); true }
        try {
            assertTrue(registry.dispatch())
            assertEquals(listOf("B"), calls)
        } finally {
            unregB(); unregA()
        }
    }

    @Test
    fun unhandledFallsThroughToNextThenReturnsFalseWhenAllPass() {
        val registry = BackInterceptRegistry()
        val calls = mutableListOf<String>()
        val unregA = registry.register { calls.add("A"); false }
        val unregB = registry.register { calls.add("B"); false }
        try {
            assertFalse(registry.dispatch())
            assertEquals(listOf("B", "A"), calls)
        } finally {
            unregB(); unregA()
        }
    }

    @Test
    fun disabledOrUnregisteredCallbackNotInvoked() {
        val registry = BackInterceptRegistry()
        var called = false
        val unreg = registry.register { called = true; true }
        unreg()
        assertFalse(registry.dispatch())
        assertFalse(called)
    }
}
