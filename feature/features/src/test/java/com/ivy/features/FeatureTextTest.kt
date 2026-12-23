package com.ivy.features

import com.ivy.domain.features.IvyFeatures
import io.kotest.matchers.collections.shouldContainAll
import org.junit.Test

class FeatureTextTest {
    @Test
    fun `every listed feature has a translated name and description`() {
        featureTexts.keys shouldContainAll IvyFeatures().allFeatures.map { it.key }
    }
}
