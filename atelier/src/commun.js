// Outils partagés par les trois ateliers : paramètres, pont avec Android, polices, barre rapide, enregistrement.
import JSZip from 'jszip';

const q = new URLSearchParams(location.search);
export const P = { lecture: q.get('lecture') === '1', nuit: q.get('nuit') === '1', nom: q.get('nom') || 'Document', page: +(q.get('page') || 0), accent: '#' + (q.get('accent') || '2f6fe0') };
const accent = P.accent;
document.documentElement.style.setProperty('--accent', accent);
document.documentElement.classList.toggle('nuit', P.nuit);
for (const [k, v] of Object.entries({ '--office-accent': accent, '--office-primary': accent })) document.documentElement.style.setProperty(k, v);
document.documentElement.dataset.officeTheme = P.nuit ? 'dark' : 'light';

export const $ = (s, r = document) => r.querySelector(s);
export const cadre = $('#cadre');
export const pont = window.AllBlue || { charge: s => console.log('charge', s), modifie: b => console.log('modifie', b), erreur: s => console.log('erreur', s), page: () => {}, debut: () => {}, morceau: () => {}, fin: () => {}, quitter: () => {} };

export async function octets() {
  const r = await fetch('doc');
  if (!r.ok) throw new Error('Fichier illisible');
  return new Uint8Array(await r.arrayBuffer());
}

/** Envoie un fichier à Android, par morceaux (le pont ne transporte que du texte). */
export async function envoyer(donnees, usage, nom) {
  const u = donnees instanceof Blob ? new Uint8Array(await donnees.arrayBuffer()) : donnees instanceof Uint8Array ? donnees : new Uint8Array(donnees);
  if (!u.length) throw new Error('Fichier vide');
  const pas = 3 * 131072;
  pont.debut(usage, nom || '');
  for (let i = 0; i < u.length; i += pas) {
    let s = '';
    const m = u.subarray(i, i + pas);
    for (let k = 0; k < m.length; k += 8192) s += String.fromCharCode.apply(null, m.subarray(k, k + 8192));
    pont.morceau(btoa(s));
  }
  pont.fin(u.length);
}

// Les éditeurs « téléchargent » certains fichiers (export, image…) : on les remet à Android.
const blobs = new Map();
const creer = URL.createObjectURL.bind(URL);
URL.createObjectURL = b => { const u = creer(b); if (b instanceof Blob) { blobs.set(u, b); if (blobs.size > 60) blobs.delete(blobs.keys().next().value); } return u; };
const clic = HTMLAnchorElement.prototype.click;
export const capture = { suivant: null };
HTMLAnchorElement.prototype.click = function () {
  if (!this.hasAttribute('download') || !blobs.has(this.href)) return clic.call(this);
  const b = blobs.get(this.href);
  if (capture.suivant) { const f = capture.suivant; capture.suivant = null; f(b); } else envoyer(b, 'export', this.download);
};

