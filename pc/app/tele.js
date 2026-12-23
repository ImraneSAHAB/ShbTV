'use strict';
/** Tout ce qui se passe sur l'écran : mode télé, tiroir des chaînes, bandeau, fondu entre deux chaînes. */
const Tele = (() => {
  const ecran = $('ecran'),
    tiroir = $('tiroir'),
    gel = $('gel'),
    fond = $('fond');
  let plein = false,
    repos = 0,
    attente = 0;

  /* ---------- bandeau qui s'efface ---------- */
  function montrer() {
    ecran.classList.remove('calme');
    clearTimeout(repos);
    const ouvert = tiroir.classList.contains('on');
    repos = setTimeout(
      () => {
        if (ouvert) fermer();
        else if (!vid.paused && $('msg').hidden) ecran.classList.add('calme');
      },
      ouvert ? 10000 : 3000,
    );
  }
  function bandeau() {
    const film = vue == 'lecture',
      c = film ? vod : cur,
      p = !film && c && now(c);
    $('qNum').textContent = film || !c ? '' : c.n;
    $('qNom').textContent = c ? c.nom : '';
    $('qProg').textContent = film ? $('lS').textContent : p ? `${p.t}, jusqu'à ${h(p.b)}` : c?.cat || '';
    $('temps').hidden = !film;
    $('bChaines').hidden = film;
  }
  const heure = () => {
    const t = h(Date.now());
    document.querySelectorAll('.heure').forEach((e) => (e.textContent = t));
  };

  /* ---------- tiroir des chaînes ---------- */
  function remplir() {
    if (vue != 'direct') return;
    $('listeT').innerHTML = lignes(filtre(), 150) || '<p class="vide">Aucune chaîne ici</p>';
  }
  function ouvrir() {
    if (vue != 'direct') return;
    remplir();
    tiroir.inert = false;
    tiroir.classList.add('on');
    montrer();
    const l = $('listeT').querySelector('[aria-current=true]') || $('listeT').querySelector('.ch');
    l?.focus({ preventScroll: true });
    l?.scrollIntoView({ block: 'center' });
  }
  function fermer() {
    tiroir.classList.remove('on');
    tiroir.inert = true;
    montrer();
  }
  const basculerTiroir = () => (tiroir.classList.contains('on') ? fermer() : ouvrir());
  function rayon(sens) {
    const cs = [...$('cats3').children],
      i = cs.findIndex((b) => b.getAttribute('aria-pressed') == 'true');
    cat = cs[(i + sens + cs.length) % cs.length].dataset.cat;
    rCats();
    remplir();
    $('cats3').querySelector('[aria-pressed=true]').scrollIntoView({ block: 'nearest', inline: 'center' });
    $('listeT').querySelector('.ch')?.focus();
  }

  /* ---------- mode télé ---------- */
  function mode(on, fenetre = true) {
    if (plein == on || (on && vue != 'direct' && vue != 'lecture')) return;
    plein = on;
    document.body.classList.toggle('tele', on);
    if (!on) fermer();
    $('bFull').innerHTML = ico(on ? 'reduire' : 'full');
    $('bFull').ariaLabel = on ? 'Quitter le mode télé' : 'Mode télé';
    if (fenetre) window.shbtv.pleinEcran(on);
    document.activeElement?.blur();
    montrer();
  }

  /** @return vrai si la touche a servi ici */
  function touche(e) {
    const ouvert = tiroir.classList.contains('on');
    montrer();
    if (e.key == 'Escape' && (ouvert || plein)) return (ouvert ? fermer() : mode(false), true);
    if (vue != 'direct' || !plein) return false;
    if (ouvert) {
      if (e.key == 'ArrowDown' || e.key == 'ArrowUp') {
        const ls = [...$('listeT').querySelectorAll('.ch')],
          i = ls.indexOf(document.activeElement),
          l = ls[Math.max(0, Math.min(ls.length - 1, i + (e.key == 'ArrowDown' ? 1 : -1)))];
        l?.focus({ preventScroll: true });
        l?.scrollIntoView({ block: 'nearest' });
        return true;
      }
      if (e.key == 'ArrowLeft' || e.key == 'ArrowRight') return (rayon(e.key == 'ArrowRight' ? 1 : -1), true);
      return false;
    }
    if (['ArrowLeft', 'ArrowRight', 'Enter'].includes(e.key)) return (ouvrir(), true);
    return false;
  }

  /* ---------- fondu entre deux flux ---------- */
  let gelee = 0;
  function geler(cle) {
    const moi = ++gelee,
      g = gel.getContext('2d'),
      dessine = (s, l, h) => {
        const z = Math.min(1, 960 / l);
        gel.width = l * z;
        gel.height = h * z;
        g.drawImage(s, 0, 0, gel.width, gel.height);
        gel.className = 'on';
      },
      connue = Apercus.image(Apercus.GRAND + cle);
    // L'aperçu de la nouvelle chaîne d'abord, sinon la dernière image de l'ancienne.
    if (vid.readyState > 1 && vid.videoWidth) dessine(vid, vid.videoWidth, vid.videoHeight);
    if (connue) {
      const i = new Image();
      i.src = connue;
      i.decode().then(
        () => moi == gelee && dessine(i, i.naturalWidth, i.naturalHeight),
        () => {},
      );
    } else if (!gel.classList.contains('on')) gel.className = '';
  }
  function connexion(nom) {
    clearTimeout(attente);
    $('charge').hidden = true;
    if (!nom) return;
    attente = setTimeout(() => {
      $('charge').lastElementChild.textContent = `Connexion à ${nom}`;
      $('charge').hidden = false;
    }, 700);
  }
  function arrivee() {
    connexion();
    gelee++;
    gel.className = 'parti';
    montrer();
  }

  /* ---------- bandes noires remplies avec les couleurs de l'image ---------- */
  const lumiere = fond.getContext('2d', { alpha: false });
  setInterval(() => {
    const utile =
      Options.lire('ambiance') &&
      !vid.paused &&
      !document.hidden &&
      vid.videoWidth &&
      Math.abs(vid.videoWidth / vid.videoHeight / (ecran.clientWidth / ecran.clientHeight) - 1) > 0.02;
    fond.classList.toggle('on', !!utile);
    if (!utile) return;
    lumiere.globalAlpha = 0.3;
    lumiere.drawImage(vid, 0, 0, fond.width, fond.height);
  }, 250);

  ecran.addEventListener('pointermove', montrer);
  ecran.addEventListener('pointerleave', () => !plein && !vid.paused && $('msg').hidden && ecran.classList.add('calme'));
  vid.addEventListener('pause', montrer);
  ecran.addEventListener('dblclick', (e) => e.target.closest('.ctl, #tiroir') || mode(!plein));
  ecran.addEventListener('click', (e) => {
    if (!e.target.closest('.ctl, #tiroir')) fermer();
    else if (plein && e.target.closest('.bts')) document.activeElement?.blur();
  });
  $('bChaines').innerHTML = ico('listeTv') + '<span>Chaînes</span>';
  $('bChaines').onclick = basculerTiroir;
  window.shbtv.surPleinEcran((on) => mode(on, false));
  heure();
  setInterval(heure, 1e4);

  return { montrer, bandeau, remplir, ouvrir, fermer, mode, touche, geler, connexion, arrivee, plein: () => plein };
})();
