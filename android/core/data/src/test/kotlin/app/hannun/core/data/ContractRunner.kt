package app.hannun.core.data

import org.junit.runners.model.FrameworkMethod
import org.robolectric.RobolectricTestRunner

/** Runs the inherited Jupiter contract methods inside the same Robolectric sandbox as JUnit 4 tests. */
class ContractRunner(
    klass: Class<*>,
) : RobolectricTestRunner(klass) {
    override fun computeTestMethods(): List<FrameworkMethod> =
        (super.computeTestMethods() + testClass.getAnnotatedMethods(org.junit.jupiter.api.Test::class.java)).distinctBy { it.name }
}
