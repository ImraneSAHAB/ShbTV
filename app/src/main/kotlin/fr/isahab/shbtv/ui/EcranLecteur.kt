package fr.isahab.shbtv.ui

import android.content.Context
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import fr.isahab.shbtv.Ecran
import fr.isahab.shbtv.Modele
import fr.isahab.shbtv.core.Genre
import fr.isahab.shbtv.donnees.Entree
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Tampon vidéo borné : Google conseille 40 à 60 Mo au plus sur une télé à 1 Go. */
private const val TAMPON = 40 * 1024 * 1024
private const val PAS = 10_000L

@OptIn(UnstableApi::class)
private fun creerLecteur(contexte: Context): ExoPlayer {
    val http = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true).setConnectTimeoutMs(15_000).setReadTimeoutMs(20_000)
    return ExoPlayer.Builder(contexte)
        .setMediaSourceFactory(DefaultMediaSourceFactory(DefaultDataSource.Factory(contexte, http)))
        .setLoadControl(
            DefaultLoadControl.Builder()
                .setBufferDurationsMs(15_000, 45_000, 1_500, 3_000)
                .setTargetBufferBytes(TAMPON)
                .setPrioritizeTimeOverSizeThresholds(false)
                .build(),
        )
        // Un appel ou un casque débranché met en pause.
        .setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MOVIE).build(), true)
        .setHandleAudioBecomingNoisy(true)
        .build()
}

