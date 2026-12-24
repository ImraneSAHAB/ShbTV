'use strict';
const $ = (i) => document.getElementById(i),
  esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => '&#' + c.charCodeAt() + ';');
const P = {
  home: '<path d="m3 11 9-8 9 8v9a1 1 0 0 1-1 1h-5v-7H9v7H4a1 1 0 0 1-1-1z"/>',
  tv: '<rect x="2" y="7" width="20" height="15" rx="2"/><path d="m17 2-5 5-5-5"/>',
  grid: '<rect x="3" y="4" width="18" height="16" rx="2"/><path d="M3 10h18M9 4v16M15 10v10"/>',
  film: '<rect x="3" y="3" width="18" height="18" rx="2"/><path d="M8 3v18M16 3v18M3 12h18M3 7.5h5M3 16.5h5M16 7.5h5M16 16.5h5"/>',
  serie: '<path d="m12 2 10 5-10 5L2 7zM2 12l10 5 10-5M2 17l10 5 10-5"/>',
  dossier: '<path d="M3 20a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1h6l3 3h9a1 1 0 0 1 1 1v11a1 1 0 0 1-1 1z"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  search: '<circle cx="11" cy="11" r="7"/><path d="m20 20-4-4"/>',
  star: '<path class="etoile" d="m12 3 2.7 5.6 6.1.8-4.5 4.2 1.1 6.1L12 16.8l-5.4 2.9 1.1-6.1-4.5-4.2 6.1-.8z"/>',
  play: '<path d="M7 4v16l13-8z"/>',
  pause: '<path d="M8 5v14M16 5v14"/>',
  prev: '<path d="m6 15 6-6 6 6"/>',
  next: '<path d="m6 9 6 6 6-6"/>',
  vol: '<path d="M11 5 6 9H3v6h3l5 4zM15.5 8.5a5 5 0 0 1 0 7M18.5 6a9 9 0 0 1 0 12"/>',
  mute: '<path d="M11 5 6 9H3v6h3l5 4zM16 9.5l5 5M21 9.5l-5 5"/>',
  full: '<path d="M8 3H3v5M16 3h5v5M8 21H3v-5M16 21h5v-5"/>',
  bell: '<path d="M6 8a6 6 0 0 1 12 0c0 7 3 8 3 8H3s3-1 3-8M10 20a2 2 0 0 0 4 0"/>',
  x: '<path d="M6 6l12 12M18 6 6 18"/>',
  ok: '<path d="m5 12 5 5L20 7"/>',
  ret: '<path d="M19 12H5M11 6l-6 6 6 6"/>',
  edit: '<path d="M4 20h4L20 8l-4-4L4 16z"/>',
  bin: '<path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13"/>',
  reduire: '<path d="M3 8h5V3M21 8h-5V3M3 16h5v5M21 16h-5v5"/>',
  listeTv:
    '<rect x="3" y="4" width="7" height="6" rx="1"/><rect x="3" y="14" width="7" height="6" rx="1"/><path d="M14 6h7M14 9h4M14 16h7M14 19h4"/>',
  reglages: '<path d="M4 7h9M19 7h1M4 17h1M11 17h9"/><circle cx="16" cy="7" r="3"/><circle cx="8" cy="17" r="3"/>',
  rec: '<path d="M12 6 5 12l7 6zM20 6l-7 6 7 6z"/>',
  av: '<path d="m12 6 7 6-7 6zM4 6l7 6-7 6z"/>',
};
const ico = (n) => `<svg class="i${n == 'star' ? ' etoile' : ''}" viewBox="0 0 24 24" aria-hidden="true">${P[n]}</svg>`;
const lire = (k, d) => {
    try {
      return JSON.parse(localStorage.getItem('shbtv-' + k)) ?? d;
    } catch {
      return d;
    }
  },
  garde = (k, v) => {
    try {
      localStorage.setItem('shbtv-' + k, JSON.stringify(v));
      return true;
    } catch {
      return false;
    }
  };
/* les grosses playlists vont dans IndexedDB */
const idb = (f) =>
  new Promise((ok, ko) => {
    const r = indexedDB.open('shbtv', 1);
    r.onupgradeneeded = () => r.result.createObjectStore('k');
    r.onerror = ko;
    r.onsuccess = () => {
      const t = r.result.transaction('k', 'readwrite'),
        q = f(t.objectStore('k'));
      t.oncomplete = () => {
        r.result.close();
        ok(q.result);
      };
      t.onerror = t.onabort = ko;
    };
  });

const R = (n, f) => Array.from({ length: n }, (_, i) => f(i)).join('');
const MIN = 6e4,
  T0 = Math.floor(Date.now() / (30 * MIN)) * 30 * MIN,
  C = ['#fff', '#b8e0fc', '#8fa8ff', '#cadbff', '#d9bfa5'];

/** @param fichier le texte de la playlist, dans un Blob */
const lirePlaylist = (fichier) =>
  new Promise((ok, ko) => {
    const w = new Worker('m3u.js');
    w.onmessage = ({ data }) => {
      w.terminate();
      ok(data);
    };
    w.onerror = ko;
    w.postMessage(fichier);
  });
const dt = (s) => {
  const m = /^(\d{4})(\d\d)(\d\d)(\d\d)(\d\d)(\d\d)?\s*([+-]\d{4})?/.exec(s || '');
  if (!m) return NaN;
  const z = m[7] || '+0000';
  return Date.UTC(m[1], m[2] - 1, m[3], m[4], m[5], m[6] || 0) - (z[0] == '-' ? -1 : 1) * (+z.slice(1, 3) * 60 + +z.slice(3)) * MIN;
};
function xmltv(txt) {
  const x = new DOMParser().parseFromString(txt, 'text/xml');
  if (x.querySelector('parsererror')) throw 0;
  const ids = {},
    cle = (s) =>
      String(s || '')
        .toLowerCase()
        .replace(/[^\p{L}\p{N}]/gu, '');
  for (const c of L) {
    if (c.tvg) (ids[cle(c.tvg)] ??= []).push(c);
    (ids['n' + cle(c.nom)] ??= []).push(c);
  }
  const vers = {};
  for (const e of x.getElementsByTagName('channel')) {
    const id = e.getAttribute('id'),
      s = new Set(ids[cle(id)]);
    for (const d of e.getElementsByTagName('display-name')) ids['n' + cle(d.textContent)]?.forEach((c) => s.add(c));
    vers[id] = [...s];
  }
  let n = 0;
  const eff = new Set(),
    de = Date.now() - 6 * 36e5,
    a = Date.now() + 36 * 36e5;
  for (const e of x.getElementsByTagName('programme')) {
    const id = e.getAttribute('channel'),
      cs = vers[id] || ids[cle(id)];
    if (!cs?.length) continue;
    const s = dt(e.getAttribute('start')),
      f = dt(e.getAttribute('stop'));
    if (!(f > de && s < a)) continue;
    const p = {
      a: s,
      b: f,
      t: e.getElementsByTagName('title')[0]?.textContent || 'Sans titre',
      d: e.getElementsByTagName('desc')[0]?.textContent || '',
    };
    for (const c of cs) {
      if (!eff.has(c)) {
        c.pr = [];
        eff.add(c);
      }
      c.pr.push(p);
    }
    n++;
  }
  for (const c of eff) c.pr.sort((p, q) => p.a - q.a);
  return [n, eff.size];
}

/* ---------- état ---------- */
let B,
  L = [],
  IDX = new Map(),
  EP = new Map(),
  fav = new Set(),
  dos = [],
  pos = {},
  rec = [],
  rap = lire('rap', []).filter((r) => r.a > Date.now() - MIN);
let cat = 'Toutes',
  cur = null,
  max = 150,
  vue = 'accueil',
  param = '',
  pause = false,
  vod = null,
  tri = { films: 'recent', series: 'recent' },
  gen = { films: 'Tous', series: 'Tous' },
  pag = { films: 60, series: 60 },
  filF = 'Tout',
  ajoutA = null;
