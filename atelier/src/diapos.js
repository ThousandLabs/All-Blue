// Lecture des PowerPoint : toutes les diapos à la suite, zoom, recherche et présentation plein écran.
import { PptxViewer, RECOMMENDED_ZIP_LIMITS } from '@aiden0z/pptx-renderer';
import { P, cadre, pont, octets, polices, exposer } from './commun.js';

document.getElementById('vue').content = 'width=device-width,initial-scale=1,minimum-scale=1,maximum-scale=6';
cadre.className = 'diapos';
let donnees = await octets();
if (donnees[0] !== 0x50) donnees = await (await import('./ancien.js')).moderniser(donnees);
await polices(donnees, ['Calibri', 'Arial']);
const cache = document.createElement('div');
cache.style.cssText = 'position:absolute;left:-99999px;width:960px;height:10px;overflow:hidden';
cache.id = 'reserve';
document.body.append(cache);
const v = await PptxViewer.open(donnees, cache, {
  zipLimits: { ...RECOMMENDED_ZIP_LIMITS, maxEntryUncompressedBytes: 96 << 20, maxTotalUncompressedBytes: 400 << 20, maxMediaBytes: 320 << 20 },
  renderMode: 'slide', lazySlides: true, lazyMedia: true, pdfjs: false, externalMedia: 'block'
});
const L = v.slideWidth || v.presentationData?.width || 960, H = v.slideHeight || v.presentationData?.height || 540;
const N = v.slideCount;

/** Dessine la diapo [i] à sa taille d'origine puis l'ajuste au cadre : rien ne se décale. */
function dessiner(i, dans) {
  const t = document.createElement('div');
  t.className = 'toile'; t.style.width = L + 'px'; t.style.height = H + 'px';
  t.style.transform = `scale(${dans.clientWidth / L})`;
  dans.append(t);
  const h = v.renderSlideToContainer(i, t, 1);
  return { t, fin() { try { h?.dispose?.(); } catch { /* déjà libérée */ } t.remove(); } };
}

const pile = document.createElement('div'); pile.className = 'pile'; cadre.append(pile);
const cartes = [], vues = new Map();
for (let i = 0; i < N; i++) {
  const d = document.createElement('div'); d.className = 'diapo'; d.style.aspectRatio = `${L} / ${H}`; d.dataset.i = i;
  const l = document.createElement('div'); l.className = 'legende'; l.textContent = `Diapo ${i + 1}`;
  pile.append(d, l); cartes.push(d);
}
const montrer = i => { if (!vues.has(i) && cartes[i]) try { vues.set(i, dessiner(i, cartes[i])); } catch (e) { console.log('diapo', i, e.message); } };
const guet = new IntersectionObserver(l => l.forEach(e => {
  const i = +e.target.dataset.i;
  if (e.isIntersecting) montrer(i); else if (vues.has(i) && vues.size > 8 && !impression) { vues.get(i).fin(); vues.delete(i); }
}), { root: cadre, rootMargin: '900px 0px' });
cartes.forEach(c => guet.observe(c));
new ResizeObserver(() => vues.forEach((x, i) => { x.t.style.transform = `scale(${cartes[i].clientWidth / L})`; })).observe(pile);

let courante = 0, impression = false;
cadre.addEventListener('scroll', () => {
  const y = cadre.scrollTop + cadre.clientHeight * 0.4;
  let i = cartes.findIndex(c => c.offsetTop + c.offsetHeight + 30 > y); if (i < 0) i = N - 1;
  if (i !== courante) { courante = i; pont.page(i + 1, N); }
}, { passive: true });
const aller = (i, doux) => cartes[i]?.scrollIntoView({ block: 'start', behavior: doux ? 'smooth' : 'instant' });

