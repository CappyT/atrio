package sh.cappyt.atrio

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import sh.cappyt.atrio.device.DeviceFunctions
import sh.cappyt.atrio.device.FunctionControl
import sh.cappyt.atrio.device.VendorSource
import sh.cappyt.atrio.root.RootFailure
import sh.cappyt.atrio.root.RootResult

class FailedWritesTest {
    private val nothing = object : VendorSource {
        override fun read(key: String): String? = null

        override fun observe(key: String): Flow<String?> = emptyFlow()
    }

    private fun functionNames(): List<String> {
        val functions = DeviceFunctions(
            { _, _ -> RootResult.Failure(RootFailure.NotAvailable) },
            nothing,
            { 120f },
            CoroutineScope(Job()),
        )
        return DeviceFunctions::class.java.methods
            .filter { it.returnType == FunctionControl::class.java }
            .map { (it.invoke(functions) as FunctionControl<*>).function.name }
    }

    @Test
    fun eachDeviceFunctionHasAFailedWriteMessage() {
        val names = functionNames()
        assertTrue(names.size >= 15, "only ${names.size} functions found")
        for (name in names) assertNotNull(failedWriteText(name), name)
    }

    @Test
    fun anUnknownFunctionHasNoMessage() {
        assertEquals(null, failedWriteText("no_such_function"))
    }

    @Test
    fun englishAndItalianDefineEachMessage() {
        fun names(path: String) = Regex("""<string name="(hub_failed_[a-z_]+)"""")
            .findAll(File(path).readText()).map { it.groupValues[1] }.toSet()
        val english = names("src/main/res/values/strings_hub.xml")
        // The functions of the vendor parity share one message.
        val own = functionNames().filter { failedWriteText(it) != R.string.parity_not_changed }
        assertTrue(own.size >= 15, "only ${own.size} functions with a message of their own")
        assertEquals(own.map { "hub_failed_$it" }.toSet(), english)
        assertEquals(english, names("src/main/res/values-it/strings_hub.xml"))
    }
}