const h = (t) => new Date(t).toLocaleTimeString('fr-FR', { hour: '2-digit', minute: '2-digit' }),
  now = (c) => {
    const t = Date.now();
    return c.pr.find((p) => p.a <= t && p.b > t);
  },
  pct = (p) => Math.max(0, Math.min(100, ((Date.now() - p.a) / (p.b - p.a)) * 100));
const mn = (s) => {
    const m = Math.round(s / 60);
    return m < 60 ? m + ' min' : Math.floor(m / 60) + ' h ' + String(m % 60).padStart(2, '0');
  },
  hms = (s) => {
    s = Math.max(0, Math.floor(s || 0));
    const a = Math.floor(s / 3600),
      b = Math.floor(s / 60) % 60,
      c = String(s % 60).padStart(2, '0');
    return a ? `${a}:${String(b).padStart(2, '0')}:${c}` : `${b}:${c}`;
  };
const pl = (n, s) => `${n.toLocaleString('fr-FR')} ${s}${n > 1 && !s.endsWith('s') ? 's' : ''}`;
/** Rend la mémoire d'un gros travail terminé : une playlist importée, une vidéo arrêtée, des aperçus pris. */
let aNettoyer = 0;
function menage() {
  clearTimeout(aNettoyer);
  aNettoyer = setTimeout(() => window.gc?.({ type: 'major', execution: 'async' }), 2000);
}
const SANS_PROG = Object.freeze([]);
function pose(b) {
  // Des milliers de titres partagent quelques catégories : une seule copie de chaque nom suffit.
  const noms = new Map(),
    partage = (s) => noms.get(s) ?? (noms.set(s, s), s),
    ancien = Date.now() - 6 * 36e5;
  for (const l of [b.live, b.films, b.series]) for (const x of l) x.cat = partage(x.cat);
  B = b;
  L = b.live = b.live.map((c, i) => ({
    ...c,
    type: 'live',
    n: i + 1,
    pr: c.pr?.length ? c.pr.filter((p) => p.b > ancien) : SANS_PROG,
    c: C[i % 5],
    m:
      c.m ||
      (c.nom.match(/[\p{L}\p{N}]+/gu) || ['?'])
        .slice(0, 2)
        .map((w) => w[0])
        .join('')
        .toUpperCase(),
  }));
  b.films.forEach((f, i) => {
    f.type = 'film';
    f.c = C[1 + (i % 4)];
  });
  b.series.forEach((s, i) => {
    s.type = 'serie';
    s.c = C[1 + (i % 4)];
  });
  IDX = new Map([...L, ...b.films, ...b.series].map((x) => [x.id, x]));
  EP = new Map();
  for (const s of b.series) for (const a of s.sais) for (const e of a.eps) EP.set(e.id, { s, a, e });
  fav = new Set(lire('fav', []));
  dos = lire('dossiers', []);
  pos = lire('pos', {});
  rec = lire('rec', []);
  cur = L.find((c) => c.id == lire('cur')) || L[0] || null;
  cat = 'Toutes';
  max = 150;
  gen = { films: 'Tous', series: 'Tous' };
  pag = { films: 60, series: 60 };
}
const sauveD = () => garde('dossiers', dos),
  sauveF = () => garde('fav', [...fav]),
  sauveP = () => garde('pos', pos);
async function sauveB() {
  try {
    await idb((s) =>
      s.put(
        { live: L.map(({ nom, cat, logo, tvg, id, url, pr }) => ({ nom, cat, logo, tvg, id, url, pr })), films: B.films, series: B.series },
        'base',
      ),
    );
    return true;
  } catch {
    return false;
  }
}

/* ---------- briques ---------- */
const barre = (n) => `<span class="cord"><i style="width:${Math.max(0, Math.min(100, n)).toFixed(1)}%"></i></span>`,
  cord = (p) => barre(pct(p));
/* Adresses d'images mortes : on ne les redemande pas avant le prochain lancement. */
const cassees = new Set();
const affiche = (x) => (/^https?:/i.test(x.logo || '') && !cassees.has(x.logo) ? x.logo : '');
/**
 * Tuile. Une chaîne montre son logo, un film ou une série son affiche.
 * Sans image dans la playlist, on prend une image dans le flux ; un film a alors une jaquette avec son titre.
 */
const vis = (x, f = 'p', grand = false) => {
  const live = x.type == 'live',
    u = affiche(x),
    ap = grand || !u || (!live && f == 'l') ? (grand ? Apercus.GRAND : '') + x.id : '',
    fond = live && Logos.fond(u),
    titre = !u && !live && f == 'p';
  return (
    `<span class="vis ${f}${titre ? ' jaq' : ''}" data-x="${esc(x.id)}"${ap && ` data-ap="${esc(ap)}"`}${fond ? ` style="--logo:${esc(fond)}"` : ''}>${ico(live ? 'tv' : x.type)}` +
    (u && !(grand && !live)
      ? `<img class="${live ? 'lo' : 'po'}" src="${esc(u)}" alt="" loading="lazy" referrerpolicy="no-referrer">`
      : '') +
    (ap && Apercus.balise(ap)) +
    (titre ? `<span class="tj"><b>${esc(x.nom)}</b>${x.an ? `<small class="num">${x.an}</small>` : ''}</span>` : '') +
    '</span>'
  );
};
document.addEventListener(
  'error',
  ({ target: i }) => {
    const t = i.tagName == 'IMG' && i.closest('.vis');
    if (!t) return;
    const x = IDX.get(t.dataset.x);
    if (i.className.startsWith('ap') || !x) return i.remove();
    cassees.add(x.logo);
    t.outerHTML = vis(x, t.classList.contains('l') ? 'l' : 'p', t.dataset.ap?.startsWith(Apercus.GRAND));
  },
  true,
);
const etoile = (id) =>
  `<button class="coin" data-fav="${esc(id)}" aria-pressed="${fav.has(id)}" aria-label="Favori">${ico('star')}</button>`;
const croix = (id, d) => `<button class="coin x" data-ote="${esc(id)}" data-d="${d}" aria-label="Retirer du dossier">${ico('x')}</button>`;
const nbEp = (s) => s.sais.reduce((n, a) => n + a.eps.length, 0),
  sous = (x) =>
    x.type == 'film'
      ? [x.an, x.cat].filter(Boolean).join(', ')
      : x.type == 'serie'
        ? pl(x.sais.length, 'saison') + ', ' + x.cat
        : now(x)?.t || x.cat;
function carte(x, d) {
  const c = d ? croix(x.id, d) : etoile(x.id);
  if (x.type == 'live') {
    const p = now(x);
    return `<div class="aff"><button data-id="${esc(x.id)}">${vis(x, 'l')}<b class="cut">${esc(p ? p.t : x.nom)}</b><small class="cut">${esc(p ? `${x.nom}, jusqu'à ${h(p.b)}` : x.cat)}</small></button>${c}</div>`;
  }
  const p = pos[x.id];
  return `<div class="aff"><button data-f="${esc(x.id)}"><span class="cad">${vis(x)}${p && !p.vu ? barre((p.t / p.d) * 100) : ''}</span><b class="cut">${esc(x.nom)}</b><small class="cut">${esc(sous(x))}</small></button>${c}</div>`;
}
const deux = (xs, d) => {
  const a = xs.filter((x) => x.type == 'live'),
    b = xs.filter((x) => x.type != 'live'),
    t = a.length && b.length;
  return (
    (b.length
      ? `${t ? '<div class="lig" style="margin-top:0"><h2>Films et séries</h2></div>' : ''}<div class="g">${b.map((x) => carte(x, d)).join('')}</div>`
      : '') +
    (a.length ? `${t ? '<div class="lig"><h2>Chaînes</h2></div>' : ''}<div class="g w">${a.map((x) => carte(x, d)).join('')}</div>` : '')
  );
};
const contenu = (d) => d.items.map((i) => IDX.get(i)).filter(Boolean);
const pochette = (d) => {
  const xs = contenu(d);
  return `<button class="dos" data-va="dossier-${d.id}"><span class="poch" style="--c:${esc(d.c)}"><i class="dosd"></i>${[0, 1, 2].map((i) => (xs[i] ? vis(xs[i]) : '<span></span>')).join('')}<i class="dosf"><b class="cut">${esc(d.nom)}</b><small>${xs.length ? pl(xs.length, 'titre') : 'Vide'}</small></i></span></button>`;
};
const neuf =
  '<button class="dos" data-neuf><span class="poch"><span class="poch neuf" style="position:absolute;inset:14% 0 0;aspect-ratio:auto">' +
  ico('plus') +
  '<b>Nouveau dossier</b></span></span></button>';
