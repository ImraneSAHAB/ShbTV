'use strict';
// Lance l'appli construite, puis vérifie qu'elle s'ouvre, lit un film et un flux HLS, et passe en mode télé.
// Usage : node test/fumee.js <appli> [--court] [options pour l'appli]
// --court s'arrête au premier film : assez pour vérifier qu'un paquet installé s'ouvre et lit une vidéo.
const assert = require('node:assert/strict');
const { execFileSync, spawn } = require('node:child_process');
const { once } = require('node:events');
const { mkdirSync, mkdtempSync, readFileSync, readdirSync, readlinkSync, statSync, writeFileSync } = require('node:fs');
const { createServer } = require('node:http');
const os = require('node:os');
const path = require('node:path');
const { setTimeout: attendre } = require('node:timers/promises');
const connecter = require('./connecter.js');

const PORT = 9333;
const playlist = readFileSync(path.join(__dirname, '..', '..', 'exemples', 'test.m3u'), 'utf8').split('\n');
const captures = path.join(__dirname, '..', 'dist', 'captures');

/** Mémoire de tous les processus de ShbTV, en Mo. Sous Linux, une page partagée n'est comptée qu'une fois. */
function memoire() {
  if (process.platform === 'win32') {
    const total = execFileSync('powershell', [
      '-NoProfile',
      '-Command',
      '(Get-Process ShbTV | Measure-Object PrivateMemorySize64 -Sum).Sum / 1MB',
    ]);
    return parseFloat(String(total).replace(',', '.'));
  }
  let ko = 0;
  for (const pid of readdirSync('/proc')) {
    try {
      if (path.basename(readlinkSync(`/proc/${pid}/exe`)) !== 'shbtv') continue;
      ko += +/^Pss:\s+(\d+)/m.exec(readFileSync(`/proc/${pid}/smaps_rollup`, 'utf8'))[1];
    } catch {} // Pas un processus, ou il vient de se fermer.
  }
  return ko / 1024;
}

