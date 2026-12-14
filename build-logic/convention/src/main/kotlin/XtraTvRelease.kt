import org.gradle.api.file.RegularFile
import org.gradle.api.provider.ProviderFactory
import java.io.File
import java.io.StringReader
import java.util.Properties

/**
 * The version code of a release version `X.Y.Z`: `X*10000 + Y*100 + Z`, Y and Z below 100. The app's updater
 * compares releases with the same formula (`core:update` `Version.code`), so a newer tag is always a higher code.
 */
fun versionCodeOf(name: String): Int {
    val match = Regex("""(\d+)\.(\d+)\.(\d+)""").matchEntire(name)
        ?: error("xtratv.version must be X.Y.Z (a plain release tag without its v), not '$name'")
    val (major, minor, patch) = match.destructured.toList().map { it.toInt() }
    require(minor < 100 && patch < 100) { "xtratv.version '$name': minor and patch must stay below 100" }
    return major * 10_000 + minor * 100 + patch
}

/** The release key: a PKCS12 store whose key, alias `xtratv`, shares the store's password. */
class ReleaseKey(val store: File, val password: String) {
    val alias = "xtratv"
}

/**
 * The release key from `XTRATV_KEYSTORE` and `XTRATV_STORE_PASSWORD` (GitHub Actions), else from the same two keys in
 * [properties] (git-ignored `signing.properties`); null when neither has them.
 */
fun releaseKey(providers: ProviderFactory, properties: RegularFile): ReleaseKey? {
    val store = providers.environmentVariable("XTRATV_KEYSTORE").orNull
    val password = providers.environmentVariable("XTRATV_STORE_PASSWORD").orNull
    if (!store.isNullOrBlank() && !password.isNullOrBlank()) return ReleaseKey(File(store), password)
    val text = providers.fileContents(properties).asText.orNull ?: return null
    val values = Properties().apply { load(StringReader(text)) }
    val fileStore = values.getProperty("XTRATV_KEYSTORE")
    val filePassword = values.getProperty("XTRATV_STORE_PASSWORD")
    return if (fileStore.isNullOrBlank() || filePassword.isNullOrBlank()) null else ReleaseKey(File(fileStore), filePassword)
}