let tb,
  annule = null;
function dit(t, undo, bouton = 'Annuler') {
  annule = undo || null;
  $('pop').children[1].textContent = t;
  $('pop').children[2].hidden = !undo;
  $('pop').children[2].textContent = bouton;
  $('pop').classList.add('on');
  (document.querySelector('dialog[open]') || (document.body.classList.contains('tele') ? $('ecran') : document.body)).append($('pop'));
  clearTimeout(tb);
  tb = setTimeout(() => $('pop').classList.remove('on'), undo ? 7000 : 3500);
}
$('pop').children[2].onclick = () => {
  annule?.();
  annule = null;
  $('pop').classList.remove('on');
};

/* ---------- pages ---------- */
const encours = () =>
  Object.entries(pos)
    .filter(([, p]) => !p.vu && p.t > 20)
    .sort((a, b) => b[1].q - a[1].q)
    .map(([id, p]) => {
      const e = EP.get(id),
        x = e ? e.s : IDX.get(id);
      return x && { id, x, p, sous: e ? `Saison ${e.a.n}, épisode ${e.e.n}` : x.cat };
    })
    .filter(Boolean);
function rAccueil() {
  const d = new Date(),
    H = d.getHours(),
    jour = d.toLocaleDateString('fr-FR', { weekday: 'long' }),
    t = jour[0].toUpperCase() + jour.slice(1) + (H < 5 ? ', la nuit' : H < 12 ? ' matin' : H < 18 ? ' après-midi' : ' soir');
  const lf = [...fav, ...rec].map((i) => IDX.get(i)).filter((x, i, a) => x?.type == 'live' && a.indexOf(x) == i),
    une = lf[0] || L[0],
    ec = encours().slice(0, 4),
    dir = [...new Set([...lf, ...L])].filter((x) => x != une).slice(0, 4),
    p = une && now(une),
    f = une || B.films[0] || B.series[0];
  const lig = (t, v, l, c, w) =>
    c ? `<div class="lig"><h2>${t}</h2><button data-va="${v}">${l}</button></div><div class="${w}">${c}</div>` : '';
  $('accueil').innerHTML =
    `<div class="une"${ec.length ? '' : ' style="grid-template-columns:minmax(0,1fr)"'}><div class="haut a"><div class="titre"><h1>${t}</h1><p>${compte(B)}</p></div><img src="${$('perso').src}" alt="Le monstre, accoudé au-dessus de l'écran"></div>
 ${f ? `<div class="hero">${vis(f, 'l', true)}<div class="bas"><div><small class="cut">${f.type == 'live' ? (p ? `En direct sur ${esc(f.nom)}, jusqu'à ${h(p.b)}` : 'En direct') : esc(sous(f))}</small><h2 class="cut">${esc(p ? p.t : f.nom)}</h2></div>${f.type == 'live' ? `<button class="btn b" data-tele="${esc(f.id)}">${ico('full')}Plein écran</button><button class="btn p" data-id="${esc(f.id)}">${ico('play')}Regarder</button>` : `<button class="btn p" data-f="${esc(f.id)}">${ico('play')}Regarder</button>`}</div></div>` : ''}
 ${ec.length ? `<section class="repr"><h2>Reprendre</h2>${ec.map((e) => `<button class="l" data-joue="${esc(e.id)}">${vis(e.x, 'l')}<span><b class="cut">${esc(e.x.nom)}</b><small class="cut">${esc(e.sous)}</small><small class="num">Encore ${mn(e.p.d - e.p.t)}</small>${barre((e.p.t / e.p.d) * 100)}</span></button>`).join('')}</section>` : ''}</div>` +
    lig(
      'Films',
      'films',
      'Tous les films',
      B.films
        .slice(0, 14)
        .map((x) => carte(x))
        .join(''),
      'rang',
    ) +
    `<div class="lig"><h2>Tes dossiers</h2><button data-va="liste">Ma liste</button></div><div class="gd">${dos.slice(0, 4).map(pochette).join('')}${neuf}</div>` +
    lig('En direct', 'direct', 'Toutes les chaînes', dir.map((x) => carte(x)).join(''), 'rang w') +
    lig(
      'Séries',
      'series',
      'Toutes les séries',
      B.series
        .slice(0, 14)
        .map((x) => carte(x))
        .join(''),
      'rang',
    );
}
function rCata(k) {
  const l = B[k],
    cs = ['Tous', ...new Set(l.map((x) => x.cat))].slice(0, 120),
    g = gen[k];
  let f = g == 'Tous' ? l.slice() : l.filter((x) => x.cat == g);
  if (tri[k] == 'az') f.sort((a, b) => a.nom.localeCompare(b.nom, 'fr'));
  if (tri[k] == 'an') f.sort((a, b) => (b.an || 0) - (a.an || 0));
  if (tri[k] == 'nv') f = f.filter((x) => (x.type == 'film' ? !pos[x.id]?.vu : x.sais.some((a) => a.eps.some((e) => !pos[e.id]?.vu))));
  $(k).innerHTML =
    `<div class="pt"><h1 class="pg">${k == 'films' ? 'Films' : 'Séries'}</h1><small>${pl(f.length, 'titre')}</small><div class="fin">${l.length ? `<div class="cats">${cs.map((c) => `<button data-gen="${esc(c)}" data-k="${k}" aria-pressed="${c == g}">${esc(c)}</button>`).join('')}</div><select id="tri-${k}" data-tri="${k}" aria-label="Trier">${[['recent', 'Ordre de la playlist'], ['az', 'De A à Z'], ...(k == 'films' ? [['an', 'Les plus récents']] : []), ['nv', 'Pas encore vus']].map(([v, t]) => `<option value="${v}"${tri[k] == v ? ' selected' : ''}>${t}</option>`).join('')}</select>` : ''}</div></div>` +
    (f.length
      ? `<div class="g">${f
          .slice(0, pag[k])
          .map((x) => carte(x))
          .join(
            '',
          )}</div>${f.length > pag[k] ? `<button class="btn" data-plus="${k}" style="margin:24px auto 0;display:flex">Afficher la suite</button>` : ''}`
      : `<div class="zero"><h2>${l.length ? 'Rien à afficher ici' : `Pas de ${k == 'films' ? 'film' : 'série'} dans ta playlist`}</h2><p>${l.length ? 'Change de genre ou de tri' : 'Ils apparaissent ici tout seuls quand ta playlist en contient'}</p></div>`);
}
function rMaListe() {
  const xs = [...fav].map((i) => IDX.get(i)).filter(Boolean),
    T = { Tout: 0, Chaînes: 'live', Films: 'film', Séries: 'serie' },
    f = T[filF] ? xs.filter((x) => x.type == T[filF]) : xs;
  $('liste2').innerHTML =
    `<div class="pt"><h1 class="pg">Ma liste</h1></div><div class="gd">${dos.map(pochette).join('')}${neuf}</div><div class="pt" style="padding-top:40px"><h2 class="pg" style="font-size:22px;line-height:28px">Favoris</h2><div class="fin"><div class="cats">${Object.keys(
      T,
    )
      .map((t) => `<button data-ff="${t}" aria-pressed="${t == filF}">${t}</button>`)
      .join(
        '',
      )}</div></div></div>${f.length ? deux(f) : `<div class="zero"><h2>Pas encore de favori</h2><p>Touche l'étoile sur une affiche ou sous le lecteur pour garder un titre ici</p></div>`}`;
}
function rDossier() {
  const d = dos.find((d) => d.id == param);
  if (!d) return va('liste');
  const xs = contenu(d);
  $('dossier').innerHTML =
    `<div class="pt"><button class="btn" data-va="liste" aria-label="Retour à Ma liste">${ico('ret')}</button><h1 class="pg">${esc(d.nom)}</h1><small>${xs.length ? pl(xs.length, 'titre') : ''}</small><div class="fin"><button class="btn p" data-aj="${d.id}">${ico('plus')}Ajouter</button><button class="btn" data-ren="${d.id}">${ico('edit')}Modifier</button><button class="btn" data-sup="${d.id}">${ico('bin')}Supprimer</button></div></div>${xs.length ? deux(xs, d.id) : `<div class="zero"><h2>Ce dossier est vide</h2><p>Mets-y des chaînes, des films et des séries, mélangés comme tu veux</p><button class="btn p" data-aj="${d.id}">${ico('plus')}Ajouter</button></div>`}`;
}