// ---------- Présentation ----------
let scene = null, vue = null, minuterie = 0;
function placer(i, sens) {
  courante = Math.max(0, Math.min(N - 1, i));
  const e = Math.min(innerWidth / L, innerHeight / H);
  const p = document.createElement('div'); p.className = 'page';
  p.style.cssText = `width:${L * e}px;height:${H * e}px;left:${(innerWidth - L * e) / 2}px;top:${(innerHeight - H * e) / 2}px;opacity:0`;
  scene.prepend(p);
  const n = dessiner(courante, p), ancienne = vue;
  vue = { p, n };
  requestAnimationFrame(() => requestAnimationFrame(() => { p.style.opacity = 1; }));
  if (ancienne) setTimeout(() => { ancienne.n.fin(); ancienne.p.remove(); }, sens ? 230 : 0);
  if (ancienne) scene.insertBefore(p, ancienne.p.nextSibling);
  scene.querySelector('.compte').textContent = `${courante + 1} / ${N}`;
  pont.page(courante + 1, N);
  reveiller();
}
const reveiller = () => { scene.classList.remove('sobre'); clearTimeout(minuterie); minuterie = setTimeout(() => scene?.classList.add('sobre'), 2200); };
function presenter(oui) {
  if (!oui) { if (scene) { vue?.n.fin(); scene.remove(); scene = vue = null; aller(courante); } return; }
  if (scene) return;
  scene = document.createElement('div'); scene.id = 'scene';
  scene.innerHTML = '<div class="infos"><span class="compte"></span><button type="button">Quitter</button></div>';
  scene.querySelector('button').onclick = e => { e.stopPropagation(); pont.quitter(); };
  let x0 = 0, y0 = 0;
  scene.onpointerdown = e => { x0 = e.clientX; y0 = e.clientY; };
  scene.onpointerup = e => {
    if (e.target.closest('button')) return;
    const dx = e.clientX - x0, dy = e.clientY - y0;
    if (Math.abs(dx) > 40 && Math.abs(dx) > Math.abs(dy)) { const j = courante + (dx < 0 ? 1 : -1); if (j >= 0 && j < N) placer(j, 1); return; }
    if (Math.hypot(dx, dy) > 14) return;
    const t = e.clientX / innerWidth;
    if (t > 0.65 && courante < N - 1) placer(courante + 1, 1); else if (t < 0.35 && courante > 0) placer(courante - 1, 1); else reveiller();
  };
  document.body.append(scene); placer(courante);
}
addEventListener('resize', () => { if (scene) placer(courante); });

// ---------- Recherche ----------
let trouves = [], rang = -1, mot = '';
function chercher(q, pas) {
  if (q !== mot) { mot = q; rang = -1; const vu = new Set(); trouves = q.length > 1 ? v.searchText(q).map(x => x.slideIndex).filter(i => !vu.has(i) && vu.add(i)) : []; }
  cartes.forEach(c => c.classList.remove('trouve'));
  if (!trouves.length) return q.length > 1 ? '0' : '';
  rang = (rang + pas + trouves.length) % trouves.length;
  cartes[trouves[rang]].classList.add('trouve'); aller(trouves[rang], true);
  return `${rang + 1}/${trouves.length}`;
}

exposer({
  presenter, chercher, aller: n => aller(n - 1),
  courante: () => courante,
  /** Prépare toutes les diapos pour l'impression ou le PDF. */
  imprimer() { impression = true; pile.style.width = L + 'px'; for (let i = 0; i < N; i++) montrer(i); vues.forEach(x => { x.t.style.transform = 'none'; }); return `${L}x${H}`; },
  finImpression() { impression = false; pile.style.width = ''; vues.forEach((x, i) => { x.t.style.transform = `scale(${cartes[i].clientWidth / L})`; }); }
});
if (P.page) aller(P.page);
montrer(P.page); montrer(P.page + 1);
// n'annonce le document que lorsque la première diapo est dessinée
await new Promise(z => { requestAnimationFrame(() => requestAnimationFrame(() => setTimeout(z, 30))); setTimeout(z, 1500); });
pont.charge(JSON.stringify({ pages: N }));
pont.page(P.page + 1, N);
