// Modified for ABD.Star on 2026-12-28: keeps the updater's shared types and helpers after the updater itself was removed.
package app.absentmotion.ui.home

import app.absentmotion.R
import java.io.File
import java.io.InputStream
import java.security.DigestInputStream
import java.security.MessageDigest

internal sealed interface UpdateFailure {
    val message: Int
    val retry: Boolean get() = true

    data object Offline : UpdateFailure { override val message = R.string.update_err_offline }
    data object Connection : UpdateFailure { override val message = R.string.update_err_connection }
    data object Insecure : UpdateFailure { override val message = R.string.update_err_secure }
    data class Server(val code: Int) : UpdateFailure { override val message = R.string.update_err_server }
    data class Storage(val needed: Long) : UpdateFailure { override val message = R.string.update_err_storage }
    data object Checksum : UpdateFailure { override val message = R.string.update_err_checksum }
    data object Save : UpdateFailure { override val message = R.string.update_err_file }
    data object Removed : UpdateFailure { override val message = R.string.update_err_removed }
    data object Interrupted : UpdateFailure { override val message = R.string.update_err_interrupted }
    data object InstallFailed : UpdateFailure { override val message = R.string.update_err_install }
    data object AutoBlocker : UpdateFailure { override val message = R.string.update_err_auto_blocker }
    data object Unsigned : UpdateFailure { override val message = R.string.update_err_manifest; override val retry = false }
    data object NoChecksum : UpdateFailure { override val message = R.string.update_err_no_checksum; override val retry = false }
    data object Untrusted : UpdateFailure { override val message = R.string.update_err_untrusted; override val retry = false }
    data object Signature : UpdateFailure { override val message = R.string.update_err_signature; override val retry = false }
    data object WrongApp : UpdateFailure { override val message = R.string.update_err_wrong_app; override val retry = false }
    data object NotNewer : UpdateFailure { override val message = R.string.update_err_not_newer; override val retry = false }
    data object NoInstaller : UpdateFailure { override val message = R.string.update_err_no_installer; override val retry = false }
    data object NoSettings : UpdateFailure { override val message = R.string.update_err_settings; override val retry = false }
}

internal const val MAX_APK_BYTES = 400L shl 20

internal fun sha256Of(file: File): String = file.inputStream().use { sha256Of(it) }

internal fun sha256Of(input: InputStream): String {
    val digest = MessageDigest.getInstance("SHA-256")
    DigestInputStream(input, digest).use(::drain)
    return hex(digest.digest())
}

private fun drain(input: InputStream) {
    val buffer = ByteArray(64 * 1024)
    do { val count = input.read(buffer) } while (count >= 0)
}

internal fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }
