// Assemble l'atelier bureautique dans les ressources de l'appli (dossier ignoré par git, refait à chaque compilation).
import { build } from 'esbuild';
import fs from 'node:fs';

const sortie = process.argv[2] || '../app/src/main/assets/atelier';
fs.rmSync(sortie, { recursive: true, force: true });

// Modules jamais utilisés dans All Blue : macros, automatisation, collaboration en ligne, 3D, assistants, autres langues.
const INUTILES = [
  /ooxml-core\/dist\/automation\//, /ooxml-core\/dist\/vba\//, /\/three\//, /\/yjs\//, /\/y-(webrtc|websocket|protocols)\//,
  /\/simple-peer\//, /locale[s-].*(-|\/)(de|es|ja|ko|zh-CN)(-[A-Z0-9]+)?\.m?js$/, /\/ai-panel-/, /\/pdfjs-dist\//
];
let francise = 0;
const allegement = {
  name: 'allegement',
  setup(b) {
    b.onResolve({ filter: /.*/ }, async a => {
      if (a.pluginData === 'vu' || a.kind === 'entry-point') return;
      const r = await b.resolve(a.path, { kind: a.kind, importer: a.importer, resolveDir: a.resolveDir, pluginData: 'vu' });
      if (!r.errors.length && INUTILES.some(x => x.test(r.path.replaceAll('\\', '/')))) return { path: 'vide', namespace: 'vide' };
      return r;
    });
    // Excel : saisie et affichage français (voir src/francais.js). Échec volontaire si la bibliothèque change.
    b.onLoad({ filter: /ooxml-core[\\/]dist[\\/]xlsx[\\/]chunks[\\/].*\.mjs$/ }, a => {
      let c = fs.readFileSync(a.path, 'utf8');
      c = c.replace(/function parseCellInput\((\w+), options = \{\}\) \{/, (t, x) => { francise++; return `${t}\n  if (globalThis.__fr) ${x} = globalThis.__fr.entree(${x});`; });
      c = c.replace(/function formatValue\(value, format, options = \{\}\) \{/, t => { francise++; return `${t}\n  if (globalThis.__fr && !options.locale) options = { ...options, locale: globalThis.__fr.nombres(numberFormatLocale) };\n  if (globalThis.__fr && typeof value === "boolean") return { text: value ? "VRAI" : "FAUX" };`; });
      return { contents: c, loader: 'js' };
    });
    b.onLoad({ filter: /.*/, namespace: 'vide' }, () => ({ contents: 'module.exports = {};', loader: 'js' }));
  }
};

const r = await build({
  entryPoints: ['src/prothese.js', 'src/word.js', 'src/excel.js', 'src/powerpoint.js', 'src/diapos.js'],
  bundle: true, splitting: true, format: 'esm', minify: true, outdir: sortie,
  chunkNames: 'm/[hash]', target: 'chrome100', legalComments: 'none', logLevel: 'error', metafile: true,
  external: ['pdfjs-dist', 'pdfjs-dist/*'], plugins: [allegement],
  define: { 'process.env.NODE_ENV': '"production"' }
});
if (francise !== 2) throw new Error('Excel français : repères introuvables dans ooxml-core (' + francise + '/2)');
fs.copyFileSync('src/index.html', sortie + '/index.html');
fs.copyFileSync('src/style.css', sortie + '/style.css');
fs.copyFileSync('LICENCES.txt', sortie + '/LICENCES.txt');

// Polices : celles de l'appli et les polices libres (SIL OFL) citées dans commun.js
fs.mkdirSync(sortie + '/polices');
const internes = '../app/src/main/assets/fonts/';
for (const f of fs.readdirSync(internes)) if (f.endsWith('.woff')) fs.copyFileSync(internes + f, `${sortie}/polices/${f}`);
for (const nom of Object.keys(JSON.parse(fs.readFileSync('package.json')).dependencies).filter(d => d.startsWith('@fontsource/')).map(d => d.slice(12)))
  for (const s of ['400-normal', '700-normal', '400-italic', '700-italic']) {
    const f = `node_modules/@fontsource/${nom}/files/${nom}-latin-${s}.woff`;
    if (fs.existsSync(f)) fs.copyFileSync(f, `${sortie}/polices/${nom}-latin-${s}.woff`);
  }
const total = Object.values(r.metafile.outputs).reduce((s, o) => s + o.bytes, 0);
console.log(`Atelier assemblé : ${Object.keys(r.metafile.outputs).length} fichiers, ${(total / 1048576).toFixed(1)} Mo`);
