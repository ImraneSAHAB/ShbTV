'use strict';
// Lance l'appli construite, puis vérifie qu'elle s'ouvre, lit un film et un flux HLS.
// Usage : node test/fumee.js <chemin de l'exe>
const assert = require('node:assert/strict');
const { spawn } = require('node:child_process');
const { once } = require('node:events');
const { mkdirSync, mkdtempSync, readFileSync } = require('node:fs');
const { createServer } = require('node:http');
const os = require('node:os');
const path = require('node:path');
const { setTimeout: attendre } = require('node:timers/promises');
const { chromium } = require('playwright-core');

const PORT = 9333;
const playlist = readFileSync(path.join(__dirname, '..', '..', 'exemples', 'test.m3u'), 'utf8').split('\n');
const captures = path.join(__dirname, '..', 'dist', 'captures');

async function connecter() {
  for (let essai = 0; essai < 60; essai++) {
    try {
      return await chromium.connectOverCDP(`http://127.0.0.1:${PORT}`);
    } catch {
      await attendre(1000);
    }
  }
  throw new Error("L'appli ne s'est pas ouverte en une minute");
}

async function main() {
  mkdirSync(captures, { recursive: true });
  const profil = mkdtempSync(path.join(os.tmpdir(), 'shbtv-'));
  const exe = path.resolve(process.argv[2]);
  spawn(exe, [`--remote-debugging-port=${PORT}`, `--user-data-dir=${profil}`], { stdio: 'inherit' });

  const chrome = await connecter();
  const page = chrome.contexts()[0].pages()[0];
  const erreurs = [];
  page.on('pageerror', (e) => erreurs.push(e.message));
  await page.waitForSelector('#accueil h1');
  assert.match(await page.textContent('#accueil .titre p'), /6 chaînes, 3 films/);
  await page.screenshot({ path: path.join(captures, 'accueil.png') });

  const lit = async (secondes) => {
    for (let i = 0; i < secondes * 2; i++) {
      if (await page.evaluate(() => document.getElementById('vid').currentTime > 1 && document.getElementById('vid').videoWidth > 0))
        return true;
      await attendre(500);
    }
    return false;
  };
  const film = async (nom) => {
    await page.click('[data-v=films]');
    await page.locator('#films [data-f]', { hasText: nom }).first().click();
    await page.locator('#dF [data-joue]').click();
    return lit(20);
  };
  const chaine = async (nom) => {
    await page.click('[data-v=direct]');
    await page.locator('.ch', { hasText: nom }).click();
    await attendre(500);
    return lit(20);
  };

  assert.ok(await film('Big Buck Bunny'), 'le film MP4 ne démarre pas');
  assert.ok(await film('Test fichier MKV'), 'le fichier MKV ne démarre pas');
  assert.ok(await chaine('Test Tears of Steel'), 'le flux HLS ne démarre pas');
  await page.screenshot({ path: path.join(captures, 'direct.png') });
  for (const ecran of ['guide', 'series', 'liste']) await page.click(`[data-v=${ecran}]`);

  // Ces adresses dépendent d'autres sites : on signale seulement celles qui ne répondent plus.
  const bilan = [];
  for (const nom of ['Arte', 'TV5 Monde Info', 'Le Figaro TV', 'KTO']) bilan.push([nom, await chaine(nom)]);
  bilan.push(['Tears of Steel', await film('Tears of Steel')]);
  for (const [nom, ok] of bilan) {
    const adresse = playlist[playlist.findIndex((l) => l.includes(`,${nom}`)) + 1];
    const statut = ok
      ? ''
      : await page.evaluate(
          (u) =>
            fetch(u).then(
              (r) => `réponse ${r.status}`,
              (e) => e.message,
            ),
          adresse,
        );
    console.log(`::${ok ? 'notice' : 'warning'}::${nom} ${ok ? 'se lit' : `ne se lit pas (${statut})`}`);
  }

  // Les serveurs IPTV n'autorisent pas les navigateurs (CORS) : l'appli doit passer quand même, en http simple.
  const serveur = createServer((_, r) => r.end('#EXTM3U\n#EXTINF:-1,Locale\nhttp://127.0.0.1/x.m3u8\n')).listen(0, '127.0.0.1');
  await once(serveur, 'listening');
  await page.click('#ouvre');
  await page.fill('#url', `http://127.0.0.1:${serveur.address().port}/get.php?username=a&password=b`);
  await page.click('#fu button');
  await page.waitForFunction(() => /^1 chaîne,/.test(document.getElementById('etat').textContent), null, { timeout: 10_000 });

  assert.deepEqual(erreurs, []);
  console.log('::notice::Appli ouverte, film MP4, MKV et flux HLS lus');
  // L'appli se ferme avant d'avoir répondu à la demande.
  await (await chrome.newBrowserCDPSession()).send('Browser.close').catch(() => {});
}

main().then(
  () => process.exit(0),
  (e) => {
    console.log(`::error::${String(e.message).split('\n')[0]}`);
    console.error(e);
    process.exit(1);
  },
);
