'use strict';
const Reglages = (() => {
  const page = $('reglages'),
    THEMES = [
      ['auto', 'Automatique'],
      ['ciel', 'Ciel'],
      ['lavande', 'Lavande'],
      ['sable', 'Sable'],
      ['nuit', 'Nuit'],
      ['noir', 'Noir'],
    ],
    TAILLES = [
      [0.9, 'Petite'],
      [1, 'Normale'],
      [1.15, 'Grande'],
      [1.3, 'Très grande'],
    ],
    TOUCHES = [
      ['↑ ↓', 'Changer de chaîne'],
      ['← →', 'Ouvrir les chaînes en mode télé, ou avancer dans un film'],
      ['0 à 9', 'Aller à un numéro de chaîne'],
      ['F', 'Mode télé'],
      ['Espace', 'Pause'],
      ['M', 'Couper le son'],
      ['G', 'Guide TV'],
      ['/', 'Rechercher'],
    ];
  let version = '',
    maj = { etat: 'repos' };

  const choix = (nom, titre, sous, vs) =>
    `<div class="rg"><div class="t"><b id="r-${nom}">${titre}</b><small>${sous}</small></div><div class="seg" role="radiogroup" aria-labelledby="r-${nom}">${vs
      .map(
        ([v, t]) =>
          `<label><input type="radio" name="${nom}" value="${v}"${Options.lire(nom) == v ? ' checked' : ''}><span>${t}</span></label>`,
      )
      .join('')}</div></div>`;
  const bouton = (nom, titre, sous) =>
    `<label class="rg"><span class="t"><b>${titre}</b><small>${sous}</small></span><input type="checkbox" role="switch" name="${nom}"${Options.lire(nom) ? ' checked' : ''}></label>`;

  const ETATS = {
    repos: () => ['Les nouvelles versions viennent du dépôt GitHub de ShbTV', 'Rechercher une mise à jour', 'chercher'],
    cherche: () => ['Recherche en cours', ''],
    ajour: () => ['Tu as la dernière version', 'Rechercher à nouveau', 'chercher'],
    dispo: () => [`Version ${maj.version} disponible, ${Math.round(maj.taille / 1e6)} Mo`, 'Mettre à jour', 'installer'],
    charge: () => [`Téléchargement de la version ${maj.version}, ${maj.avance} %`, ''],
    finie: () => ['Fichier vérifié, ShbTV se relance dans quelques secondes', ''],
    paquet: () => ['Fichier vérifié, ouvre-le depuis le dossier qui vient de s\'afficher', ''],
    rate: () => [maj.texte, 'Réessayer', maj.version ? 'installer' : 'chercher'],
  };
  function dessinerMaj() {
    const zone = document.getElementById('zMaj');
    if (!zone) return;
    const [texte, action, quoi] = ETATS[maj.etat]();
    zone.innerHTML = `<div class="t"><b>Version ${esc(version)}</b><small role="status">${esc(texte)}</small>${maj.etat == 'charge' ? barre(maj.avance) : ''}</div>${action ? `<button class="btn ${maj.etat == 'dispo' ? 'p' : 's'}" data-maj="${quoi}">${action}</button>` : ''}`;
  }
  const passer = (suite) => {
    maj = { ...maj, ...suite };
    dessinerMaj();
  };

  async function chercher() {
    maj = { etat: 'repos' };
    passer({ etat: 'cherche' });
    try {
      const v = await window.shbtv.chercherMaj();
      passer(v ? { etat: 'dispo', ...v } : { etat: 'ajour' });
    } catch {
      passer({ etat: 'rate', texte: 'GitHub ne répond pas, vérifie ta connexion' });
    }
    return maj.etat == 'dispo';
  }
  async function installer() {
    passer({ etat: 'charge', avance: 0 });
    try {
      passer({ etat: (await window.shbtv.installerMaj()) ? 'finie' : 'paquet' });
    } catch {
      passer({ etat: 'rate', texte: "Le téléchargement n'a pas abouti, ta version actuelle n'a pas changé" });
    }
  }
  window.shbtv.surAvanceMaj((avance) => maj.etat == 'charge' && passer({ avance }));

  function dessiner() {
    page.innerHTML = `<div class="pt"><h1 class="pg">Réglages</h1></div><div class="regl">
<section><h2>Apparence</h2><div class="themes" role="radiogroup" aria-label="Thème">${THEMES.map(
      ([v, t]) =>
        `<label class="th"><input type="radio" name="theme" value="${v}"${Options.lire('theme') == v ? ' checked' : ''}><span class="mini" data-theme="${v}"><i></i><i></i><i></i></span><span>${t}</span></label>`,
    ).join('')}</div>
${choix('taille', "Taille de l'interface", 'Pour la lire de près ou depuis le canapé', TAILLES)}
${bouton('animations', 'Animations', 'Fondus entre les pages, les chaînes et les menus')}</section>
<section><h2>Image</h2>
${bouton('apercus', 'Aperçus des chaînes et des films', "Une image du flux quand tu passes sur une chaîne, et pour ce qui n'a ni logo ni affiche. À couper si ton abonnement refuse une deuxième connexion")}
${bouton('ambiance', 'Fond assorti', "Remplit les bandes noires avec les couleurs de l'image")}
${bouton('reprendre', 'Ouvrir en mode télé', 'ShbTV démarre en plein écran sur ta dernière chaîne')}</section>
<section><h2>Mises à jour</h2><div class="rg" id="zMaj"></div>
${bouton('majAuto', 'Vérifier au démarrage', "Tu choisis toujours quand l'installer")}</section>
<section><h2>Playlist</h2><div class="rg"><div class="t"><b>${esc(compte(B))}</b><small>Gardée sur ton PC</small></div><button class="btn s" data-playlist>Changer</button></div></section>
<section class="large"><h2>Raccourcis</h2><dl>${TOUCHES.map(
      ([k, t]) =>
        `<div><dt>${k
          .split(' ')
          .map((x) => (x == 'à' ? 'à' : `<kbd>${x}</kbd>`))
          .join(' ')}</dt><dd>${t}</dd></div>`,
    ).join('')}</dl></section></div>`;
    dessinerMaj();
  }

  page.addEventListener('change', ({ target: { name, type, checked, value } }) => {
    const v = type == 'checkbox' ? checked : name == 'taille' ? +value : value;
    if (name == 'theme' && Options.anime() && document.startViewTransition) document.startViewTransition(() => Options.ecrire(name, v));
    else Options.ecrire(name, v);
  });
  page.addEventListener('click', (e) => {
    const b = e.target.closest('button');
    if (b?.dataset.maj == 'chercher') chercher();
    if (b?.dataset.maj == 'installer') installer();
    if (b && 'playlist' in b.dataset) $('ouvre').click();
  });
  window.shbtv.version().then((v) => {
    version = v;
    dessinerMaj();
  });

  return {
    dessiner,
    async verifierSeul() {
      if (maj.etat != 'repos') return;
      if (await chercher()) dit(`Version ${maj.version} disponible`, () => va('reglages'), 'Voir');
      else maj = { etat: 'repos' };
    },
  };
})();
