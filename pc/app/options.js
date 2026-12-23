'use strict';
// Chargé dans l'en-tête : le thème s'applique avant le premier affichage.
const Options = (() => {
  const valeurs = { theme: 'auto', taille: 1, animations: true, apercus: true, ambiance: true, majAuto: true, reprendre: false };
  try {
    Object.assign(valeurs, JSON.parse(localStorage.getItem('shbtv-reglages')));
  } catch {}

  function appliquer() {
    document.documentElement.dataset.theme = valeurs.theme;
    document.documentElement.classList.toggle('sans-anim', !valeurs.animations);
    window.shbtv?.taille?.(valeurs.taille);
    barre();
  }
  /** Les boutons de la fenêtre sont dessinés par le système : on leur donne les couleurs du thème. */
  function barre() {
    const { backgroundColor: fond, color: encre } = getComputedStyle(document.documentElement);
    window.shbtv?.barre?.({ fond, encre, hauteur: Math.round(64 * valeurs.taille) });
  }
  appliquer();
  matchMedia('(prefers-color-scheme: dark)').addEventListener('change', barre);

  return {
    lire: (nom) => valeurs[nom],
    ecrire(nom, valeur) {
      valeurs[nom] = valeur;
      try {
        localStorage.setItem('shbtv-reglages', JSON.stringify(valeurs));
      } catch {}
      appliquer();
    },
    anime: () => valeurs.animations && !matchMedia('(prefers-reduced-motion: reduce)').matches,
  };
})();