@OptIn(UnstableApi::class)
@Composable
fun EcranLecteur(m: Modele, ecran: Ecran.Lecteur) {
    val contexte = LocalContext.current
    val vue = LocalView.current
    val portee = rememberCoroutineScope()
    var entree by remember { mutableStateOf(ecran.entree) }
    val direct = entree.titre.genre == Genre.DIRECT
    var lecteur by remember { mutableStateOf<ExoPlayer?>(null) }
    var erreur by remember { mutableStateOf<String?>(null) }
    var attente by remember { mutableStateOf(true) }
    var pause by remember { mutableStateOf(false) }
    var position by remember { mutableLongStateOf(0) }
    var duree by remember { mutableLongStateOf(0) }
    var bandeau by remember { mutableIntStateOf(1) }
    var visible by remember { mutableStateOf(true) }
    val cible = remember { FocusRequester() }
    val f = LocalFormat.current
    val telephone = f.tactile && LocalConfiguration.current.smallestScreenWidthDp < 600
    // Un film se regarde en largeur. Une chaîne reste au-dessus de sa liste jusqu'à ce qu'on l'agrandisse.
    // Pas de rememberSaveable : le film suivant reprendrait le sens de la chaîne quittée.
    var sens by remember { mutableStateOf(if (telephone && !direct) Sens.LARGE else Sens.LIBRE) }
    val avecListe = f.tactile && f.etroit && direct
    if (f.tactile) CadreLecture(sens, pleinEcran = !avecListe)
    BackHandler(telephone && direct && !avecListe) { sens = Sens.DROIT }

    fun montrer() {
        bandeau++
    }

    fun noter(l: ExoPlayer) {
        if (entree.titre.genre != Genre.DIRECT && l.duration != C.TIME_UNSET) m.noter(entree.titre.cle, l.currentPosition, l.duration)
    }

    suspend fun lancer(l: ExoPlayer, e: Entree, hls: Boolean = false) {
        erreur = null
        attente = true
        val debut = if (e.titre.genre == Genre.DIRECT || ecran.depuisLeDebut) 0 else m.io { m.base.reprise(e.titre.cle)?.position ?: 0 }
        val media = MediaItem.Builder().setUri(e.titre.url).apply { if (hls) setMimeType(MimeTypes.APPLICATION_M3U8) }.build()
        if (debut > 0) l.setMediaItem(media, debut) else l.setMediaItem(media)
        l.prepare()
        l.playWhenReady = true
    }

    // Le lecteur n'existe que quand l'écran est visible : la mémoire est rendue dès qu'on sort.
    LifecycleStartEffect(Unit) {
        val l = creerLecteur(contexte)
        var essaiHls = false
        l.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(etat: Int) {
                attente = etat == Player.STATE_BUFFERING
                if (etat == Player.STATE_READY) essaiHls = false
                if (etat == Player.STATE_ENDED && entree.titre.genre != Genre.DIRECT) {
                    noter(l)
                    m.retour()
                }
            }

            override fun onIsPlayingChanged(joue: Boolean) {
                vue.keepScreenOn = joue
                pause = !l.playWhenReady
            }

            override fun onPlayerError(e: PlaybackException) {
                // Certains serveurs servent du HLS à une adresse sans extension : on retente une fois.
                if (e.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED && !essaiHls) {
                    essaiHls = true
                    portee.launch { lancer(l, entree, hls = true) }
                    return
                }
                attente = false
                erreur = when (e.errorCode) {
                    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                    PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                    PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
                    -> "Cet appareil ne sait pas décoder ce format"
                    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "Le serveur refuse ce flux"
                    else -> "Le flux ne répond pas"
                }
                montrer()
            }
        })
        lecteur = l
        onStopOrDispose {
            noter(l)
            vue.keepScreenOn = false
            lecteur = null
            l.release()
        }
    }

    LaunchedEffect(lecteur, entree) {
        val l = lecteur ?: return@LaunchedEffect
        lancer(l, entree)
        if (entree.titre.genre == Genre.DIRECT) m.retenirChaine(entree.titre.cle)
        montrer()
    }
    LaunchedEffect(lecteur) {
        var tours = 0
        while (true) {
            lecteur?.let {
                position = it.currentPosition
                duree = if (it.duration == C.TIME_UNSET) 0 else it.duration
                if (++tours % 20 == 0 && it.isPlaying) noter(it)
            }
            delay(500)
        }
    }
    LaunchedEffect(bandeau, pause, erreur) {
        visible = true
        if (!pause && erreur == null) {
            delay(4_000)
            visible = false
        }
    }

    fun zapper(sens: Int) {
        portee.launch { m.io { m.base.voisine(entree, sens) }?.let { entree = it } }
    }

    fun sauter(ms: Long) {
        lecteur?.let { it.seekTo((it.currentPosition + ms).coerceIn(0, if (it.duration == C.TIME_UNSET) Long.MAX_VALUE else it.duration)) }
        montrer()
    }

    fun basculer() {
        val l = lecteur ?: return
        if (erreur != null) portee.launch { lancer(l, entree) }
        else {
            l.playWhenReady = !l.playWhenReady
            // Un direct repris après une pause repart du direct, pas de l'ancien tampon.
            if (l.playWhenReady && entree.titre.genre == Genre.DIRECT) portee.launch { lancer(l, entree) }
            pause = !l.playWhenReady
        }
        montrer()
    }

    val etat = erreur ?: when {
        pause -> "En pause"
        attente -> "Connexion"
        direct -> "En direct, ${entree.titre.categorie}"
        else -> entree.titre.categorie
    }
    Column(
        Modifier.fillMaxSize().background(Color.Black)
            .onKeyEvent { ev ->
                if (ev.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (ev.key) {
                    Key.DirectionUp, Key.ChannelUp -> if (direct) zapper(-1) else montrer()
                    Key.DirectionDown, Key.ChannelDown -> if (direct) zapper(1) else montrer()
                    Key.DirectionLeft, Key.MediaRewind -> if (direct) montrer() else sauter(-PAS)
                    Key.DirectionRight, Key.MediaFastForward -> if (direct) montrer() else sauter(PAS)
                    Key.DirectionCenter, Key.Enter, Key.NumPadEnter, Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause, Key.Spacebar -> basculer()
                    else -> return@onKeyEvent false
                }
                true
            }
            .viser(cible)
            .focusable(),
    ) {
        Box(if (avecListe) Modifier.statusBarsPadding().fillMaxWidth().aspectRatio(16f / 9f) else Modifier.fillMaxSize()) {
            AndroidView(
                factory = {
                    PlayerView(it).apply {
                        useController = false
                        isFocusable = false
                        descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                    }
                },
                update = { it.player = lecteur },
                onRelease = { it.player = null },
                modifier = Modifier.fillMaxSize(),
            )
            if (f.tactile) {
                CommandesTactiles(
                    Lecture(if (avecListe) "" else entree.titre.nom, etat, direct, pause, erreur != null, position, duree),
                    visibles = visible || attente,
                    pleinEcran = !avecListe,
                    toucher = { if (visible) visible = false else montrer() },
                    retour = { if (telephone && direct && !avecListe) sens = Sens.DROIT else m.retour() },
                    basculer = ::basculer,
                    decaler = { if (direct) zapper(it) else sauter(it * PAS) },
                    aller = { lecteur?.seekTo(it); position = it; montrer() },
                    garder = ::montrer,
                    agrandir = if (telephone) ({ sens = if (avecListe) Sens.LARGE else Sens.DROIT }) else null,
                )
            } else if (visible || attente) {
                Bandeau(entree, etat, erreur != null, position, duree)
            }
        }
        if (avecListe) PageChaine(m, entree) { entree = it }
    }
}

/** À la télécommande, les touches suffisent : le bandeau dit seulement où on en est. */
@Composable
private fun BoxScope.Bandeau(entree: Entree, etat: String, enErreur: Boolean, position: Long, duree: Long) {
    val direct = entree.titre.genre == Genre.DIRECT
    Column(
        Modifier.align(Alignment.BottomCenter).padding(horizontal = MargeCote, vertical = MargeHaut).fillMaxWidth()
            .background(Encre, RoundedCornerShape(16.dp)).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Texte(entree.titre.nom, Textes.section, couleur = Color.White)
                Texte(etat, Textes.corps, couleur = Lavande)
            }
            Texte(
                if (enErreur) "OK pour réessayer" else if (direct) "Haut et bas pour zapper" else "Gauche et droite pour avancer",
                Textes.petit, Modifier.widthIn(max = 240.dp), Lavande,
            )
        }
        if (!direct && duree > 0) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Texte(horloge(position), Textes.fort, couleur = Color.White)
                Cordon(position.toFloat() / duree, Modifier.weight(1f))
                Texte(horloge(duree), Textes.fort, couleur = Color.White)
            }
        }
    }
}
