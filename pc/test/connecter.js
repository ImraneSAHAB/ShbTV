'use strict';
const { setTimeout: attendre } = require('node:timers/promises');
const { chromium } = require('playwright-core');

/** Attend que l'appli lancée avec --remote-debugging-port soit ouverte, et rend sa page d'accueil affichée. */
module.exports = async function connecter(port) {
  for (let essai = 0; essai < 300; essai++) {
    try {
      const chrome = await chromium.connectOverCDP(`http://127.0.0.1:${port}`);
      const page = chrome.contexts()[0].pages()[0] ?? (await chrome.contexts()[0].waitForEvent('page'));
      await page.waitForSelector('#accueil h1');
      return { chrome, page };
    } catch {
      await attendre(200);
    }
  }
  throw new Error("L'appli ne s'est pas ouverte en une minute");
};
