package fr.isahab.shbtv.donnees

import fr.isahab.shbtv.core.Abonnement
import java.io.BufferedInputStream
import java.io.IOException
import java.io.InputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.security.SecureRandom
import kotlin.concurrent.thread

/**
 * Petite page web servie par la télé pour envoyer la playlist depuis un téléphone.
 * Elle n'existe que tant que l'écran Playlist est ouvert, et l'adresse contient un code au hasard.
 */
class RecepteurTelephone(
    private val surAdresse: (String) -> Unit,
    private val surFichier: (InputStream) -> Int,
) {
    private val code = (1..6).map { ALPHABET[SecureRandom().nextInt(ALPHABET.length)] }.joinToString("")
    private var prise: ServerSocket? = null
    private var erreurs = 0

    /** @return l'adresse à taper sur le téléphone, ou null sans réseau */
    fun demarrer(ip: String? = adresseLocale()): String? {
        if (ip == null) return null
        val s = try {
            ServerSocket(PORT)
        } catch (_: IOException) {
            ServerSocket(0)
        }
        prise = s
        thread(name = "recepteur", isDaemon = true) {
            while (!s.isClosed) {
                val client = try {
                    s.accept()
                } catch (_: IOException) {
                    break
                }
                try {
                    client.use(::servir)
                } catch (_: Exception) {
                    // Un téléphone qui coupe ne doit pas arrêter la page.
                }
            }
        }
        return "http://$ip:${s.localPort}/$code"
    }

    fun arreter() {
        prise?.close()
        prise = null
    }

    private fun servir(client: Socket) {
        client.soTimeout = 30_000
        val entree = BufferedInputStream(client.getInputStream())
        val (methode, chemin) = (lireLigne(entree) ?: return).split(' ').let { it[0] to it.getOrElse(1) { "" } }
        var taille = 0L
        while (true) {
            val l = lireLigne(entree) ?: return
            if (l.isEmpty()) break
            if (l.startsWith("content-length:", ignoreCase = true)) taille = l.substringAfter(':').trim().toLongOrNull() ?: 0
        }
        if (!chemin.startsWith("/$code")) {
            repondre(client, "404 Not Found", "Code inconnu")
            if (chemin != "/favicon.ico" && ++erreurs >= 20) arreter()
            return
        }
        val action = chemin.removePrefix("/$code")
        when {
            methode == "GET" -> repondre(client, "200 OK", PAGE)
            methode != "POST" || taille !in 1..TAILLE_MAX -> repondre(client, "400 Bad Request", "Envoi refusé")
            action == "/fichier" -> {
                val n = surFichier(Limite(entree, taille))
                repondre(client, if (n > 0) "200 OK" else "400 Bad Request", if (n > 0) "$n titres reçus, regarde ta télé" else "Aucun titre dans ce fichier")
            }
            action == "/adresse" && taille < 8_192 -> {
                val corps = Limite(entree, taille).readBytes().decodeToString().trim()
                val url = URLDecoder.decode(corps, "UTF-8")
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    surAdresse(url)
                    repondre(client, "200 OK", "Adresse reçue, regarde ta télé")
                } else {
                    repondre(client, "400 Bad Request", "Il faut une adresse en http ou https")
                }
            }
            action == "/identifiants" && taille < 8_192 -> {
                // Une valeur par ligne : serveur, identifiant, mot de passe.
                val lignes = Limite(entree, taille).readBytes().decodeToString().split('\n')
                val url = if (lignes.size == 3) Abonnement.adresse(lignes[0], lignes[1], lignes[2]) else null
                if (url != null) {
                    surAdresse(url)
                    repondre(client, "200 OK", "Identifiants reçus, regarde ta télé")
                } else {
                    repondre(client, "400 Bad Request", "Vérifie le serveur, l'identifiant et le mot de passe")
                }
            }
            else -> repondre(client, "404 Not Found", "Page inconnue")
        }
    }

    private fun lireLigne(e: InputStream): String? {
        val b = StringBuilder()
        while (true) {
            val c = e.read()
            if (c < 0) return null
            if (c == '\n'.code) return b.toString().trimEnd('\r')
            if (b.length > 8_192) throw IOException("Ligne trop longue")
            b.append(c.toChar())
        }
    }

    private fun repondre(client: Socket, etat: String, corps: String) {
        val octets = corps.encodeToByteArray()
        val type = if (corps.startsWith("<!")) "text/html" else "text/plain"
        client.getOutputStream().apply {
            write("HTTP/1.1 $etat\r\nContent-Type: $type; charset=utf-8\r\nContent-Length: ${octets.size}\r\nConnection: close\r\n\r\n".encodeToByteArray())
            write(octets)
            flush()
        }
    }

    private class Limite(private val source: InputStream, private var reste: Long) : InputStream() {
        override fun read(): Int = if (reste <= 0) -1 else source.read().also { if (it >= 0) reste-- }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (reste <= 0) return -1
            return source.read(b, off, minOf(len.toLong(), reste).toInt()).also { if (it > 0) reste -= it }
        }
    }

    companion object {
        private const val PORT = 8080
        private const val TAILLE_MAX = 300L * 1024 * 1024
        private const val ALPHABET = "abcdefghjkmnpqrstuvwxyz23456789"

        fun adresseLocale(): String? = try {
            NetworkInterface.getNetworkInterfaces().asSequence()
                .filter { it.isUp && !it.isLoopback }
                .flatMap { it.inetAddresses.asSequence() }
                .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }?.hostAddress
        } catch (_: IOException) {
            null
        }

        private val PAGE = """<!DOCTYPE html><html lang="fr"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>ShbTV</title>
<style>body{margin:0;padding:24px 16px;background:#b8e0fc;color:#221c2b;font:16px/24px system-ui,sans-serif}main{max-width:480px;margin:auto;background:#fff;border:3px solid #221c2b;border-radius:20px;padding:24px}h1{margin:0 0 16px;font-size:28px;line-height:32px;font-weight:600}label{display:block;font-weight:600;margin:16px 0 8px}input{width:100%;box-sizing:border-box;font:inherit}input:not([type=file]){height:48px;border:1px solid #62627e;border-radius:10px;padding:0 12px}input+input{margin-top:8px}button{width:100%;height:48px;margin-top:12px;border:0;border-radius:10px;background:#4059bd;color:#fff;font:inherit;font-weight:600}p{min-height:24px;margin:16px 0 0}</style>
<main><h1>Envoyer ta playlist à la télé</h1><label for="u">Adresse de la playlist</label><input id="u" type="url" placeholder="http://"><button id="a">Envoyer l'adresse</button><label for="s">Ou tes identifiants</label><input id="s" inputmode="url" autocapitalize="none" autocorrect="off" placeholder="Serveur" aria-label="Serveur"><input id="i" autocapitalize="none" autocorrect="off" placeholder="Identifiant" aria-label="Identifiant"><input id="p" autocapitalize="none" autocorrect="off" placeholder="Mot de passe" aria-label="Mot de passe"><button id="c">Envoyer les identifiants</button><label for="f">Ou un fichier M3U</label><input id="f" type="file"><button id="b">Envoyer le fichier</button><p id="m" role="status"></p></main>
<script>const e=i=>document.getElementById(i),r=location.pathname.replace(/\/${'$'}/,'');async function v(c,d){e('m').textContent='Envoi en cours';try{e('m').textContent=await(await fetch(r+c,{method:'POST',body:d})).text()}catch{e('m').textContent='La télé ne répond pas'}}
e('a').onclick=()=>e('u').value&&v('/adresse',encodeURIComponent(e('u').value.trim()));e('c').onclick=()=>v('/identifiants',['s','i','p'].map(x=>e(x).value.trim()).join('\n'));e('b').onclick=()=>e('f').files[0]&&v('/fichier',e('f').files[0])</script></html>"""
    }
}
