'use strict';
// Vérifie que ShbTV-PC.exe ne se décompresse qu'une fois, et ne garde que sa version. Windows seulement.
// Usage : node test/lanceur.js dist/ShbTV-PC.exe
const assert = require('node:assert/strict');
const { execFile, execFileSync, spawn } = require('node:child_process');
const { once } = require('node:events');
const { copyFileSync, existsSync, mkdirSync, mkdtempSync, readdirSync, statSync, writeFileSync } = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { setTimeout: attendre } = require('node:timers/promises');
const { promisify } = require('node:util');
const connecter = require('./connecter.js');

const PORT = 9334;
const versions = path.join(process.env.LOCALAPPDATA, 'ShbTV', 'appli');

function fausseVersion(nom) {
  const dossier = path.join(versions, nom);
  mkdirSync(path.join(dossier, 'resources'), { recursive: true });
  writeFileSync(path.join(dossier, 'resources', 'app.asar'), nom);
  return dossier;
}

/** L'image que l'Explorateur affiche pour ce fichier. */
function icone(fichier) {
  const lire = `Add-Type -A System.Drawing; $s = New-Object IO.MemoryStream
    [Drawing.Icon]::ExtractAssociatedIcon('${fichier}').ToBitmap().Save($s, 'Png'); [Convert]::ToBase64String($s.ToArray())`;
  return execFileSync('powershell', ['-NoProfile', '-Command', lire], { encoding: 'utf8' }).trim();
}

async function main() {
  const exe = path.resolve(process.argv[2]);
  const options = [`--remote-debugging-port=${PORT}`, `--user-data-dir=${mkdtempSync(path.join(os.tmpdir(), 'shbtv-'))}`];

  /** Double-clique `fois` fois sur l'exe, puis ferme l'appli. @return les secondes avant l'accueil. */
  const ouvrir = async (fois) => {
    const depart = Date.now();
    const lanceurs = Array.from({ length: fois }, () => spawn(exe, options, { stdio: 'inherit' }));
    const fins = Promise.all(lanceurs.map((l) => once(l, 'exit')));
    const { chrome } = await connecter(PORT);
    const secondes = (Date.now() - depart) / 1000;
    for (const [code] of await fins) assert.equal(code, 0, 'le lanceur a échoué');
    await attendre(1000);
    assert.equal(chrome.contexts()[0].pages().length, 1, 'ShbTV est ouvert en double');
    await (await chrome.newBrowserCDPSession()).send('Browser.close').catch(() => {});
    await attendre(2000);
    return secondes;
  };

  fausseVersion('0.0.1-fermee');
  const ouverte = fausseVersion('0.0.2-ouverte');
  copyFileSync(process.execPath, path.join(ouverte, 'ShbTV.exe'));
  const occupee = spawn(path.join(ouverte, 'ShbTV.exe'), ['-e', 'setInterval(() => {}, 1000)']);
  await once(occupee, 'spawn');

  // Pendant la préparation, une petite fenêtre dit que ShbTV arrive.
  const attente = promisify(execFile)('powershell', [
    '-NoProfile',
    '-Command',
    'foreach ($i in 1..200) { $t = (Get-Process ShbTV-PC -ErrorAction Ignore).MainWindowTitle | ? { $_ }; if ($t) { $t; break }; sleep -m 50 }',
  ]);
  const premiere = await ouvrir(2);
  assert.match((await attente).stdout, /^ShbTV/, "rien ne s'affiche pendant la préparation");
  const restent = readdirSync(versions);
  const [actuelle] = restent.filter((v) => !v.startsWith('0.0.'));
  assert.deepEqual(restent.sort(), ['0.0.2-ouverte', actuelle], 'seules cette version et celle encore ouverte doivent rester');
  assert.ok(existsSync(path.join(ouverte, 'resources', 'app.asar')), 'une version encore ouverte a perdu des fichiers');

  assert.equal(icone(exe), icone(path.join(versions, actuelle, 'ShbTV.exe')), "l'exe n'a pas le logo de ShbTV");

  occupee.kill();
  await once(occupee, 'exit');
  const { birthtimeMs } = statSync(path.join(versions, actuelle));
  const suivante = await ouvrir(1);
  assert.deepEqual(readdirSync(versions), [actuelle], "l'ancienne version n'a pas été effacée");
  assert.equal(statSync(path.join(versions, actuelle)).birthtimeMs, birthtimeMs, "l'appli s'est décompressée une deuxième fois");
  console.log(`::notice::Ouverture : ${premiere.toFixed(1)} s la première fois, puis ${suivante.toFixed(1)} s`);
}

main().then(
  () => process.exit(0),
  (e) => {
    console.log(`::error::${String(e.message).trim().replaceAll('\n', '%0A')}`);
    console.error(e);
    process.exit(1);
  },
);