async function main() {
  mkdirSync(captures, { recursive: true });
  const profil = mkdtempSync(path.join(os.tmpdir(), 'shbtv-'));
  const [chemin, ...options] = process.argv.slice(2);
  const court = options.includes('--court');
  const exe = path.resolve(chemin);
  // Comme après une mise à jour : l'appli doit prendre la place de cet « ancien » fichier.
  const ancien = path.join(profil, 'ancien ShbTV.exe');
  writeFileSync(ancien, 'ancienne version');
  const depart = Date.now();
  spawn(exe, [`--remote-debugging-port=${PORT}`, `--user-data-dir=${profil}`, ...options.filter((o) => o !== '--court')], {
    stdio: 'inherit',
    env: { ...process.env, SHBTV_REMPLACE: ancien },
  });

  const { chrome, page } = await connecter(PORT);
  // L'appli se ferme avant d'avoir répondu à la demande.
  const fermer = async () => (await chrome.newBrowserCDPSession()).send('Browser.close').catch(() => {});
  const erreurs = [];
  page.on('pageerror', (e) => erreurs.push(e.message));
  const ouverture = ((Date.now() - depart) / 1000).toFixed(1);
  assert.match(await page.textContent('#accueil .titre p'), /5 chaînes et 3 films/);
  assert.ok(await page.evaluate(() => navigator.windowControlsOverlay.visible), "les boutons de la fenêtre ne sont pas dans l'en-tête");
  // Ce film n'a pas d'affiche dans la playlist : l'image de sa jaquette vient forcément de lui.
  await page.locator('#accueil .rang').first().scrollIntoViewIfNeeded();
  await page.waitForSelector('#accueil [data-f*="MKV"] img.ap', { timeout: 45_000 });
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
    await page.locator('#liste .ch', { hasText: nom }).click();
    await attendre(500);
    return lit(20);
  };

  assert.ok(await film('Big Buck Bunny'), 'le film MP4 ne démarre pas');
  if (court) {
    console.log(`::notice::${exe} s'ouvre et lit un film`);
    return fermer();
  }
  assert.ok(await film('Test fichier MKV'), 'le fichier MKV ne démarre pas');
  assert.ok(await chaine('Test Tears of Steel'), 'le flux HLS ne démarre pas');
  await page.screenshot({ path: path.join(captures, 'direct.png') });

  // Logos et affiches viennent d'un autre site : on signale ceux qui manquent.
  await page.click('[data-v=films]');
  await attendre(4000);
  const images = await page.evaluate(() =>
    [...L.slice(0, 3), ...B.films.slice(0, 2)].map((x) => {
      const i = document.querySelector(`${x.type === 'live' ? '#liste' : '#films'} [data-x="${CSS.escape(x.id)}"] :is(.lo, .po)`);
      return [x.nom, i?.naturalWidth > 0 ? `${i.naturalWidth}x${i.naturalHeight}` : '', Logos.fond(x.logo)];
    }),
  );
  for (const [nom, taille, fond] of images)
    console.log(`::${taille ? 'notice' : 'warning'}::Image de ${nom} : ${taille || 'absente'} ${fond && `sur fond ${fond}`}`);
  await page.click('[data-v=direct]');
  await page.waitForSelector('#direct:not([hidden])');

  // Mode télé : toute la fenêtre, puis une autre chaîne choisie dans la liste avec les flèches.
  const tele = () => page.evaluate(() => [document.body.classList.contains('tele'), innerHeight === screen.height]);
  await page.keyboard.press('f');
  await attendre(1500);
  assert.deepEqual(await tele(), [true, true], 'le mode télé ne remplit pas l’écran');
  await page.keyboard.press('ArrowRight');
  await page.waitForSelector('#tiroir.on .ch:focus');
  await page.screenshot({ path: path.join(captures, 'tele.png') });
  await page.keyboard.press('ArrowDown');
  await page.keyboard.press('Enter');
  await page.waitForFunction(() => document.getElementById('qNom').textContent === 'Test Angel One');
  assert.ok(await lit(20), 'la chaîne choisie en mode télé ne démarre pas');
  await page.waitForSelector('#ecran.calme');

  // Poids en pleine lecture : mémoire de toute l'appli et part du temps prise par l'interface.
  const cdp = await page.context().newCDPSession(page);
  await cdp.send('Performance.enable');
  const occupe = async () => (await cdp.send('Performance.getMetrics')).metrics.find((m) => m.name === 'TaskDuration').value;
  const avant = await occupe();
  await attendre(8000);
  const charge = (((await occupe()) - avant) / 8) * 100;
  const poids = `fichier ${Math.round(statSync(exe).size / 1e6)} Mo, ouverture ${ouverture} s, mémoire ${Math.round(memoire())} Mo, interface ${charge.toFixed(1)} % d'un cœur`;
  console.log(`::notice::Poids : ${poids}`);

  await page.keyboard.press('Escape');
  await attendre(1500);
  assert.deepEqual(await tele(), [false, false], 'le mode télé ne se ferme pas');

  for (const ecran of ['guide', 'series', 'liste', 'reglages']) await page.click(`[data-v=${ecran}]`);
  await page.locator('.th', { hasText: 'Noir' }).click();
  await page.waitForFunction(() => getComputedStyle(document.documentElement).backgroundColor === 'rgb(0, 0, 0)', null, { timeout: 5000 });
  assert.match(await page.textContent('#zMaj'), new RegExp(`Version ${require('../package.json').version}`));
  await page.locator('#zMaj button').click();
  await page.waitForFunction(() => /dernière version|disponible|ne répond pas/.test(document.getElementById('zMaj').textContent));
  console.log(`::notice::Mise à jour : ${await page.textContent('#zMaj small')}`);
  await page.screenshot({ path: path.join(captures, 'reglages.png') });
  assert.equal(statSync(ancien).size, statSync(exe).size, "l'ancienne appli n'a pas été remplacée");

  // Ces adresses dépendent d'autres sites : on signale seulement celles qui ne répondent plus.
  const bilan = [];
  for (const nom of ['Arte', 'TV5 Monde Info', 'Le Figaro TV']) bilan.push([nom, await chaine(nom)]);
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
  const demandes = [];
  const serveur = createServer((q, r) => {
    demandes.push(q.url);
    r.end('#EXTM3U\n#EXTINF:-1,Locale\nhttp://127.0.0.1/x.m3u8\n');
  }).listen(0, '127.0.0.1');
  await once(serveur, 'listening');
  await page.click('#ouvre');
  await page.fill('#url', `http://127.0.0.1:${serveur.address().port}/get.php?username=a&password=b`);
  await page.click('#fu button');
  await page.waitForFunction(() => /^1 chaîne /.test(document.getElementById('etat').textContent), null, { timeout: 10_000 });
  await page.click('.seg:has([value="fi"]) label:last-child');
  await page.fill('#srv', `127.0.0.1:${serveur.address().port}/`);
  await page.fill('#ident', 'léa');
  await page.fill('#mdp', 'a&b');
  await page.screenshot({ path: path.join(captures, 'identifiants.png') });
  await page.click('#fi button');
  await page.waitForFunction(() => /^1 chaîne /.test(document.getElementById('etat').textContent), null, { timeout: 10_000 });
  assert.deepEqual(demandes, ['/get.php?username=a&password=b', '/get.php?username=l%C3%A9a&password=a%26b&type=m3u_plus&output=ts']);

  assert.equal(await page.evaluate(() => typeof gc), 'function', 'le nettoyage de la mémoire est absent');

  assert.deepEqual(erreurs, []);
  console.log(
    '::notice::Appli ouverte, films MP4 et MKV, flux HLS, aperçus, mode télé, thèmes et remplacement de l’ancienne version vérifiés',
  );
  await fermer();
}

main().then(
  () => process.exit(0),
  (e) => {
    console.log(`::error::${String(e.message).trim().replaceAll('\n', '%0A')}`);
    console.error(e);
    process.exit(1);
  },
);