// ---------- Polices ----------
// Polices libres aux mêmes dimensions que celles d'Office (ou les plus proches), pour que le texte garde sa place.
const B = ['r', 'b', 'i', 'bi'];
const interne = n => B.map(s => `polices/ab-${n}-${s}.woff`);
const libre = (n, ital = true) => [`${n}-latin-400-normal`, `${n}-latin-700-normal`, ital && `${n}-latin-400-italic`, ital && `${n}-latin-700-italic`].map(f => f && `polices/${f}.woff`);
const mono = ['polices/ab-mono-r.woff', 'polices/ab-mono-b.woff'];
const POLICES = {
  'Calibri': interne('carlito'), 'Calibri Light': interne('carlito'), 'Carlito': interne('carlito'), 'Aptos': interne('carlito'), 'Aptos Display': interne('carlito'), 'Candara': interne('carlito'), 'Corbel': interne('carlito'),
  'Cambria': interne('caladea'), 'Caladea': interne('caladea'), 'Constantia': interne('caladea'),
  'Arial': interne('sans'), 'Helvetica': interne('sans'), 'Helvetica Neue': interne('sans'), 'Liberation Sans': interne('sans'), 'Arial MT': interne('sans'),
  'Times New Roman': interne('serif'), 'Times': interne('serif'), 'Liberation Serif': interne('serif'), 'Book Antiqua': interne('serif'), 'Palatino Linotype': interne('serif'),
  'Courier New': mono, 'Consolas': mono, 'Liberation Mono': mono,
  'Georgia': libre('gelasio'), 'Garamond': libre('eb-garamond'), 'EB Garamond': libre('eb-garamond'),
  'Segoe UI': libre('open-sans'), 'Segoe UI Light': libre('open-sans'), 'Segoe UI Semibold': libre('open-sans'), 'Verdana': libre('open-sans'), 'Tahoma': libre('open-sans'), 'Open Sans': libre('open-sans'),
  'Trebuchet MS': libre('fira-sans'), 'Fira Sans': libre('fira-sans'), 'Gill Sans MT': libre('lato'), 'Lato': libre('lato'),
  'Franklin Gothic Book': libre('libre-franklin'), 'Franklin Gothic Medium': libre('libre-franklin'), 'Libre Franklin': libre('libre-franklin'),
  'Century Gothic': ['polices/questrial-latin-400-normal.woff'], 'Questrial': ['polices/questrial-latin-400-normal.woff'], 'Tw Cen MT': libre('quicksand', false),
  'Impact': ['polices/anton-latin-400-normal.woff'], 'Anton': ['polices/anton-latin-400-normal.woff'], 'Bebas Neue': ['polices/bebas-neue-latin-400-normal.woff'],
  'Comic Sans MS': libre('comic-neue'), 'Montserrat': libre('montserrat'), 'Poppins': libre('poppins'), 'Raleway': libre('raleway'), 'Oswald': libre('oswald', false),
  'Playfair Display': libre('playfair-display'), 'Inter': libre('inter'), 'Nunito': libre('nunito'), 'Merriweather': libre('merriweather'), 'Source Sans Pro': libre('source-sans-3'), 'Source Sans 3': libre('source-sans-3'), 'Quicksand': libre('quicksand', false), 'DM Sans': libre('dm-sans')
};
const BASE = ['Calibri', 'Cambria', 'Arial', 'Times New Roman'];

/** Charge les polices citées dans le document avant de le mettre en page. */
export async function polices(donnees, base = BASE) {
  const noms = new Set(base);
  try {
    if (donnees[0] === 0x50 && donnees[1] === 0x4b) {
      const zip = await JSZip.loadAsync(donnees);
      const parts = Object.keys(zip.files).filter(n => /\.xml$/.test(n) && /(theme|styles|fontTable|document|slides\/slide\d|slideMasters\/slideMaster\d)/.test(n)).slice(0, 160);
      const connus = new Map(Object.keys(POLICES).map(k => [k.toLowerCase(), k]));
      await Promise.all(parts.map(async n => {
        const t = await zip.file(n).async('string');
        for (const m of t.matchAll(/(?:typeface|w:ascii|w:hAnsi|w:name|<name val)="([^"+]{2,40})"/g)) { const k = connus.get(m[1].toLowerCase()); if (k) noms.add(k); }
      }));
    }
  } catch { /* les polices de base suffisent */ }
  const fichiers = new Map();
  const lire = f => { if (!fichiers.has(f)) fichiers.set(f, fetch(f).then(r => r.ok ? r.arrayBuffer() : Promise.reject(f))); return fichiers.get(f); };
  const liste = [];
  await Promise.all([...noms].flatMap(famille => POLICES[famille].map(async (f, i) => {
    if (!f) return;
    try { liste.push({ family: famille, data: await lire(f), bold: i % 2 === 1, italic: i > 1 }); } catch { /* absente : police voisine */ }
  })));
  await Promise.all(liste.map(async p => {
    const face = new FontFace(p.family, p.data.slice(0), { weight: p.bold ? '700' : '400', style: p.italic ? 'italic' : 'normal' });
    try { document.fonts.add(await face.load()); } catch { /* ignorée */ }
  }));
  return liste;
}

// ---------- Barre rapide ----------
const nuancier = $('#nuancier'), barre = $('#barre');
const COULEURS = ['#000000', '#5f6878', '#c00000', '#e53935', '#f57c00', '#f9a825', '#2e7d32', '#00897b', '#1565c0', '#0b2a6f', '#6a1b9a', '#ad1457', '#6d4c41', '#ffffff', '#fff176', '#a5d6a7', '#90caf9', '#f8bbd0', '#d9d9d9'];

