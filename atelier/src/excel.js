import './francais.js';
import { mountEditor } from 'xlsx-vanilla-viewer';
import { exportXlsxPdf } from 'ooxml-core/xlsx/pdf-export';
import { Bold, Italic, Underline, AArrowUp, AArrowDown, Baseline, PaintBucket, Grid2x2, TextAlignStart, TextAlignCenter, TextAlignEnd, TableCellsMerge, WrapText, Percent, DecimalsArrowLeft, DecimalsArrowRight, Sigma, ArrowDownUp, LayoutGrid, Search, BetweenHorizontalStart, Trash2, ChartColumn, Banknote, Keyboard } from 'lucide';
import { P, cadre, pont, octets, envoyer, polices, installerBarre, montrerBarre, styler, pincer, exposer } from './commun.js';

const donnees = await octets();
const fonts = await polices(donnees, ['Calibri', 'Arial']);
let charge = false, ruban = false, classeur = null;
const e = mountEditor(cadre, {
  locale: 'fr', theme: P.nuit ? 'dark' : 'light', themeColors: { primary: P.accent }, readOnly: P.lecture, fileName: P.nom, fonts, googleFonts: false, showFormulaBar: true,
  onDirtyChange: d => pont.modifie(!!d),
  onLoad: d => { classeur = d.workbook; },
  onWorkbookChange: w => { classeur = w; },
  onWorkbookError: x => { if (!charge) pont.erreur(String(x?.message || x)); },
  onFileCommand: ev => { const c = ev.detail?.command || ev.detail; if (/save|open|new|share|print|export/i.test(String(c))) { ev.preventDefault(); pont.commande?.(String(c)); } }
});
const el = e.element, r = el.shadowRoot;
styler(r, `
  office-ui-title-bar, office-ui-ribbon-actions, .xve-statusbar, office-ui-status-bar { display: none !important; }
  :host(:not([data-ruban])) office-ui-ribbon { height: 0 !important; min-height: 0 !important; overflow: hidden !important; border: 0 !important; visibility: hidden; }
  :host(:not([data-ruban])) .ribbon-popover { position: fixed !important; inset: auto 8px 8px 8px !important; width: fit-content !important; max-width: calc(100vw - 16px) !important; max-height: 70% !important; margin: 0 !important; }
`);

const id = k => r.querySelector(`button[data-action="${k}"],button[data-command="${k}"]`) || [...r.querySelectorAll('button')].find(b => Object.values(b.dataset).includes(k) || b.id === k);
const agir = k => () => id(k)?.click();
const options = k => () => { const b = id(k); (b?.parentElement?.querySelector('.ribbon-caret') || b)?.click(); };
const presse = k => () => id(k)?.getAttribute('aria-pressed') === 'true';
const parNom = n => [...r.querySelectorAll('button')].find(b => b.getAttribute('aria-label') === n || b.title === n);
const basculer = v => { ruban = v ?? !ruban; el.toggleAttribute('data-ruban', ruban); window.dispatchEvent(new Event('resize')); };
const onglet = k => r.querySelector(`[role=tab][aria-controls="xve-panel-${k}"],[role=tab][data-tab="${k}"]`)?.click();

/** Ouvre la cellule choisie avec le clavier (comme un double appui). */
function saisir() {
  el.focusGrid?.();
  let a = document.activeElement; while (a?.shadowRoot?.activeElement) a = a.shadowRoot.activeElement;
  (a || el).dispatchEvent(new KeyboardEvent('keydown', { key: 'F2', code: 'F2', keyCode: 113, bubbles: true, composed: true, cancelable: true }));
}

installerBarre([
  { icone: LayoutGrid, nom: 'Tous les outils', texte: 'Tout', classe: 'tous', faire: () => basculer() },
  { icone: Keyboard, nom: 'Saisir dans la cellule', faire: saisir }, '|',
  { icone: Bold, nom: 'Gras', faire: agir('home.bold'), etat: presse('home.bold') },
  { icone: Italic, nom: 'Italique', faire: agir('home.italic'), etat: presse('home.italic') },
  { icone: Underline, nom: 'Souligné', faire: agir('home.underline'), etat: presse('home.underline') },
  { icone: AArrowDown, nom: 'Texte plus petit', faire: agir('home.shrink-font') },
  { icone: AArrowUp, nom: 'Texte plus grand', faire: agir('home.grow-font') }, '|',
  { icone: PaintBucket, nom: 'Couleur de fond', faire: options('home.fill-color') },
  { icone: Baseline, nom: 'Couleur du texte', faire: options('home.font-color') },
  { icone: Grid2x2, nom: 'Bordures', faire: options('home.borders') }, '|',
  { icone: TextAlignStart, nom: 'Aligner à gauche', faire: agir('home.align-left'), etat: presse('home.align-left') },
  { icone: TextAlignCenter, nom: 'Centrer', faire: agir('home.align-center'), etat: presse('home.align-center') },
  { icone: TextAlignEnd, nom: 'Aligner à droite', faire: agir('home.align-right'), etat: presse('home.align-right') },
  { icone: WrapText, nom: 'Retour à la ligne', faire: agir('home.wrap-text'), etat: presse('home.wrap-text') },
  { icone: TableCellsMerge, nom: 'Fusionner et centrer', faire: agir('home.merge-center') }, '|',
  { icone: Sigma, nom: 'Somme automatique', faire: agir('home.autosum') },
  { icone: Banknote, nom: 'Format monétaire', faire: options('home.accounting') },
  { icone: Percent, nom: 'Pourcentage', faire: agir('home.percent') },
  { icone: DecimalsArrowRight, nom: 'Ajouter une décimale', faire: agir('home.decimal-increase') },
  { icone: DecimalsArrowLeft, nom: 'Retirer une décimale', faire: agir('home.decimal-decrease') }, '|',
  { icone: BetweenHorizontalStart, nom: 'Insérer lignes ou colonnes', faire: options('cells.insert-split') },
  { icone: Trash2, nom: 'Supprimer lignes ou colonnes', faire: options('cells.delete-split') },
  { icone: ArrowDownUp, nom: 'Trier et filtrer', faire: () => parNom('Trier et filtrer')?.click() },
  { icone: ChartColumn, nom: 'Graphiques', faire: () => { basculer(true); onglet('insert'); } },
  { icone: Search, nom: 'Rechercher', faire: () => el.getToolbarProps().onOpenFindReplace?.() }
]);

pincer(cadre, () => e.getZoom(), z => e.setZoom(z), 40, 250);
const mode = edition => { e.setMode(edition ? 'edit' : 'view'); montrerBarre(edition); if (!edition) basculer(false); };

exposer({
  async enregistrer() { el.commitEdit?.(); await envoyer(await e.save(), 'enregistrer'); },
  enregistre() { e.markClean(); pont.modifie(false); },
  async pdf() { const p = await exportXlsxPdf(classeur || el.workbook, { fonts: fonts.map(f => ({ ...f, data: new Uint8Array(f.data) })) }); await envoyer(p.bytes || p, 'pdf'); },
  modifier: v => mode(v),
  annuler: () => e.undo(), retablir: () => e.redo(),
  chercher: () => el.getToolbarProps().onOpenFindReplace?.()
});

await e.load(donnees, P.nom);
charge = true;
mode(!P.lecture);
pont.charge('{}');