/* fiche film ou série */
let fiS = 0,
  fiId = null;
const tousEp = (s) => s.sais.flatMap((a) => a.eps);
function aVoir(s) {
  const t = tousEp(s);
  let k = -1,
    q = -1;
  t.forEach((e, i) => {
    const p = pos[e.id];
    if (p && p.q >= q) {
      q = p.q;
      k = i;
    }
  });
  if (k < 0) return t[0];
  return pos[t[k].id].vu ? t[k + 1] || t[0] : t[k];
}
function fiche(id, garder) {
  const x = IDX.get(id);
  if (!x) return;
  if (!garder) {
    fiId = id;
    fiS =
      x.type == 'serie'
        ? Math.max(
            0,
            x.sais.findIndex((a) => a.eps.includes(aVoir(x))),
          )
        : 0;
  }
  const s = x.type == 'serie',
    e = s && aVoir(x),
    cible = s ? e.id : id,
    p = pos[cible],
    lab = s
      ? `${p && !p.vu && p.t > 20 ? 'Reprendre' : 'Regarder'} S${EP.get(e.id).a.n} É${e.n}`
      : p && !p.vu && p.t > 20
        ? `Reprendre à ${hms(p.t)}`
        : 'Regarder',
    f = fav.has(id);
  $('dF').innerHTML =
    `<div class="fi">${vis(x)}<div class="x"><div><div class="tete"><h2>${esc(x.nom)}</h2><button class="ic" data-ferme aria-label="Fermer">${ico('x')}</button></div><p class="meta">${[
      x.an,
      x.cat,
      s ? pl(x.sais.length, 'saison') : x.dur && mn(x.dur),
      s ? pl(nbEp(x), 'épisode') : p?.vu && 'Déjà vu',
    ]
      .filter(Boolean)
      .map((t) => `<span>${esc(t)}</span>`)
      .join('')}</p></div>
 ${x.desc ? `<p>${esc(x.desc)}</p>` : ''}<div class="act"><button class="btn p" data-joue="${esc(cible)}">${ico('play')}${lab}</button><button class="btn s" data-fav="${esc(id)}" aria-pressed="${f}">${ico('star')}${f ? 'Favori' : 'Mettre en favori'}</button><button class="btn s" data-range="${esc(id)}">${ico('dossier')}Ranger</button>${s ? '' : `<button class="btn s" data-vu="${esc(id)}">${ico('ok')}${p?.vu ? 'Marquer non vu' : 'Marquer vu'}</button>`}</div></div></div>
 ${
   s
     ? `<div class="eps"><div class="cats">${x.sais.map((a, i) => `<button data-sais="${i}" aria-pressed="${i == fiS}">Saison ${a.n}</button>`).join('')}</div>${x.sais[
         fiS
       ].eps
         .map((e) => {
           const p = pos[e.id];
           return `<div class="ep"><button data-joue="${esc(e.id)}"><span class="n num">${e.n}</span><span class="t"><b class="cut">${esc(e.t)}</b>${p && !p.vu && p.t > 20 ? barre((p.t / p.d) * 100) : ''}</span>${e.dur ? `<small class="num">${mn(e.dur)}</small>` : ''}</button><button class="ic" data-vu="${esc(e.id)}" aria-pressed="${!!p?.vu}" aria-label="Épisode vu">${ico('ok')}</button></div>`;
         })
         .join('')}</div>`
     : ''
 }`;
  if (!$('dF').open) {
    $('dF').showModal();
    $('dF').scrollTop = 0;
  }
}

/* direct */
const filtre = () => {
  const q = $('q').value.trim().toLowerCase();
  return L.filter(
    (c) =>
      (cat == 'Toutes' || (cat == 'Favoris' ? fav.has(c.id) : c.cat == cat)) &&
      (!q || c.nom.toLowerCase().includes(q) || (now(c)?.t || '').toLowerCase().includes(q)),
  );
};
function rCats() {
  const cs = ['Toutes', 'Favoris', ...new Set(L.map((c) => c.cat))];
  if (!cs.includes(cat)) cat = 'Toutes';
  const x = cs.map((c) => `<button data-cat="${esc(c)}" aria-pressed="${c == cat}">${esc(c)}</button>`).join('');
  for (const i of ['cats', 'cats2', 'cats3']) $(i).innerHTML = x;
}
const lignes = (xs, n) =>
  xs
    .slice(0, n)
    .map((c) => {
      const p = now(c);
      return `<button class="ch" data-id="${esc(c.id)}" aria-current="${c == cur}">${vis(c, 'l')}<span class="t"><b class="cut">${esc(c.nom)}</b><small class="cut">${esc(p ? p.t : c.cat)}</small>${p ? cord(p) : ''}</span><span class="n num">${c.n}</span></button>`;
    })
    .join('');
function rListe() {
  const f = filtre();
  $('liste').innerHTML =
    lignes(f, max) + (f.length > max ? `<button class="btn s" id="plus" style="width:100%;margin:8px 0">Afficher la suite</button>` : '') ||
    `<p class="vide">${cat == 'Favoris' && !$('q').value ? 'Aucune chaîne en favori. Ajoute-la avec le bouton Favori sous le lecteur' : 'Rien à ce nom dans tes chaînes'}</p>`;
}
const estRap = (c, p) => rap.some((r) => r.id == c.id && r.a == p.a);
const cloche = (c, p) =>
  `<button class="ic" data-rap="${esc(c.id)}" data-a="${p.a}" aria-pressed="${estRap(c, p)}" aria-label="Rappel pour ${esc(p.t)}">${ico('bell')}</button>`;
