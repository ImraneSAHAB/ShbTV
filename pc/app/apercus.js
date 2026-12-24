'use strict';
/**
 * Aperçus : une image prise dans le flux lui-même, pour les chaînes et les films sans affiche.
 * Une seule prise à la fois, seulement pour ce qui est visible à l'écran, et en petite qualité.
 * Beaucoup d'abonnements n'acceptent qu'une connexion : on ne touche jamais au serveur qui est en train de jouer.
 */
const Apercus = (() => {
  const GRAND = 'g!', // préfixe de la clé pour la grande image de l'accueil
    LARGEUR = 480,
    MAX = 400,
    FRAIS = 5 * 6e4,
    DELAI = 12e3,
    CLAIR = 48; // en dessous, l'image est un fondu au noir
  const images = new Map(), // clé -> { url, quand }
    rates = new Map(), // clé -> heure du dernier échec
    attente = new Map(); // clé -> titre à prendre
  let occupe = '', // serveur utilisé par le lecteur
    prise = null,
    reveil = 0;

  const base = (mode, f) =>
    new Promise((ok, ko) => {
      const r = indexedDB.open('shbtv-apercus', 1);
      r.onupgradeneeded = () => r.result.createObjectStore('i', { keyPath: 'cle' });
      r.onerror = ko;
      r.onsuccess = () => {
        const t = r.result.transaction('i', mode),
          q = f(t.objectStore('i'));
        t.oncomplete = () => {
          r.result.close();
          ok(q?.result);
        };
        t.onerror = t.onabort = ko;
      };
    });
  const serveur = (u) => {
    try {
      return new URL(u).host;
    } catch {
      return '';
    }
  };
  const adresse = (x) => x.url ?? x.sais?.[0]?.eps[0]?.url;

  /** Un film qui a son affiche n'a besoin d'une image du flux qu'en grand, sur l'accueil. */
  const utile = (x, cle) => x && (x.type == 'live' || !affiche(x) || cle.startsWith(GRAND)) && adresse(x);
  const large = (cle) => (cle.startsWith(GRAND) ? 1280 : LARGEUR);
  const perime = (x, cle) => {
    const i = images.get(cle);
    return !i || (x.type == 'live' && Date.now() - i.quand > FRAIS);
  };

  function poser(cle, image) {
    const vieux = images.get(cle);
    images.set(cle, image);
    document.querySelectorAll(`[data-ap="${CSS.escape(cle)}"]`).forEach((e) => {
      const ancien = e.querySelector('img.ap:not(.part)');
      const i = new Image();
      i.className = 'ap neuf';
      i.alt = '';
      i.src = image.url;
      i.decode().then(
        () => {
          if (e.dataset.ap != cle) return;
          if (ancien) ancien.after(i);
          else e.append(i);
          setTimeout(() => ancien?.remove(), 400);
        },
        () => {},
      );
    });
    if (vieux && vieux != image) setTimeout(() => URL.revokeObjectURL(vieux.url), 2000);
  }

  async function garder(cle, blob) {
    const quand = Date.now();
    poser(cle, { url: URL.createObjectURL(blob), quand });
    const trop = [...images].sort((a, b) => a[1].quand - b[1].quand).slice(0, Math.max(0, images.size - MAX));
    for (const [k] of trop) images.delete(k);
    await base('readwrite', (s) => {
      for (const [k] of trop) s.delete(k);
      return s.put({ cle, blob, quand });
    }).catch(() => {});
  }

  /** @return le dessin de l'image courante et sa clarté, de 0 (noir) à 765 */
  function dessiner(v, L) {
    const H = (L * 9) / 16,
      c = new OffscreenCanvas(L, H),
      g = c.getContext('2d'),
      z = Math.max(L / v.videoWidth, H / v.videoHeight),
      l = v.videoWidth * z,
      h = v.videoHeight * z;
    g.drawImage(v, (L - l) / 2, (H - h) / 2, l, h);
    const t = new OffscreenCanvas(16, 9),
      p = t.getContext('2d', { willReadFrequently: true });
    p.drawImage(c, 0, 0, 16, 9);
    const d = p.getImageData(0, 0, 16, 9).data;
    let clair = 0;
    for (let i = 0; i < d.length; i += 4) clair += d[i] + d[i + 1] + d[i + 2];
    return { c, clair: clair / (d.length / 4) };
  }
  const encoder = (c) => c.convertToBlob({ type: 'image/webp', quality: 0.75 });

  function prendre(x, L) {
    const u = adresse(x),
      film = x.type != 'live',
      longue = () => isFinite(v.duration) && v.duration > 60,
      v = document.createElement('video');
    let moteur = null,
      fini = false,
      sombre = null,
      finir;
    v.muted = true;
    v.crossOrigin = 'anonymous';
    v.preload = 'auto';
    const resultat = new Promise((ok) => {
      finir = (blob) => {
        if (fini) return;
        fini = true;
        clearTimeout(garde);
        clearInterval(essais);
        try {
          moteur?.destroy();
        } catch {}
        v.removeAttribute('src');
        v.load();
        ok(blob || null);
      };
    });
    // Rien de mieux qu'une image sombre à la fin du délai : une scène de nuit vaut mieux que rien.
    const garde = setTimeout(() => (sombre ? encoder(sombre).then(finir, () => finir()) : finir()), DELAI);
    // On regarde toutes les 300 ms si une image exploitable est arrivée, le temps de passer un fondu au noir.
    const essais = setInterval(() => {
      if (v.readyState < 2 || !v.videoWidth || v.seeking) return;
      try {
        const { c, clair } = dessiner(v, L);
        if (clair > CLAIR) {
          clearInterval(essais);
          encoder(c).then(finir, () => finir());
        } else {
          if (clair > 8) sombre = c;
          if (longue()) v.currentTime = Math.min(v.duration - 1, v.currentTime + v.duration * 0.05);
          else v.play().catch(() => {});
        }
      } catch {
        finir();
      }
    }, 300);
    v.onerror = () => finir();
    v.onloadedmetadata = () => longue() && (v.currentTime = v.duration * 0.2);
    (async () => {
      const sorte = sorteDeFlux(u, film);
      if (sorte == 'fichier') {
        v.src = u;
      } else if (sorte == 'ts') {
        const m = await lib(LIBS.ts, 'mpegts');
        if (fini) return;
        moteur = m.createPlayer({ type: 'mpegts', isLive: !film, url: u }, { enableStashBuffer: false });
        moteur.on(m.Events.ERROR, () => finir());
        moteur.attachMediaElement(v);
        moteur.load();
      } else {
        const H = await lib(LIBS.hls, 'Hls');
        if (fini) return;
        moteur = new H({ autoStartLoad: false, maxBufferLength: 2, maxMaxBufferLength: 4, backBufferLength: 0 });
        moteur.on(H.Events.ERROR, (_, e) => e.fatal && finir());
        moteur.on(H.Events.MANIFEST_PARSED, () => {
          const n = moteur.levels.map((l, i) => [l.height || 0, i]).sort((a, b) => a[0] - b[0]);
          moteur.startLevel = moteur.loadLevel = (n.find(([h]) => h >= L / 2) || n.at(-1))[1];
          moteur.startLoad();
        });
        moteur.loadSource(u);
        moteur.attachMedia(v);
      }
    })().catch(() => finir());
    return { hote: serveur(u), resultat, stop: () => finir() };
  }

  async function avancer() {
    reveil = 0;
    if (prise || document.hidden || !Options.lire('apercus')) return;
    const suivant = [...attente].find(([, x]) => serveur(adresse(x)) != occupe);
    if (!suivant) return;
    const [cle, x] = suivant;
    attente.delete(cle);
    prise = prendre(x, large(cle));
    prise.stoppee = false;
    const p = prise,
      blob = await p.resultat;
    prise = null;
    if (blob) garder(cle, blob);
    else if (p.stoppee) attente.set(cle, x);
    else rates.set(cle, Date.now());
    if (!attente.size) menage();
    avancer();
  }
  const reveiller = () => (reveil ||= setTimeout(avancer, 300));

  function demander(cle) {
    const x = IDX.get(cle.replace(GRAND, ''));
    if (!utile(x, cle) || !perime(x, cle) || Date.now() - (rates.get(cle) || 0) < 2 * FRAIS) return;
    attente.set(cle, x);
    reveiller();
  }

  const visibles = new Set();
  const vue = new IntersectionObserver((es) => {
    for (const { target, isIntersecting } of es) {
      if (isIntersecting) {
        visibles.add(target);
        demander(target.dataset.ap);
      } else {
        visibles.delete(target);
        attente.delete(target.dataset.ap);
        if (!target.isConnected) vue.unobserve(target);
      }
    }
  });
  new MutationObserver((ms) => {
    for (const m of ms)
      for (const n of m.addedNodes)
        if (n.nodeType == 1) {
          if (n.dataset?.ap) vue.observe(n);
          n.querySelectorAll?.('[data-ap]').forEach((e) => vue.observe(e));
        }
  }).observe(document.body, { childList: true, subtree: true });
  /* Une chaîne montre son logo : son aperçu vient quand la souris s'arrête sur sa carte. */
  let survolee = null,
    pause = 0;
  function quitter() {
    clearTimeout(pause);
    if (!survolee) return;
    const t = survolee;
    survolee = null;
    vue.unobserve(t);
    visibles.delete(t);
    attente.delete(t.dataset.ap);
    delete t.dataset.ap;
    t.querySelectorAll('.ap').forEach((i) => {
      i.classList.add('part');
      setTimeout(() => i.remove(), 200);
    });
  }
  document.addEventListener('pointerover', (e) => {
    const t = e.target.closest?.('.aff')?.querySelector('.vis.l:has(.lo)');
    if (t && t == survolee) return;
    quitter();
    if (!t || t.dataset.ap || !Options.lire('apercus')) return;
    pause = setTimeout(() => {
      if (!t.isConnected) return;
      survolee = t;
      t.dataset.ap = t.dataset.x;
      const connue = images.get(t.dataset.x);
      if (connue) poser(t.dataset.x, connue);
      vue.observe(t);
    }, 350);
  });
  const revoir = () => visibles.forEach((e) => e.isConnected && demander(e.dataset.ap));
  setInterval(revoir, 6e4);
  document.addEventListener('visibilitychange', () => !document.hidden && revoir());

  return {
    GRAND,
    async charger() {
      try {
        for (const { cle, blob, quand } of await base('readonly', (s) => s.getAll()))
          images.set(cle, { url: URL.createObjectURL(blob), quand });
      } catch {}
    },
    /** Balise de l'aperçu déjà connu, à mettre dans une tuile qui porte data-ap. */
    balise(cle) {
      const u = Options.lire('apercus') && this.image(cle);
      return u ? `<img class="ap" src="${u}" alt="">` : '';
    },
    /** La petite et la grande image se remplacent l'une l'autre en attendant. */
    image(cle) {
      const autre = cle.startsWith(GRAND) ? cle.slice(GRAND.length) : GRAND + cle;
      return (images.get(cle) || images.get(autre))?.url;
    },
    /** Le lecteur annonce ce qu'il joue, ou rien quand il s'arrête. */
    lecteur(u) {
      occupe = u ? serveur(u) : '';
      if (occupe && prise?.hote == occupe) {
        prise.stoppee = true;
        prise.stop();
      }
      setTimeout(revoir, 1500);
    },
    /**
     * Image prise dans le lecteur lui-même : gratuite, elle ne demande aucune connexion.
     * @return vrai si l'image était exploitable
     */
    depuis(v, cle) {
      if (!Options.lire('apercus') || v.readyState < 2 || !v.videoWidth) return false;
      try {
        for (const k of [cle, GRAND + cle]) {
          const { c, clair } = dessiner(v, large(k));
          if (clair < (images.has(k) ? CLAIR : 4)) return false;
          encoder(c).then((b) => garder(k, b));
        }
        return true;
      } catch {
        return false;
      }
    },
    revoir,
  };
})();