/** Affiche le nuancier et appelle [choix] avec la couleur (ou null pour « aucune »). */
export function choisirCouleur(choix) {
  if (!nuancier.hidden && nuancier._c === choix) { nuancier.hidden = true; return; }
  nuancier._c = choix;
  nuancier.replaceChildren(...[null, ...COULEURS].map(c => {
    const b = document.createElement('button');
    b.setAttribute('aria-label', c || 'Aucune couleur');
    if (c) b.style.background = c; else b.className = 'vide';
    b.onpointerdown = e => e.preventDefault();
    b.onclick = () => { nuancier.hidden = true; choix(c); };
    return b;
  }));
  nuancier.hidden = false;
}

const NS = 'http://www.w3.org/2000/svg';
function dessiner(icone) {
  const s = document.createElementNS(NS, 'svg');
  for (const [k, v] of Object.entries({ viewBox: '0 0 24 24', fill: 'none', stroke: 'currentColor', 'stroke-width': 1.9, 'stroke-linecap': 'round', 'stroke-linejoin': 'round', 'aria-hidden': 'true' })) s.setAttribute(k, v);
  for (const [t, a] of icone) { const e = document.createElementNS(NS, t); for (const [k, v] of Object.entries(a)) if (k !== 'key') e.setAttribute(k, v); s.append(e); }
  return s;
}

/** Éléments : '|' pour un trait, ou { icone, nom, texte, faire, etat, classe }. */
export function installerBarre(elements) {
  const suivis = [];
  barre.replaceChildren(...elements.map(e => {
    if (e === '|') return document.createElement('i');
    const b = document.createElement('button');
    b.type = 'button'; b.title = e.nom; b.setAttribute('aria-label', e.nom);
    if (e.icone) b.append(dessiner(e.icone));
    if (e.texte) b.append(e.texte);
    if (e.classe) b.className = e.classe;
    // garde le curseur dans le document et le clavier ouvert
    b.onpointerdown = v => v.preventDefault();
    b.onmousedown = v => v.preventDefault();
    b.onclick = () => { if (!e.couleur) nuancier.hidden = true; e.faire(b); setTimeout(suivre, 60); };
    if (e.etat) suivis.push([b, e.etat]);
    return b;
  }));
  const suivre = () => suivis.forEach(([b, f]) => { let v = false; try { v = !!f(); } catch { /* ignoré */ } b.classList.toggle('actif', v); });
  setInterval(() => { if (!barre.hidden && !document.hidden) suivre(); }, 400);
}
export const montrerBarre = v => { barre.hidden = !v; if (!v) nuancier.hidden = true; };

export function styler(racine, css) {
  const s = document.createElement('style'); s.textContent = css; racine.append(s);
}

/** Zoom à deux doigts pour les vues qui n'en ont pas. */
export function pincer(zone, lire, ecrire, min, max) {
  let d0 = 0, z0 = 100, attente = 0;
  const ecart = t => Math.hypot(t[0].clientX - t[1].clientX, t[0].clientY - t[1].clientY);
  zone.addEventListener('touchstart', e => { if (e.touches.length === 2) { d0 = ecart(e.touches); z0 = lire(); } }, { passive: true, capture: true });
  zone.addEventListener('touchmove', e => {
    if (e.touches.length !== 2 || !d0) return;
    e.preventDefault(); e.stopPropagation();
    const z = Math.round(Math.min(max, Math.max(min, z0 * ecart(e.touches) / d0)));
    cancelAnimationFrame(attente); attente = requestAnimationFrame(() => ecrire(z));
  }, { passive: false, capture: true });
  zone.addEventListener('touchend', e => { if (e.touches.length < 2) d0 = 0; }, { passive: true, capture: true });
}

/** Exécute une commande d'Android et lui rend toujours une réponse claire. */
export function exposer(atelier) {
  window.atelier = Object.fromEntries(Object.entries(atelier).map(([k, f]) => [k, (...a) => {
    try { const r = f(...a); if (r?.catch) r.catch(e => { console.log(e); pont.erreur('!' + (e?.message || e)); }); return typeof r === 'object' ? null : r; }
    catch (e) { console.log(e); pont.erreur('!' + (e?.message || e)); return null; }
  }]));
}
