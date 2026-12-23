// Anciens .ppt : convertis en .pptx dans la mémoire du téléphone avant d'être affichés.
import { PptxHandler } from 'ooxml-core/pptx';
export async function moderniser(donnees) {
  if (donnees[0] === 0x50 && donnees[1] === 0x4b) return donnees;
  const h = new PptxHandler();
  const d = await h.load(donnees.buffer.slice(donnees.byteOffset, donnees.byteOffset + donnees.byteLength));
  const s = await h.save(d.slides);
  return s instanceof Uint8Array ? s : new Uint8Array(s);
}