function rFiche() {
  const c = cur;
  if (!c) {
    $('titre').textContent = 'Pas de chaîne dans ta playlist';
    for (const i of ['meta', 'desc', 'prog', 'actD', 'suite', 'ailleurs']) $(i).innerHTML = '';
    $('hA').hidden = true;
    return;
  }
  const p = now(c),
    f = fav.has(c.id);
  $('meta').innerHTML = `<span class="live">En direct</span>${p ? `<span>${esc(c.nom)}</span>` : ''}<span>${esc(c.cat)}</span>`;
  $('titre').textContent = p ? p.t : c.nom;
  $('desc').textContent = p ? p.d : 'Pas de programme pour cette chaîne. Ajoute ton fichier XMLTV pour le voir ici.';
  Tele.bandeau();
  $('prog').hidden = !p;
  if (p) $('prog').innerHTML = `<span>${h(p.a)}</span>${cord(p)}<span>${h(p.b)}</span>`;
  $('actD').innerHTML =
    `<button class="btn" data-fav="${esc(c.id)}" aria-pressed="${f}">${ico('star')}Favori</button><button class="btn" data-range="${esc(c.id)}">${ico('dossier')}Ranger</button><button class="btn tel" data-va="guide">${ico('grid')}Guide</button>`;
  const s = c.pr.filter((p) => p.a > Date.now()).slice(0, 3);
  $('suite').innerHTML = s.length
    ? `<h2 class="sec">Ensuite sur ${esc(c.nom)}</h2><div class="suite">${s.map((p) => `<div><time class="num">${h(p.a)}</time><span class="cut">${esc(p.t)}</span><small class="num">${Math.round((p.b - p.a) / MIN)} min</small>${cloche(c, p)}</div>`).join('')}</div>`
    : '';
  const autres = L.filter((x) => x != c),
    a = [...autres.filter((x) => x.cat == c.cat).slice(0, 8), ...autres.filter((x) => x.cat != c.cat).slice(0, 8)].slice(0, 8);
  $('hA').hidden = $('ailleurs').hidden = !a.length;
  $('ailleurs').innerHTML = a.map((x) => carte(x)).join('');
}
function rGuide() {
  const px = innerWidth < 900 ? 4 : 5,
    d = T0 - 30 * MIN,
    H = 5 * 60,
    w = H * px,
    x = (t) => ((t - d) / MIN) * px,
    f = filtre().slice(0, 60);
  $('grille').innerHTML =
    `<div class="lg h num"><div class="c"></div><div class="r" style="width:${w}px">${R(H / 30, (i) => `<span style="left:${i * 30 * px}px">${h(d + i * 30 * MIN)}</span>`)}${f.length ? `<div class="fil" style="left:${x(Date.now())}px"></div>` : ''}</div></div>` +
    f
      .map(
        (c) =>
          `<div class="lg"><button class="c" data-id="${esc(c.id)}">${vis(c, 'l')}<span class="cut" title="${esc(c.nom)}">${esc(c.nom)}</span></button><div class="r" style="width:${w}px">${
            c.pr
              .filter((p) => p.b > d && p.a < d + H * MIN)
              .map((p) => {
                const t = Date.now(),
                  n = p.a <= t && p.b > t,
                  l = Math.max(0, x(p.a)),
                  r = Math.min(w, x(p.b));
                return `<button class="bloc ${n ? 'now' : p.b <= t ? 'past' : ''}" style="--fait:${n ? (((x(t) - l) / (r - l)) * 100).toFixed(1) : 0}%;left:${l + 2}px;width:${Math.max(4, r - l - 4)}px" ${p.b <= t ? 'disabled' : n ? `data-id="${esc(c.id)}"` : `data-rap="${esc(c.id)}" data-a="${p.a}" aria-pressed="${estRap(c, p)}"`} title="${esc(p.t)}"><b class="cut">${esc(p.t)}</b><small class="num">${estRap(c, p) ? ico('bell') : ''}${h(p.a)} – ${h(p.b)}</small></button>`;
              })
              .join('') || '<span class="vide" style="display:block">Pas de programme</span>'
          }</div></div>`,
      )
      .join('') +
    (f.length ? '' : `<p class="vide">Aucune chaîne dans cette catégorie</p>`);
}

/* ---------- navigation ---------- */
const NAV = [
    ['accueil', 'home', 'Accueil'],
    ['direct', 'tv', 'Direct'],
    ['guide', 'grid', 'Guide'],
    ['films', 'film', 'Films'],
    ['series', 'serie', 'Séries'],
    ['liste', 'dossier', 'Ma liste'],
  ],
  ECR = { liste: 'liste2' };
const REND = {
  accueil: rAccueil,
  films: () => rCata('films'),
  series: () => rCata('series'),
  liste: rMaListe,
  dossier: rDossier,
  guide: () => {
    rCats();
    rGuide();
  },
  direct: () => {
    rCats();
    rListe();
    rFiche();
  },
  lecture() {},
  reglages: () => Reglages.dessiner(),
};
$('nav').innerHTML = NAV.map(([v, i, t]) => `<button data-va="${v}" data-v="${v}">${ico(i)}${t}</button>`).join('');
const dessine = () => REND[vue]();
function route() {
  const r = location.hash.slice(1),
    [v, ...q] = r.split('-');
  let n = REND[v] ? v : 'accueil';
  if (n == 'lecture' && !vod) n = 'accueil';
  const av = vue;
  param = q.join('-');
  if (av != n && (av == 'lecture' || av == 'direct')) {
    note();
    coupe();
    if (av == 'lecture') vod = null;
    Tele.mode(false);
    menage();
  }
  vue = n;
  for (const k of Object.keys(REND)) $(ECR[k] || k).hidden = k != n;
  document
    .querySelectorAll('[data-v]')
    .forEach((b) =>
      b.dataset.v == (n == 'dossier' ? 'liste' : n) ? b.setAttribute('aria-current', 'page') : b.removeAttribute('aria-current'),
    );
  dessine();
  if (n == 'direct' || n == 'lecture') {
    $(n == 'direct' ? 'posteD' : 'posteL').append($('ecran'));
    const l = n == 'direct';
    for (const b of ['bPrev', 'bNext']) $(b).hidden = !l;
    for (const b of ['bRec', 'bAv']) $(b).hidden = l;
    joue();
  }
  if (av != n || n == 'dossier') $('pages').scrollTop = 0;
}
function va(v) {
  document.querySelectorAll('dialog[open]').forEach((d) => d.close());
  if (location.hash.slice(1) == v) route();
  else location.hash = v;
}
addEventListener('hashchange', route);

/* ---------- lecteur ---------- */
let moteur = null,
  essai = 0,
  der = 0;
const vid = $('vid'),
  libs = {};
const lib = (u, g) =>
  (libs[u] ??= new Promise((ok, ko) => {
    const s = document.createElement('script');
    s.src = u;
    s.onload = () => ok(window[g]);
    s.onerror = () => {
      delete libs[u];
      ko();
    };
    document.head.append(s);
  }));
/* Vidéo gardée en mémoire. Par défaut, une chaîne HD garde jusqu'à trois minutes déjà vues, soit plus de 150 Mo. */
const TAMPON_TS = {
    autoCleanupSourceBuffer: true,
    autoCleanupMaxBackwardDuration: 30,
    autoCleanupMinBackwardDuration: 10,
    lazyLoadMaxDuration: 60,
  },
  TAMPON_HLS = { backBufferLength: 10, maxBufferSize: 30e6 };
