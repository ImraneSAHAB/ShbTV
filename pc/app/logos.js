'use strict';
/**
 * Un logo est souvent détouré : noir, il disparaît sur un thème sombre, blanc sur un thème clair.
 * On regarde donc ses couleurs une seule fois pour choisir le fond de sa tuile.
 */
const Logos = (() => {
  const CLAIR = '#f1f5ff',
    SOMBRE = '#1c2044',
    MAX = 3000;
  const lineaire = Array.from({ length: 256 }, (_, i) => (i / 255) ** 2.2);
  const fonds = new Map(lire('logos', [])),
    vus = new Set();
  let sauvegarde = 0;

  function choisir(image) {
    const l = 48,
      z = Math.min(l / (image.naturalWidth || l), l / (image.naturalHeight || l)),
      w = Math.max(1, Math.round((image.naturalWidth || l) * z)),
      h = Math.max(1, Math.round((image.naturalHeight || l) * z)),
      g = new OffscreenCanvas(w, h).getContext('2d', { willReadFrequently: true });
    g.drawImage(image, 0, 0, w, h);
    const d = g.getImageData(0, 0, w, h).data;
    let pleins = 0,
      noirs = 0,
      blancs = 0;
    for (let i = 0; i < d.length; i += 4) {
      if (d[i + 3] < 128) continue;
      const clarte = 0.2126 * lineaire[d[i]] + 0.7152 * lineaire[d[i + 1]] + 0.0722 * lineaire[d[i + 2]];
      pleins++;
      // En dessous, le contraste avec une tuile sombre passe sous 3:1.
      if (clarte < 0.235) noirs++;
      else if (clarte > 0.6) blancs++;
    }
    // Image sans transparence : la tuile prend la couleur de son coin.
    if (pleins > w * h * 0.97) return `rgb(${d[0]}, ${d[1]}, ${d[2]})`;
    if (noirs > pleins * 0.2) return CLAIR;
    return blancs > pleins * 0.2 ? SOMBRE : '';
  }

  async function regarder(u) {
    // « reload » : une réponse gardée en cache n'a pas l'autorisation d'être lue que l'appli ajoute aux réponses du réseau.
    const r = await fetch(u, { cache: 'reload', referrerPolicy: 'no-referrer' });
    if (!r.ok) return;
    const image = new Image();
    image.src = URL.createObjectURL(await r.blob());
    try {
      await image.decode();
      fonds.set(u, choisir(image));
    } finally {
      URL.revokeObjectURL(image.src);
    }
    clearTimeout(sauvegarde);
    sauvegarde = setTimeout(() => garde('logos', [...fonds].slice(-MAX)), 2000);
  }

  document.addEventListener(
    'load',
    async ({ target: i }) => {
      if (!i.classList?.contains('lo')) return;
      const u = i.getAttribute('src');
      if (fonds.has(u) || vus.has(u)) return;
      vus.add(u);
      await regarder(u).catch(() => {});
      if (!fonds.get(u)) return;
      document.querySelectorAll(`.lo[src="${CSS.escape(u)}"]`).forEach((e) => e.parentNode.style.setProperty('--logo', fonds.get(u)));
    },
    true,
  );
  return { fond: (u) => fonds.get(u) || '' };
})();
