import { mountEditor } from 'docx-vanilla-viewer';
import { Bold, Italic, Underline, Strikethrough, AArrowUp, AArrowDown, Baseline, Highlighter, List, ListOrdered, TextAlignStart, TextAlignCenter, TextAlignEnd, TextAlignJustify, IndentIncrease, IndentDecrease, Image, Table, Search, Heading1, Heading2, Pilcrow, RemoveFormatting, LayoutGrid, SeparatorHorizontal, Link } from 'lucide';
import { P, cadre, pont, octets, envoyer, polices, choisirCouleur, installerBarre, montrerBarre, styler, exposer } from './commun.js';

const donnees = await octets();
const fonts = await polices(donnees);
const e = mountEditor(cadre, {
  locale: 'fr', theme: P.nuit ? 'dark' : 'light', themeColors: { primary: P.accent }, readOnly: P.lecture, fileName: P.nom, fonts, showThumbnails: false,
  onDirtyChange: d => pont.modifie(!!d),
  onPageChange: () => pages(),
  onDocumentError: x => { console.log('doc', x?.message); if (!charge) pont.erreur(String(x?.message || x)); },
  onFileCommand: ev => { const c = ev.detail?.command || ev.detail; if (/save|open|new|share|print|export/i.test(String(c))) { ev.preventDefault(); pont.commande?.(String(c)); } }
});
let charge = false, ruban = false;
const el = e.element, r = el.shadowRoot;
const pages = () => { try { pont.page(e.getPage(), e.getPageCount()); } catch { /* pas encore prêt */ } };

styler(r, `
  office-ui-title-bar, office-ui-ribbon-actions, .dve-statusbar, office-ui-status-bar { display: none !important; }
  :host(:not([data-ruban])) office-ui-ribbon { height: 0 !important; min-height: 0 !important; overflow: hidden !important; border: 0 !important; visibility: hidden; }
`);

const parCle = l => [...r.querySelectorAll('button')].find(b => b.dataset.localearialabel === l || b.getAttribute('aria-label') === l);
const cmd = o => r.querySelector(`button[data-action='${JSON.stringify(o)}'],button[data-command='${JSON.stringify(o)}']`);
const agir = o => () => cmd(o)?.click();
const presse = o => () => cmd(o)?.getAttribute('aria-pressed') === 'true' || cmd(o)?.classList.contains('active');
const style = nom => () => [...r.querySelectorAll('.style-tile')].find(b => b.textContent.trim().endsWith(nom) || b.getAttribute('aria-label') === nom || b.title === nom)?.click();
const couleur = (nom, vide) => () => choisirCouleur(c => { const b = parCle(nom); if (!b) return; b.dataset.value = c || vide; b.click(); });
const F = k => ({ type: 'format', key: k });
const basculer = v => { ruban = v ?? !ruban; el.toggleAttribute('data-ruban', ruban); window.dispatchEvent(new Event('resize')); };

installerBarre([
  { icone: LayoutGrid, nom: 'Tous les outils', texte: 'Tout', classe: 'tous', faire: () => basculer() }, '|',
  { icone: Bold, nom: 'Gras', faire: agir(F('bold')), etat: presse(F('bold')) },
  { icone: Italic, nom: 'Italique', faire: agir(F('italic')), etat: presse(F('italic')) },
  { icone: Underline, nom: 'Souligné', faire: agir(F('underline')), etat: presse(F('underline')) },
  { icone: Strikethrough, nom: 'Barré', faire: agir(F('strike')), etat: presse(F('strike')) }, '|',
  { icone: AArrowDown, nom: 'Texte plus petit', faire: agir({ type: 'fontStep', direction: 'shrink' }) },
  { icone: AArrowUp, nom: 'Texte plus grand', faire: agir({ type: 'fontStep', direction: 'grow' }) },
  { icone: Baseline, nom: 'Couleur du texte', couleur: true, faire: couleur('Font color', '#000000') },
  { icone: Highlighter, nom: 'Surligner', couleur: true, faire: couleur('Highlight', 'none') }, '|',
  { icone: Heading1, nom: 'Titre 1', faire: style('Titre 1') },
  { icone: Heading2, nom: 'Titre 2', faire: style('Titre 2') },
  { icone: Pilcrow, nom: 'Texte normal', faire: style('Normal') }, '|',
  { icone: List, nom: 'Liste à puces', faire: agir({ type: 'list', key: 'bullet' }), etat: presse({ type: 'list', key: 'bullet' }) },
  { icone: ListOrdered, nom: 'Liste numérotée', faire: agir({ type: 'list', key: 'number' }), etat: presse({ type: 'list', key: 'number' }) },
  { icone: IndentDecrease, nom: 'Diminuer le retrait', faire: agir({ type: 'paragraph', key: 'indent', value: 'decrease' }) },
  { icone: IndentIncrease, nom: 'Augmenter le retrait', faire: agir({ type: 'paragraph', key: 'indent', value: 'increase' }) }, '|',
  ...[['left', TextAlignStart, 'Aligner à gauche'], ['center', TextAlignCenter, 'Centrer'], ['right', TextAlignEnd, 'Aligner à droite'], ['justify', TextAlignJustify, 'Justifier']]
    .map(([v, icone, nom]) => ({ icone, nom, faire: agir({ type: 'align', value: v }), etat: presse({ type: 'align', value: v }) })), '|',
  { icone: Image, nom: 'Insérer une image', faire: () => el.getToolbarProps().openImagePicker?.() || (parCle('Pictures') || parCle('Insert picture'))?.click() },
  { icone: Table, nom: 'Insérer un tableau', faire: () => { basculer(true); onglet('insert'); } },
  { icone: Link, nom: 'Insérer un lien', faire: () => el.getToolbarProps().openHyperlinkDialog?.() },
  { icone: SeparatorHorizontal, nom: 'Saut de page', faire: () => (parCle('Page break') || parCle('Page Break'))?.click() },
  { icone: Search, nom: 'Rechercher et remplacer', faire: agir({ type: 'search' }) },
  { icone: RemoveFormatting, nom: 'Effacer la mise en forme', faire: agir({ type: 'clear' }) }
]);
const onglet = id => r.querySelector(`[role=tab][aria-controls="dve-panel-${id}"],[role=tab][data-tab="${id}"]`)?.click();

const mode = edition => {
  e.setMode(edition ? 'edit' : 'view');
  montrerBarre(edition);
  if (!edition) { basculer(false); e.setZoom(ajuste); } else if (e.getZoom() < 75) e.setZoom(78);
};
let ajuste = 45;

exposer({
  async enregistrer() { const b = await e.save(); await envoyer(b, 'enregistrer'); },
  enregistre() { e.markClean(); pont.modifie(false); },
  async pdf() { const p = await el.exportPdf(); await envoyer(p.bytes || p, 'pdf'); },
  modifier: v => mode(v),
  annuler: () => e.undo(), retablir: () => e.redo(),
  chercher: () => cmd({ type: 'search' })?.click(),
  aller: n => e.goToPage(n)
});

await e.load(donnees);
charge = true;
await new Promise(z => setTimeout(z, 50));
ajuste = e.getZoom();
mode(!P.lecture);
pont.charge(JSON.stringify({ pages: e.getPageCount() }));
setTimeout(pages, 400);

setTimeout(() => { const t = [cadre, el, ...r.children].map(x => x.tagName + '.' + x.className + ' ' + Math.round(x.getBoundingClientRect().width) + 'x' + Math.round(x.getBoundingClientRect().height) + ' ' + getComputedStyle(x).display); console.log('mesures', innerWidth, innerHeight, t.join(' | ')); }, 1500);