const LIBS = { hls: '../node_modules/hls.js/dist/hls.min.js', ts: '../node_modules/mpegts.js/dist/mpegts.js' };
const sorteDeFlux = (u, film) => {
  const ch = new URL(u).pathname;
  if ((film && !/\.(m3u8|ts)$/i.test(ch)) || /\.(mp4|webm|mp3|mkv)$/i.test(ch)) return 'fichier';
  return /\.ts$/i.test(ch) || !/\.\w{2,5}$/.test(ch) ? 'ts' : 'hls';
};
const rate = (t, p) => {
  $('msg').hidden = false;
  $('msg').innerHTML = `<h2>${esc(t)}</h2><p>${esc(p)}</p>`;
};
function coupe() {
  essai++;
  Apercus.lecteur('');
  Tele.connexion();
  vid.onerror = null;
  try {
    moteur?.destroy();
  } catch {}
  moteur = null;
  vid.removeAttribute('src');
  vid.load();
}
function rCtl() {
  $('bPlay').innerHTML = ico(pause ? 'play' : 'pause');
  Tele.montrer();
  $('bPlay').ariaLabel = pause ? 'Lecture' : 'Pause';
  $('bMute').innerHTML = ico(vid.muted ? 'mute' : 'vol');
  $('bMute').ariaLabel = vid.muted ? 'Remettre le son' : 'Couper le son';
}
/** Une chaîne qui refuse la première demande en a droit à une deuxième : le serveur libère parfois la place en retard. */
async function joue(encore = true) {
  const film = vue == 'lecture',
    c = film ? vod : cur;
  if (c) Tele.geler(film ? c.x.id : c.id);
  coupe();
  const moi = essai;
  pause = false;
  $('msg').hidden = true;
  Tele.bandeau();
  if (!c) {
    vid.hidden = true;
    rate('Aucune chaîne', 'Ta playlist ne contient que des films ou des séries');
    return rCtl();
  }
  vid.hidden = false;
  Tele.connexion(c.nom);
  Apercus.lecteur(c.url);
  rCtl();
  const ko = () => {
    if (moi != essai) return;
    coupe();
    if (encore && !film) {
      const la = essai;
      Tele.connexion(c.nom);
      setTimeout(() => la == essai && joue(false), 1500);
      return;
    }
    rate(
      film ? 'Lecture impossible' : 'Cette chaîne ne répond pas',
      film
        ? "Le fichier est injoignable, ou son format n'est pas pris en charge (souvent le cas des .avi)."
        : 'Le flux est coupé ou son serveur refuse la connexion. Zappe ou réessaie avec le bouton lecture.',
    );
    pause = true;
    rCtl();
  };
  const lance = () => {
    if (film && c.t > 0) vid.currentTime = c.t;
    vid.play().catch((e) => {
      if (moi == essai && e.name == 'NotAllowedError') {
        pause = true;
        Tele.arrivee();
        rCtl();
      }
    });
  };
  try {
    const u = c.url,
      sorte = sorteDeFlux(u, film);
    if (sorte == 'fichier') {
      vid.src = u;
      vid.onerror = ko;
      vid.addEventListener('loadedmetadata', () => moi == essai && lance(), { once: true });
    } else if (sorte == 'ts') {
      const m = await lib(LIBS.ts, 'mpegts');
      if (moi != essai) return;
      moteur = m.createPlayer({ type: 'mpegts', isLive: !film, url: u }, TAMPON_TS);
      moteur.on(m.Events.ERROR, ko);
      moteur.attachMediaElement(vid);
      moteur.load();
      lance();
    } else {
      const H = await lib(LIBS.hls, 'Hls');
      if (moi != essai) return;
      moteur = new H({ capLevelToPlayerSize: true, abrEwmaDefaultEstimate: 4e6, ...TAMPON_HLS });
      moteur.on(H.Events.ERROR, (_, e) => e.fatal && ko());
      moteur.on(H.Events.MANIFEST_PARSED, lance);
      moteur.loadSource(u);
      moteur.attachMedia(vid);
    }
  } catch {
    ko();
  }
}
/** Le lecteur fournit lui-même l'aperçu de ce qu'il joue. */
let photo = 0;
function photographier() {
  const x = vue == 'lecture' ? vod?.x : vue == 'direct' ? cur : null;
  if (!x || vid.paused || Date.now() - photo < 6e4) return;
  if (Apercus.depuis(vid, x.id)) photo = Date.now();
}
vid.onplaying = () => {
  $('msg').hidden = true;
  pause = false;
  Tele.arrivee();
  rCtl();
  photo = 0;
  setTimeout(photographier, 3000);
};
vid.ontimeupdate = () => {
  if (vue == 'lecture' && vod && vid.duration) {
    vod.t = vid.currentTime;
    if (isFinite(vid.duration)) vod.d = vid.duration;
    tic();
  }
};
function tic() {
  const v = vod;
  if (!v) return;
  $('lA').textContent = hms(v.t);
  $('lB').textContent = v.d ? hms(v.d) : '';
  if (!tic.main) $('seek').value = v.d ? (v.t / v.d) * 1000 : 0;
  $('seek').style.setProperty('--p', (v.d ? (v.t / v.d) * 100 : 0) + '%');
  $('seek').setAttribute('aria-valuetext', hms(v.t));
  if (Math.abs(v.t - der) >= 5) note();
  if (v.d && v.t >= v.d - 0.3 && !v.fini) {
    v.fini = true;
    note();
    if (v.suiv) {
      dit('Épisode suivant');
      lit(v.suiv);
    } else {
      pause = true;
      rCtl();
    }
  }
}
function note() {
  const v = vod;
  if (!v || !v.d || v.t < 1) return;
  der = v.t;
  pos[v.id] = { t: Math.floor(v.t), d: Math.floor(v.d), q: Date.now(), ...(v.t / v.d > 0.93 ? { vu: 1 } : {}) };
  sauveP();
}
function lit(id) {
  const e = EP.get(id),
    x = e ? e.s : IDX.get(id);
  if (!x) return;
  if (vue == 'lecture') note();
  const p = pos[id],
    o = e ? e.e : x,
    t = e && tousEp(x),
    i = e && t.indexOf(e.e);
  vod = { id, nom: x.nom, url: o.url, d: p?.d || o.dur || 0, t: p && !p.vu ? p.t : 0, suiv: e && t[i + 1]?.id, x };
  der = vod.t;
  $('lT').textContent = x.nom;
  $('lS').textContent = e ? `Saison ${e.a.n}, épisode ${e.e.n} : ${e.e.t}` : [x.an, x.cat].filter(Boolean).join(', ');
  $('lD').textContent = x.desc || '';
  $('actL').innerHTML =
    `${vod.suiv ? `<button class="btn" data-joue="${esc(vod.suiv)}">${ico('av')}Épisode suivant</button>` : ''}<button class="btn" data-f="${esc(x.id)}">${ico(e ? 'serie' : 'film')}${e ? 'Tous les épisodes' : 'Fiche'}</button>`;
  va('lecture');
  tic();
}
function cherche(t) {
  const v = vod;
  if (!v) return;
  v.t = Math.max(0, Math.min(v.d || 1e9, t));
  v.fini = false;
  try {
    vid.currentTime = v.t;
  } catch {}
  tic();
}
$('seek').oninput = (e) => {
  tic.main = true;
  vod && cherche((e.target.value / 1000) * vod.d);
};
$('seek').onchange = () => {
  tic.main = false;
  note();
};
function met(c, bavard = true) {
  if (!c) return;
  cur = c;
  garde('cur', c.id);
  rec = [c.id, ...rec.filter((i) => i != c.id)].slice(0, 8);
  garde('rec', rec);
  if (vue != 'direct') return va('direct');
  joue();
  rListe();
  rFiche();
  $('zap').hidden = true;
  document.querySelector('.ch[aria-current=true]')?.scrollIntoView({ block: 'nearest' });
  if (bavard) $('pages').scrollTo({ top: 0, behavior: Options.anime() ? 'smooth' : 'auto' });
}
const saute = (d) => {
  const f = filtre(),
    l = f.length ? f : L,
    i = l.indexOf(cur);
  met(l[i < 0 ? 0 : (i + d + l.length) % l.length], false);
};
function lecture() {
  const c = vue == 'lecture' ? vod : cur;
  if (!c) return;
  if ((!vid.currentSrc && !moteur) || vid.error) return joue();
  else if (vid.paused) {
    pause = false;
    vid.play().catch(() => {});
  } else {
    pause = true;
    vid.pause();
    note();
  }
  rCtl();
}
const muet = () => {
    vid.muted = !vid.muted;
    rCtl();
  },
  plein = () => Tele.mode(!Tele.plein());
function rappel(id, a) {
  const c = IDX.get(id),
    p = c?.pr.find((p) => p.a == a);
  if (!p) return;
  if (estRap(c, p)) {
    rap = rap.filter((r) => !(r.id == id && r.a == a));
    dit('Rappel retiré');
  } else {
    rap.push({ id, a, t: p.t });
    dit(`Je te préviens à ${h(a)}`);
  }
  garde('rap', rap);
  if (vue == 'guide') {
    const g = $('grille'),
      x = g.scrollLeft,
      y = g.scrollTop;
    rGuide();
    g.scrollTo(x, y);
  } else rFiche();
}
addEventListener('pagehide', note);

/* ---------- favoris et dossiers ---------- */
const refais = () => {
  if (vue != 'lecture') dessine();
  if ($('dF').open) fiche(fiId, true);
};
function favori(id) {
  fav.has(id) ? fav.delete(id) : fav.add(id);
  sauveF();
  refais();
  if (!fav.has(id) && vue == 'liste')
    dit('Retiré des favoris', () => {
      fav.add(id);
      sauveF();
      refais();
    });
}
let ed = null,
  rangeId = null;
