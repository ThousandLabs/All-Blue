import { createPptxViewer } from 'pptx-vanilla-viewer';
import * as fr from 'pptx-vanilla-viewer/i18n/fr';
import { P, cadre, pont, octets, envoyer, polices, styler, capture, exposer } from './commun.js';

let donnees = await octets();
if (donnees[0] !== 0x50) donnees = await (await import('./ancien.js')).moderniser(donnees);
const fonts = await polices(donnees, ['Calibri', 'Arial']);
let charge = false;
const v = createPptxViewer(cadre, {
  source: donnees, editable: !P.lecture, initialSlide: P.page, fonts, googleFonts: false, autosave: false, allowExternalContent: false,
  locale: 'fr', messages: { fr: fr.default || Object.values(fr)[0] },
  onLoad: d => { if (charge) return; charge = true; pont.charge(JSON.stringify({ pages: d?.slideCount || v.getSlides().length })); if (P.page) v.goToSlide(P.page); },
  onDirtyChange: d => pont.modifie(!!d),
  onSlideChange: i => pont.page((typeof i === 'number' ? i : i?.index ?? 0) + 1, v.getSlides().length),
  onError: x => { console.log('ppt', x?.message || x); if (!charge) pont.erreur(String(x?.message || x)); }
});
styler(document.head, `.pptxv-mobile-toolbar, .pptxv-compat-toasts, .pptxv-compat-display { display: none !important; }`);

exposer({
  async enregistrer() { document.activeElement?.blur?.(); await new Promise(z => setTimeout(z, 120)); await envoyer(await v.save(), 'enregistrer'); },
  enregistre() { v.markClean?.(); pont.modifie(false); },
  async pdf() {
    const b = await new Promise((ok, ko) => { capture.suivant = ok; Promise.resolve(v.exportPdf()).catch(ko); setTimeout(() => ko(new Error('Export trop long')), 180000); });
    await envoyer(b, 'pdf');
  },
  modifier: x => v.setEditable(x),
  annuler: () => v.undo(), retablir: () => v.redo(),
  aller: n => v.goToSlide(n - 1),
  courante: () => v.getCurrentSlide?.() ?? 0
});
