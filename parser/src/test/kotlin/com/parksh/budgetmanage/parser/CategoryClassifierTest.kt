package com.parksh.budgetmanage.parser

import kotlin.test.Test
import kotlin.test.assertEquals

class CategoryClassifierTest {

    @Test
    fun `기본 키워드 분류`() {
        assertEquals("카페", CategoryClassifier.classify("스타벅스광주상무점"))
        assertEquals("편의점", CategoryClassifier.classify("GS25 광주점"))
        assertEquals("배달", CategoryClassifier.classify("쿠팡이츠"))
        assertEquals("식비", CategoryClassifier.classify("김밥천국"))
        assertEquals("기타", CategoryClassifier.classify(null))
    }

    @Test
    fun `사용자가 고친 분류를 우선한다`() {
        val learned = mapOf(CategoryClassifier.merchantKey("스타벅스") to "식비")
        assertEquals("식비", CategoryClassifier.classify("스타벅스 광주상무점", learned))
        assertEquals("문화", CategoryClassifier.classify("동네서점", mapOf(CategoryClassifier.merchantKey("동네서점") to "문화")))
    }
}
