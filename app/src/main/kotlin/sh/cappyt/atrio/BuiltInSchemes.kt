package sh.cappyt.atrio

import android.content.Context
import android.content.pm.PackageManager
import android.content.res.AssetManager
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import sh.cappyt.atrio.schemes.BuiltInScheme
import sh.cappyt.atrio.schemes.SchemeJson

private const val FOLDER = "configs"

/** The schemes that Game Assistant ships, by package. The first call reads its APK, and the process keeps the result. */
class BuiltInSchemes(private val load: () -> Map<String, List<BuiltInScheme>>?) {
    private val lock = Mutex()
    private var known: Map<String, List<BuiltInScheme>>? = null

    suspend fun forPackage(packageName: String): List<BuiltInScheme> = withContext(Dispatchers.IO) {
        lock.withLock { known ?: load()?.also { known = it } }?.get(packageName).orEmpty()
    }

    companion object {
        fun open(context: Context): BuiltInSchemes {
            val packages = context.applicationContext.packageManager
            return BuiltInSchemes {
                try {
                    gameAssistantInfo(packages)?.let { read(packages.getResourcesForApplication(it).assets) }
                } catch (_: PackageManager.NameNotFoundException) {
                    null
                }
            }
        }

        private fun read(assets: AssetManager): Map<String, List<BuiltInScheme>> =
            builtInSchemes(assets.list(FOLDER).orEmpty().sorted()) { name ->
                try {
                    assets.open("$FOLDER/$name").bufferedReader().use { it.readText() }
                } catch (_: IOException) {
                    null
                }
            }
    }
}

/** The schemes of the files [names] by package. A file that does not parse, or that names no package, is skipped. */
internal fun builtInSchemes(names: List<String>, read: (String) -> String?): Map<String, List<BuiltInScheme>> =
    names.mapNotNull { name ->
        val file = read(name)?.let(SchemeJson::vendorFile) ?: return@mapNotNull null
        val packageName = file.packageName ?: return@mapNotNull null
        packageName to BuiltInScheme(file.title ?: name.substringBeforeLast('.'), file.scheme)
    }.groupBy({ it.first }, { it.second })