function editD(id, avec) {
  ed = { id, avec };
  const d = dos.find((d) => d.id == id);
  $('dDt').textContent = d ? 'Modifier le dossier' : 'Nouveau dossier';
  $('okD').textContent = d ? 'Enregistrer' : 'Créer le dossier';
  $('nomD').value = d?.nom || '';
  const c = d?.c || C[1 + (dos.length % 4)];
  $('coul').innerHTML = [
    ['#8fa8ff', 'Bleu roi'],
    ['#b8e0fc', 'Bleu ciel'],
    ['#cadbff', 'Lavande'],
    ['#d9bfa5', 'Sable'],
    ['#ffffff', 'Blanc'],
  ]
    .map(
      ([v, n]) =>
        `<label><input type="radio" name="c" value="${v}" aria-label="${n}"${v == c ? ' checked' : ''}><span style="background:${v}"></span></label>`,
    )
    .join('');
  $('dD').showModal();
  $('nomD').focus();
}
const cree = (nom, c, items = []) => {
  const d = { id: Date.now().toString(36), nom, c, items };
  dos.push(d);
  return d;
};
$('fD').onsubmit = (e) => {
  e.preventDefault();
  const nom = $('nomD').value.trim();
  if (!nom) return;
  const c = document.querySelector('#coul input:checked')?.value || '#8fa8ff';
  let d = dos.find((d) => d.id == ed.id);
  const n = !d;
  if (d) Object.assign(d, { nom, c });
  else d = cree(nom, c);
  sauveD();
  $('dD').close();
  if (n) va('dossier-' + d.id);
  else refais();
};
function supD(id) {
  const i = dos.findIndex((d) => d.id == id),
    d = dos[i];
  if (!d) return;
  dos.splice(i, 1);
  sauveD();
  va('liste');
  dit(`« ${d.nom} » supprimé`, () => {
    dos.splice(i, 0, d);
    sauveD();
    refais();
  });
}
const bascule = (d, id) => {
  const i = d.items.indexOf(id);
  i < 0 ? d.items.push(id) : d.items.splice(i, 1);
  sauveD();
};
function range(id) {
  rangeId = id;
  $('dAn').textContent = IDX.get(id)?.nom || '';
  $('dAl').innerHTML =
    dos
      .map((d) => {
        const y = d.items.includes(id);
        return `<button class="rl" data-dans="${d.id}" aria-pressed="${y}"><span class="c" style="background:${esc(d.c)}"></span><span class="t"><b class="cut">${esc(d.nom)}</b></span>${ico(y ? 'ok' : 'plus')}</button>`;
      })
      .join('') || "<p>Tu n'as pas encore de dossier, crée le premier juste en dessous</p>";
  if (!$('dA').open) $('dA').showModal();
}
$('fA').onsubmit = (e) => {
  e.preventDefault();
  const n = $('nomA').value.trim();
  if (!n) return;
  cree(n, C[1 + (dos.length % 4)], [rangeId]);
  sauveD();
  $('nomA').value = '';
  range(rangeId);
  refais();
};
function rRes() {
  const q = $('qg').value.trim().toLowerCase(),
    d = dos.find((d) => d.id == ajoutA),
    f = (l) => {
      const o = [];
      for (const x of l) {
        if (!q || x.nom.toLowerCase().includes(q) || (x.type == 'live' && (now(x)?.t || '').toLowerCase().includes(q))) o.push(x);
        if (o.length >= (q ? 12 : 4)) break;
      }
      return o;
    };
  $('res').innerHTML =
    [
      ['Films', B.films],
      ['Séries', B.series],
      ['Chaînes', L],
    ]
      .map(([t, l]) => {
        const r = f(l);
        return r.length
          ? `<h3>${t}</h3>` +
              r
                .map((x) => {
                  const y = d?.items.includes(x.id);
                  return `<button class="rl" ${d ? `data-tog="${esc(x.id)}" aria-pressed="${y}"` : x.type == 'live' ? `data-id="${esc(x.id)}"` : `data-f="${esc(x.id)}"`}>${vis(x, x.type == 'live' ? 'l' : 'p')}<span class="t"><b class="cut">${esc(x.nom)}</b><small class="cut">${esc(sous(x))}</small></span>${d ? ico(y ? 'ok' : 'plus') : ''}</button>`;
                })
                .join('')
          : '';
      })
      .join('') || '<p class="vide">Rien à ce nom dans ta playlist</p>';
}
function recherche(d) {
  ajoutA = d || null;
  $('qg').value = '';
  $('qg').placeholder = d ? `Ajouter à « ${dos.find((x) => x.id == d).nom} »` : 'Chaîne, film ou série';
  rRes();
  $('dR').showModal();
  $('qg').focus();
}
$('qg').oninput = rRes;
$('dR').onclose = () => {
  if (ajoutA) refais();
  ajoutA = null;
};

/* ---------- playlist ---------- */
const etat = (t, e) => {
    $('etat').textContent = t;
    $('etat').classList.toggle('err', !!e);
  },
  compte = (b) =>
    new Intl.ListFormat('fr').format(
      [
        [b.live, 'chaîne'],
        [b.films, 'film'],
        [b.series, 'série'],
      ]
        .filter(([l]) => l.length)
        .map(([l, nom]) => pl(l.length, nom)),
    );
const resume = () => etat(compte(B) + ' dans ta playlist');
function change(b) {
  coupe();
  vod = null;
  pose(b);
  $('q').value = '';
  route();
  resume();
  menage();
}
const estGuide = async (f) => /<tv[\s>]/i.test(await f.slice(0, 5000).text());
async function avale(f) {
  if (await estGuide(f)) {
    try {
      const [n, c] = xmltv(await f.text());
      refais();
      await sauveB();
      etat(n ? `${pl(n, 'programme')} sur ${pl(c, 'chaîne')}` : 'Aucun programme de ce guide ne correspond à tes chaînes', !n);
    } catch {
      etat('Ce fichier XMLTV est abîmé', 1);
    }
    return;
  }
  const b = await lirePlaylist(f);
  if (!b.live.length && !b.films.length && !b.series.length) return etat('Rien trouvé dans ce fichier', 1);
  change(b);
  if (!(await sauveB())) etat(compte(b) + '. Impossible de la garder sur le disque, il faudra la recharger la prochaine fois');
}
async function fichiers(fs) {
  const guides = [];
  for (const f of fs) (await estGuide(f)) ? guides.push(f) : await avale(f);
  for (const f of guides) await avale(f);
}
$('fic').onchange = async (e) => {
  const f = [...e.target.files];
  e.target.value = '';
  fichiers(f);
};
for (const t of ['dragover', 'dragleave', 'drop'])
  $('depot').addEventListener(t, (e) => {
    e.preventDefault();
    $('depot').classList.toggle('on', t == 'dragover');
    if (t == 'drop') fichiers(e.dataTransfer.files);
  });
