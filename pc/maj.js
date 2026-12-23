'use strict';
const { createHash } = require('node:crypto');
const { createWriteStream } = require('node:fs');
const { chmod, copyFile, mkdir, rename, rm } = require('node:fs/promises');
const path = require('node:path');
const { Transform } = require('node:stream');
const { pipeline } = require('node:stream/promises');
const { setTimeout: attendre } = require('node:timers/promises');

const DEPOT = 'ImraneSAHAB/ShbTV';

function comparer(a, b) {
  const [x, y] = [a, b].map((v) => v.split('.').map(Number));
  return x[0] - y[0] || x[1] - y[1] || x[2] - y[2];
}

/** @param fichier nom du fichier pour ce système : la même version contient l'exe, l'AppImage, le .deb et l'APK. */
function choisir(versions, actuelle, fichier) {
  const candidates = [];
  for (const { draft, prerelease, tag_name: tag, assets = [] } of versions) {
    const version = /^v(\d+\.\d+\.\d+)$/.exec(tag)?.[1];
    const asset = assets.find((a) => a.name === fichier && a.state === 'uploaded');
    const empreinte = /^sha256:([0-9a-f]{64})$/.exec(asset?.digest)?.[1];
    if (draft || prerelease || !version || !empreinte || comparer(version, actuelle) <= 0) continue;
    if (!asset.browser_download_url.startsWith(`https://github.com/${DEPOT}/releases/download/`)) continue;
    candidates.push({ version, fichier, adresse: asset.browser_download_url, taille: asset.size, empreinte });
  }
  return candidates.sort((a, b) => comparer(b.version, a.version))[0] ?? null;
}

async function chercher(fetch, actuelle, fichier) {
  const r = await fetch(`https://api.github.com/repos/${DEPOT}/releases?per_page=50`, {
    headers: { Accept: 'application/vnd.github+json' },
  });
  if (!r.ok) throw new Error(`GitHub répond ${r.status}`);
  return choisir(await r.json(), actuelle, fichier);
}

/** Télécharge la version dans son propre dossier et vérifie son empreinte avant de la rendre. */
async function telecharger(fetch, { version, fichier, adresse, taille, empreinte }, dossier, avance) {
  const ici = path.join(dossier, version);
  await mkdir(ici, { recursive: true });
  const recue = path.join(ici, fichier);
  const r = await fetch(adresse);
  if (!r.ok || !r.body) throw new Error(`Téléchargement refusé (${r.status})`);
  const hache = createHash('sha256');
  let recu = 0;
  const suivi = new Transform({
    transform(morceau, _, suite) {
      hache.update(morceau);
      recu += morceau.length;
      avance(Math.min(1, recu / taille));
      suite(null, morceau);
    },
  });
  await pipeline(r.body, suivi, createWriteStream(recue));
  if (hache.digest('hex') !== empreinte) {
    await rm(recue, { force: true });
    throw new Error('Le fichier reçu est abîmé');
  }
  // Sans ce droit, Linux refuse d'ouvrir une AppImage.
  await chmod(recue, 0o755);
  return recue;
}

/**
 * Sous Windows, l'ancien exe reste verrouillé tant que l'ancienne appli n'est pas fermée.
 * La nouvelle, déjà ouverte, prend donc sa place dès qu'il est libre : les raccourcis restent bons.
 */
async function remplacer(source, cible) {
  const copie = `${cible}.nouveau`;
  await copyFile(source, copie);
  for (let essai = 0; ; essai++) {
    try {
      return await rename(copie, cible);
    } catch (e) {
      if (essai === 60) {
        await rm(copie, { force: true });
        throw e;
      }
      await attendre(500);
    }
  }
}

module.exports = { chercher, choisir, telecharger, remplacer };
