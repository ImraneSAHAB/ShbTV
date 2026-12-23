package fr.isahab.shbtv.donnees

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import fr.isahab.shbtv.BuildConfig
import fr.isahab.shbtv.core.Version
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class NouvelleVersion(val numero: String, val notes: String, val apk: String, val taille: Long, val sha256: String)

/**
 * Cherche la dernière version publiée sur GitHub et l'installe.
 * Android refuse de lui-même un APK qui n'est pas signé avec la même clé que l'appli installée.
 */
class MiseAJour(private val contexte: Context, private val depot: String = BuildConfig.DEPOT_MAJ) {

    /** @return null si l'appli est à jour */
    fun chercher(installee: String = BuildConfig.VERSION_NAME): NouvelleVersion? {
        val c = connexion("https://api.github.com/repos/$depot/releases/latest")
        c.setRequestProperty("Accept", "application/vnd.github+json")
        try {
            return when (c.responseCode) {
                200 -> lire(c.inputStream.bufferedReader().readText(), installee)
                404 -> throw IOException("Aucune version publiée pour l'instant")
                403, 429 -> throw IOException("GitHub limite les demandes, réessaie dans une heure")
                else -> throw IOException("GitHub répond ${c.responseCode}")
            }
        } finally {
            c.disconnect()
        }
    }

    internal fun lire(json: String, installee: String): NouvelleVersion? {
        val o = JSONObject(json)
        val numero = o.getString("tag_name")
        if (!Version.estPlusRecente(numero, installee)) return null
        val fichiers = o.getJSONArray("assets")
        val apk = (0 until fichiers.length()).map(fichiers::getJSONObject).firstOrNull { it.getString("name").endsWith(".apk") }
            ?: throw IOException("La version $numero n'a pas d'APK")
        val empreinte = apk.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:")
            ?: throw IOException("La version $numero n'a pas d'empreinte")
        return NouvelleVersion(numero, o.optString("body").trim(), apk.getString("browser_download_url"), apk.getLong("size"), empreinte)
    }

    fun telecharger(v: NouvelleVersion, progres: (Float) -> Unit): File {
        val fichier = File(contexte.cacheDir, "maj.apk")
        val hachage = MessageDigest.getInstance("SHA-256")
        val c = connexion(v.apk)
        try {
            if (c.responseCode != 200) throw IOException("Téléchargement refusé (${c.responseCode})")
            c.inputStream.use { entree ->
                fichier.outputStream().use { sortie ->
                    val bloc = ByteArray(64 * 1024)
                    var total = 0L
                    while (true) {
                        val n = entree.read(bloc)
                        if (n < 0) break
                        sortie.write(bloc, 0, n)
                        hachage.update(bloc, 0, n)
                        total += n
                        progres((total.toFloat() / v.taille).coerceAtMost(1f))
                    }
                }
            }
        } finally {
            c.disconnect()
        }
        if (hachage.digest().joinToString("") { "%02x".format(it) } != v.sha256) {
            fichier.delete()
            throw IOException("Le fichier reçu est abîmé")
        }
        return fichier
    }

    /** Android affiche ensuite sa propre demande de confirmation. */
    fun installer(apk: File) {
        val outil = contexte.packageManager.packageInstaller
        val id = outil.createSession(
            PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply { setAppPackageName(contexte.packageName) },
        )
        outil.openSession(id).use { session ->
            session.openWrite("shbtv", 0, apk.length()).use { sortie ->
                apk.inputStream().use { it.copyTo(sortie) }
                session.fsync(sortie)
            }
            val suivi = PendingIntent.getBroadcast(
                contexte, id, Intent(contexte, SuiviInstallation::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0,
            )
            session.commit(suivi.intentSender)
        }
        apk.delete()
    }

    private fun connexion(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        setRequestProperty("User-Agent", "ShbTV")
    }
}

/** Reçoit la réponse de l'installateur et ouvre la confirmation d'Android. */
class SuiviInstallation : BroadcastReceiver() {
    override fun onReceive(contexte: Context, intent: Intent) {
        if (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1) != PackageInstaller.STATUS_PENDING_USER_ACTION) return
        @Suppress("DEPRECATION")
        val demande: Intent? = intent.getParcelableExtra(Intent.EXTRA_INTENT)
        demande?.let { contexte.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