async function telecharge(u) {
  etat('Chargement');
  try {
    const r = await fetch(u);
    if (!r.ok) throw 0;
    await avale(await r.blob());
  } catch {
    etat('Serveur injoignable. Vérifie ce que tu as tapé, ou télécharge le fichier M3U et dépose-le ici', 1);
  }
}
/** Même règle que core/Abonnement.kt : l'adresse de la playlist à partir de ce que donne l'abonnement. */
function adresseAbonnement(serveur, identifiant, mdp) {
  const m = /^(https?:\/\/)?([^\s/?#]+)([^\s?#]*)(\?\S*)?$/i.exec(serveur.trim());
  if (!m || m[2].endsWith(':') || !identifiant.trim() || !mdp.trim()) return null;
  // Certains collent l'adresse entière, avec get.php ou player_api.php au bout.
  const dossier = m[3].replace(/\/[^/]*\.php$/i, '').replace(/\/+$/, '');
  const [i, p] = [identifiant, mdp].map((v) => encodeURIComponent(v.trim()));
  return `${(m[1] || 'http://').toLowerCase()}${m[2]}${dossier}/get.php?username=${i}&password=${p}&type=m3u_plus&output=ts`;
}
$('fu').onsubmit = (e) => {
  e.preventDefault();
  telecharge($('url').value.trim());
};
$('fi').onsubmit = (e) => {
  e.preventDefault();
  const u = adresseAbonnement($('srv').value, $('ident').value, $('mdp').value);
  if (u) return telecharge(u);
  etat("Ce serveur n'est pas une adresse. Il ressemble à http://exemple.com:8080", 1);
  $('srv').focus();
};
for (const r of document.getElementsByName('par'))
  r.onchange = () => {
    for (const f of ['fu', 'fi']) $(f).hidden = f != r.value;
    $(r.value).querySelector('input').focus();
  };
const playlistTest = async () => new Blob([await window.shbtv.playlistTest()]);
$('essai').onclick = async () => avale(await playlistTest());
$('ouvre').onclick = () => {
  resume();
  $('dlg').showModal();
};

/* ---------- branchements ---------- */
$('ouvre').innerHTML = ico('plus') + '<span>Playlist</span>';
$('bReg').innerHTML = ico('reglages');
$('bRech').innerHTML = ico('search') + '<span>Rechercher</span>';
$('bRech').onclick = () => recherche();
for (const i of ['ir', 'ir2']) {
  $(i).innerHTML = ico('search');
  $(i).style.display = 'flex';
}
document.querySelectorAll('[data-ferme]').forEach((b) => (b.innerHTML = ico('x')));
$('bRet').innerHTML = ico('ret');
$('bRet').ariaLabel = 'Retour';
$('bRet').onclick = () => (history.length > 1 ? history.back() : va('accueil'));
for (const [b, i, l, f] of [
  ['bPrev', 'prev', 'Chaîne précédente', () => saute(-1)],
  ['bNext', 'next', 'Chaîne suivante', () => saute(1)],
  ['bRec', 'rec', 'Reculer de 10 secondes', () => cherche(vod.t - 10)],
  ['bAv', 'av', 'Avancer de 10 secondes', () => cherche(vod.t + 10)],
  ['bFull', 'full', 'Mode télé', plein],
]) {
  $(b).innerHTML = ico(i);
  $(b).ariaLabel = l;
  $(b).onclick = f;
}
$('bPlay').onclick = lecture;
$('bMute').onclick = muet;
/* La molette fait défiler les catégories, il peut y en avoir des dizaines. */
document.addEventListener(
  'wheel',
  (e) => {
    const c = e.target.closest?.('.cats');
    if (!c || c.scrollWidth <= c.clientWidth || Math.abs(e.deltaX) > Math.abs(e.deltaY)) return;
    e.preventDefault();
    c.scrollLeft += e.deltaY;
  },
  { passive: false },
);
$('vol').oninput = (e) => {
  vid.volume = e.target.value / 100;
  vid.muted = false;
  rCtl();
};
vid.volume = 0.8;
$('q').oninput = () => {
  max = 150;
  rListe();
};
document.querySelectorAll('dialog').forEach((d) => {
  d.addEventListener('click', (e) => {
    if (e.target == d) d.close();
  });
  d.addEventListener('close', () => d.contains($('pop')) && document.body.append($('pop')));
});
document.addEventListener('change', (e) => {
  const k = e.target.dataset?.tri;
  if (k) {
    tri[k] = e.target.value;
    pag[k] = 60;
    rCata(k);
  }
});
document.addEventListener('click', (e) => {
  const b = e.target.closest('button');
  if (!b) return;
  const d = b.dataset;
  if ('ferme' in d) b.closest('dialog').close();
  else if (d.cat) {
    cat = d.cat;
    max = 150;
    rCats();
    vue == 'guide' ? rGuide() : rListe();
    Tele.remplir();
  } else if (d.va) va(d.va);
  else if (d.rap) rappel(d.rap, +d.a);
  else if (d.fav) favori(d.fav);
  else if (d.id) {
    document.querySelectorAll('dialog[open]').forEach((x) => x.close());
    const direct = vue == 'direct';
    met(IDX.get(d.id), !b.closest('#liste, #tiroir'));
    if (direct) Tele.fermer();
  } else if (d.tele) {
    met(IDX.get(d.tele));
    Tele.mode(true);
  } else if (d.f) {
    $('dR').close();
    fiche(d.f);
  } else if (d.joue) lit(d.joue);
  else if (d.range) range(d.range);
  else if (d.gen) {
    gen[d.k] = d.gen;
    pag[d.k] = 60;
    const x = b.parentNode.scrollLeft;
    rCata(d.k);
    $(d.k).querySelector('.cats').scrollLeft = x;
  } else if (d.plus) {
    pag[d.plus] += 60;
    rCata(d.plus);
  } else if (d.ff) {
    filF = d.ff;
    rMaListe();
  } else if (d.sais) {
    fiS = +d.sais;
    fiche(fiId, true);
  } else if (d.vu) {
    const o = EP.get(d.vu)?.e || IDX.get(d.vu);
    if (pos[d.vu]?.vu) delete pos[d.vu];
    else pos[d.vu] = { t: o.dur || 1, d: o.dur || 1, vu: 1, q: Date.now() };
    sauveP();
    refais();
  } else if ('neuf' in d) editD();
  else if (d.ren) editD(d.ren);
  else if (d.sup) supD(d.sup);
  else if (d.aj) recherche(d.aj);
  else if (d.ote) {
    const o = dos.find((x) => x.id == d.d),
      i = o.items.indexOf(d.ote);
    o.items.splice(i, 1);
    sauveD();
    refais();
    dit('Retiré du dossier', () => {
      o.items.splice(i, 0, d.ote);
      sauveD();
      refais();
    });
  } else if (d.dans) {
    bascule(
      dos.find((x) => x.id == d.dans),
      rangeId,
    );
    range(rangeId);
    refais();
  } else if (d.tog) {
    bascule(
      dos.find((x) => x.id == ajoutA),
      d.tog,
    );
    const y = $('res').scrollTop;
    rRes();
    $('res').scrollTop = y;
  } else if (b.id == 'plus') {
    max += 150;
    rListe();
  }
});
let tape = '',
  tt;
addEventListener('keydown', (e) => {
  if (document.querySelector('dialog[open]') || e.ctrlKey || e.metaKey || e.altKey) return;
  const seek = e.target.id == 'seek';
  if (/INPUT|SELECT/.test(e.target.tagName) && !seek) {
    if (e.key == 'Escape') e.target.blur();
    return;
  }
  if (!seek && Tele.touche(e)) return e.preventDefault();
  const k = e.key.toLowerCase(),
    btn = e.target.tagName == 'BUTTON',
    D = vue == 'direct',
    V = vue == 'lecture';
  if (k == '/') {
    e.preventDefault();
    return recherche();
  }
  if (k == 'g' && !V) return va(vue == 'guide' ? 'direct' : 'guide');
  if (!D && !V) return;
  if (D && /^\d$/.test(k)) {
    tape = (tape + k).slice(-5);
    $('zap').textContent = tape;
    $('zap').hidden = false;
    clearTimeout(tt);
    tt = setTimeout(() => {
      const c = L[+tape - 1];
      tape = '';
      $('zap').hidden = true;
      if (c) met(c, false);
      else {
        dit('Pas de chaîne à ce numéro');
      }
    }, 900);
    return;
  }
  if (k == ' ' && btn) return;
  const f = {
    m: muet,
    f: plein,
    ' ': lecture,
    ...(D
      ? { arrowup: () => saute(-1), arrowdown: () => saute(1) }
      : { arrowleft: () => cherche(vod.t - 10), arrowright: () => cherche(vod.t + 10) }),
  }[k];
  if (f) {
    e.preventDefault();
    f();
  }
});
let dp = null;
setInterval(() => {
  const t = Date.now();
  for (const r of rap.filter((r) => r.a <= t)) dit(`Ça commence : ${r.t}`);
  const n = rap.length;
  rap = rap.filter((r) => r.a > t);
  if (n != rap.length) garde('rap', rap);
  photographier();
  if (vue != 'direct' || !cur) return;
  const p = now(cur);
  if (p != dp) {
    dp = p;
    rFiche();
  } else if (p) $('prog').querySelector('i').style.width = pct(p) + '%';
}, 2e4);
addEventListener('resize', () => {
  if (vue == 'guide') rGuide();
});
addEventListener('DOMContentLoaded', async () => {
  let b = null;
  try {
    b = await idb((s) => s.get('base'));
  } catch {}
  await Apercus.charger();
  const test = await lirePlaylist(await playlistTest()),
    urls = (x) => [...x.live, ...x.films, ...x.series].map((y) => y.url);
  // La playlist de test vient avec l'appli : on prend toujours celle de cette version.
  if (b && urls(b).every((u) => urls(test).includes(u))) b = null;
  pose(b || test);
  if (Options.lire('reprendre') && cur) {
    history.replaceState(null, '', '#direct');
    route();
    Tele.mode(true);
  } else route();
  document.body.classList.add('pret');
  if (Options.lire('majAuto')) setTimeout(Reglages.verifierSeul, 4000);
});
