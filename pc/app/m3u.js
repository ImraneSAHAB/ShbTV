'use strict';
/**
 * Lecture d'une playlist M3U : tri entre direct, films et séries.
 * Dans un worker : le texte peut peser des dizaines de Mo, et sa mémoire disparaît avec lui.
 */
const VID = /\.(mp4|mkv|avi|mov|webm|m4v|wmv|flv)$/i;
function m3u(txt) {
  const live = [],
    films = [],
    ser = new Map(),
    vu = {};
  let inf = null;
  const uni = (id) => (vu[id] ? id + '|' + ++vu[id] : ((vu[id] = 1), id));
  for (let l of txt.split(/\r?\n/)) {
    l = l.trim();
    if (!l) continue;
    if (l.startsWith('#EXTINF')) {
      const at = {};
      const reste = l.replace(/([\w-]+)="([^"]*)"/g, (_, k, v) => ((at[k.toLowerCase()] = v), ''));
      inf = {
        nom: reste.slice(reste.indexOf(',') + 1).trim() || at['tvg-name'] || 'Sans nom',
        cat: at['group-title'] || 'Autres',
        logo: at['tvg-logo'],
        tvg: at['tvg-id'],
      };
    } else if (l.startsWith('#EXTGRP:') && inf) inf.cat = l.slice(8).trim() || inf.cat;
    else if (l[0] != '#') {
      if (/^https?:\/\//i.test(l)) {
        const x = inf || {
          nom: decodeURIComponent(
            l
              .split('/')
              .pop()
              .replace(/%(?![\da-f]{2})/gi, ''),
          ),
          cat: 'Autres',
        };
        let ch = l;
        try {
          ch = new URL(l).pathname;
        } catch {}
        const m = /^(.*?)[\s._:-]*S(\d{1,2})[\s._-]*E(\d{1,4})(?!\d)[\s._:-]*(.*)$/i.exec(x.nom),
          enSerie = /\/series\//i.test(ch);
        if (enSerie || (m && (VID.test(ch) || /s[ée]rie/i.test(x.cat)))) {
          const nom = (m?.[1] || (m ? x.cat : x.nom)).trim(),
            id = 's:' + nom;
          let s = ser.get(id);
          if (!s) ser.set(id, (s = { id, nom, cat: x.cat, logo: x.logo, sais: [] }));
          const ns = m ? +m[2] : 1;
          let sa = s.sais.find((a) => a.n == ns);
          if (!sa) s.sais.push((sa = { n: ns, eps: [] }));
          const n = m ? +m[3] : sa.eps.length + 1;
          sa.eps.push({ id: uni(id + ':' + ns + 'x' + n), n, t: m?.[4] || 'Épisode ' + n, url: l });
        } else if (VID.test(ch) || /\/movie\//i.test(ch)) {
          const a = /^(.*?)[\s._-]*[([]?((?:19|20)\d\d)[)\]]?\s*$/.exec(x.nom),
            nom = a?.[1] ? a[1] : x.nom;
          films.push({ id: uni('f:' + x.nom), nom, an: a?.[1] ? +a[2] : undefined, cat: x.cat, logo: x.logo, url: l });
        } else live.push({ ...x, id: uni('u:' + (x.tvg || '') + '|' + x.nom), url: l });
      }
      inf = null;
    }
  }
  const series = [...ser.values()];
  for (const s of series) {
    s.sais.sort((a, b) => a.n - b.n);
    for (const a of s.sais) a.eps.sort((x, y) => x.n - y.n);
  }
  return { live, films, series };
}
onmessage = async ({ data }) => postMessage(m3u(await data.text()));
