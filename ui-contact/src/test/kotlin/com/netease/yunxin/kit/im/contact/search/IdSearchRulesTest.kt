/*
 * Copyright (c) 2022 NetEase, Inc. All rights reserved.
 * Use of this source code is governed by a MIT license that can be
 * found in the LICENSE file.
 */

package com.netease.yunxin.kit.im.contact.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Rule test for [IdSearchRules].
 *
 * The three most common mistakes when covering search pages are:
 * Should an empty input be checked? What is the corresponding status if found/not found?
 */
class IdSearchRulesTest {

    @Test
    fun `空串不该查`() {
        assertFalse(IdSearchRules.shouldSearch(""))
    }

    @Test
    fun `纯空格不该查`() {
        // The user mistakenly types the space and sends a request + it displays "Not Found" which is a very bad experience
        assertFalse(IdSearchRules.shouldSearch("   "))
    }

    @Test
    fun `有内容该查`() {
        assertTrue(IdSearchRules.shouldSearch("123456"))
    }

    @Test
    fun `前后空格不影响判断`() {
        assertTrue(IdSearchRules.shouldSearch("  123  "))
    }

    @Test
    fun `查到结果返回 Found`() {
        val result = IdSearchResult("g1", "群名", "")
        val state = IdSearchRules.stateOf(IdSearchOutcome.Hit(result))
        assertTrue(state is IdSearchState.Found)
        assertEquals("g1", (state as IdSearchState.Found).result.id)
    }

    @Test
    fun `没查到返回 Empty 而不是 Idle`() {
        // Empty will display "No relevant results found"; Idle will display nothing.
        // These are two states that users have clearly distinguished (2026-12-09).
        assertEquals(IdSearchState.Empty, IdSearchRules.stateOf(IdSearchOutcome.NotFound))
    }

    @Test
    fun `查询失败返回 Failed 而不是 Empty`() {
        // ⚠️ This is the return line of defense:
        // The first version uses null to represent all failures, resulting in "No relevant results found" even when the network is disconnected**.
        // Users may think that the account/group number is written incorrectly, but in fact it is just a network problem.
        val state = IdSearchRules.stateOf(IdSearchOutcome.Failed("timeout"))
        assertTrue(state is IdSearchState.Failed)
    }

    @Test
    fun `三种结果映射成三种不同状态`() {
        val states = listOf(
            IdSearchRules.stateOf(IdSearchOutcome.Hit(IdSearchResult("x", "x", ""))),
            IdSearchRules.stateOf(IdSearchOutcome.NotFound),
            IdSearchRules.stateOf(IdSearchOutcome.Failed(null)),
        )
        // Two of the three are different: any two of them are merged, which means that information is lost.
        assertEquals(3, states.toSet().size)
    }
}
