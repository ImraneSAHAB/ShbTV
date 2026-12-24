'use strict';
const assert = require('node:assert/strict');
const { createHash } = require('node:crypto');
const { mkdtempSync, existsSync, readFileSync, statSync, writeFileSync } = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const test = require('node:test');
const { choisir, telecharger, remplacer } = require('../maj.js');

const EXE = 'ShbTV-PC.exe';
const version = (tag, plus = {}, exe = {}) => ({
  tag_name: tag,
  draft: false,
  assets: [
    {
      name: 'ShbTV-PC.exe',
      state: 'uploaded',
      size: 3,
      digest: `sha256:${'a'.repeat(64)}`,
      browser_download_url: `https://github.com/ImraneSAHAB/ShbTV/releases/download/${tag}/ShbTV-PC.exe`,
      ...exe,
    },
  ],
  ...plus,
});
const dossier = () => mkdtempSync(path.join(os.tmpdir(), 'shbtv-maj-'));

test('prend la version la plus récente, quel que soit l’ordre', () => {
  const v = choisir([version('v0.9.0'), version('v0.10.0'), version('v0.2.0')], '0.2.0', EXE);
  assert.equal(v.version, '0.10.0');
});

test('ignore la version actuelle, les brouillons, les fichiers absents ou sans empreinte', () => {
  const liste = [
    version('v0.2.0'),
    version('v0.3.0', { draft: true }),
    version('v0.3.1', { prerelease: true }),
    version('v0.4.0', { assets: [] }),
    version('v0.5.0', {}, { digest: null }),
    version('v0.6.0', {}, { browser_download_url: 'https://exemple.fr/ShbTV-PC.exe' }),
  ];
  assert.equal(choisir(liste, '0.2.0', EXE), null);
});

test('prend le fichier du système dans une version qui les contient tous', () => {
  const v = version('v0.3.0');
  const [exe] = v.assets;
  for (const name of ['ShbTV.apk', 'ShbTV.deb', 'ShbTV.AppImage'])
    v.assets.push({ ...exe, name, browser_download_url: exe.browser_download_url.replace(EXE, name) });
  for (const { name, browser_download_url: adresse } of v.assets) assert.equal(choisir([v], '0.2.0', name).adresse, adresse);
  assert.equal(choisir([v], '0.2.0', 'ShbTV.dmg'), null);
});

test('garde le fichier si son empreinte est bonne, le supprime sinon', async () => {
  const d = dossier();
  const fetch = async () => new Response('exe');
  const v = {
    version: '0.3.0',
    fichier: 'ShbTV.AppImage',
    adresse: 'https://github.com/x',
    taille: 3,
    empreinte: createHash('sha256').update('exe').digest('hex'),
  };
  let fini = 0;
  const exe = await telecharger(fetch, v, d, (n) => (fini = n));
  assert.equal(readFileSync(exe, 'utf8'), 'exe');
  assert.equal(fini, 1);
  if (process.platform !== 'win32') assert.equal(statSync(exe).mode & 0o777, 0o755);
  await assert.rejects(
    telecharger(fetch, { ...v, empreinte: 'b'.repeat(64) }, d, () => {}),
    /abîmé/,
  );
  assert.equal(existsSync(exe), false);
});

test('met la nouvelle version à la place de l’ancienne', async () => {
  const d = dossier();
  const [neuf, vieux] = [path.join(d, 'neuf.exe'), path.join(d, 'ShbTV-PC.exe')];
  writeFileSync(neuf, 'neuf');
  writeFileSync(vieux, 'vieux');
  await remplacer(neuf, vieux);
  assert.equal(readFileSync(vieux, 'utf8'), 'neuf');
  assert.equal(readFileSync(neuf, 'utf8'), 'neuf');
});
