// Excel « à la française » : nombres (1 500,25), dates (25/12/2026) et formules (=SOMME(A1:A5), =SI(A1>0;1;2)).
const FONCTIONS = Object.fromEntries(`SOMME SUM|MOYENNE AVERAGE|NB COUNT|NBVAL COUNTA|NB.VIDE COUNTBLANK|NB.SI COUNTIF|NB.SI.ENS COUNTIFS|SOMME.SI SUMIF|SOMME.SI.ENS SUMIFS|MOYENNE.SI AVERAGEIF|MOYENNE.SI.ENS AVERAGEIFS|SI IF|SIERREUR IFERROR|SI.NON.DISP IFNA|SI.CONDITIONS IFS|SI.MULTIPLE SWITCH|ET AND|OU OR|NON NOT|OUX XOR|VRAI TRUE|FAUX FALSE|ARRONDI ROUND|ARRONDI.SUP ROUNDUP|ARRONDI.INF ROUNDDOWN|ARRONDI.AU.MULTIPLE MROUND|ENT INT|TRONQUE TRUNC|PLAFOND CEILING|PLANCHER FLOOR|RACINE SQRT|PUISSANCE POWER|PRODUIT PRODUCT|SOMMEPROD SUMPRODUCT|SOUS.TOTAL SUBTOTAL|AGREGAT AGGREGATE|ALEA RAND|ALEA.ENTRE.BORNES RANDBETWEEN|ALEA.BORNES RANDBETWEEN|SIGNE SIGN|FACT FACT|COMBIN COMBIN|RECHERCHEV VLOOKUP|RECHERCHEH HLOOKUP|RECHERCHEX XLOOKUP|RECHERCHE LOOKUP|EQUIV MATCH|EQUIVX XMATCH|DECALER OFFSET|LIGNE ROW|LIGNES ROWS|COLONNE COLUMN|COLONNES COLUMNS|INDIRECT INDIRECT|CHOISIR CHOOSE|ADRESSE ADDRESS|TRANSPOSE TRANSPOSE|FILTRE FILTER|TRIER SORT|TRIERPAR SORTBY|UNIQUE UNIQUE|AUJOURDHUI TODAY|MAINTENANT NOW|ANNEE YEAR|MOIS MONTH|JOUR DAY|HEURE HOUR|MINUTE MINUTE|SECONDE SECOND|TEMPS TIME|DATEVAL DATEVALUE|JOURSEM WEEKDAY|NO.SEMAINE WEEKNUM|NO.SEMAINE.ISO ISOWEEKNUM|FIN.MOIS EOMONTH|MOIS.DECALER EDATE|NB.JOURS.OUVRES NETWORKDAYS|SERIE.JOUR.OUVRE WORKDAY|JOURS DAYS|JOURS360 DAYS360|FRACTION.ANNEE YEARFRAC|CONCATENER CONCATENATE|CONCAT CONCAT|JOINDRE.TEXTE TEXTJOIN|GAUCHE LEFT|DROITE RIGHT|STXT MID|NBCAR LEN|MAJUSCULE UPPER|MINUSCULE LOWER|NOMPROPRE PROPER|SUPPRESPACE TRIM|EPURAGE CLEAN|SUBSTITUE SUBSTITUTE|REMPLACER REPLACE|CHERCHE SEARCH|TROUVE FIND|TEXTE TEXT|CNUM VALUE|CTXT FIXED|CAR CHAR|REPT REPT|EXACT EXACT|ESTVIDE ISBLANK|ESTERREUR ISERROR|ESTERR ISERR|ESTNA ISNA|ESTNUM ISNUMBER|ESTTEXTE ISTEXT|ESTLOGIQUE ISLOGICAL|MEDIANE MEDIAN|MODE MODE|ECARTYPE STDEV|ECARTYPE.STANDARD STDEV.S|ECARTYPE.PEARSON STDEV.P|ECARTYPEP STDEVP|VAR.P.N VAR.P|GRANDE.VALEUR LARGE|PETITE.VALEUR SMALL|RANG RANK|RANG.EGAL RANK.EQ|CENTILE PERCENTILE|QUARTILE QUARTILE|COEFFICIENT.CORRELATION CORREL|DROITEREG LINEST|PENTE SLOPE|ORDONNEE.ORIGINE INTERCEPT|PREVISION FORECAST|TENDANCE TREND|FREQUENCE FREQUENCY|VPM PMT|VA PV|VC FV|VAN NPV|TRI IRR|TAUX RATE|NPM NPER|INTPER IPMT|PRINCPER PPMT|AMORLIN SLN|SYD SYD|DB DB|DDB DDB|CUMUL.INTER CUMIPMT|CUMUL.PRINCPER CUMPRINC|LIEN_HYPERTEXTE HYPERLINK`
  .split('|').map(p => p.split(' ')));
const sansAccent = s => s.normalize('NFD').replace(/[\u0300-\u036f]/g, '').toUpperCase();

/** Traduit une formule écrite en français ; une formule en anglais ressort inchangée. */
export function formule(f) {
  const bouts = f.split(/("(?:[^"]|"")*"|'(?:[^']|'')*')/); // textes et noms de feuilles : intouchables
  const nu = bouts.filter((_, i) => i % 2 === 0).join(' ');
  let traduit = false;
  const noms = t => t.replace(/([A-Za-zÀ-ÿ_][A-Za-zÀ-ÿ0-9_.]*)(\s*\()/g, (tout, n, p) => {
    const en = FONCTIONS[sansAccent(n)]; if (!en) return tout; if (en !== n.toUpperCase()) traduit = true; return en + p;
  });
  const essai = bouts.map((t, i) => i % 2 ? t : noms(t));
  const francais = nu.includes(';') || traduit || !/\w\s*\(/.test(nu);
  if (!francais) return essai.join('');
  return essai.map((t, i) => i % 2 ? t : t.replace(/(\d),(\d)/g, '$1.$2').replace(/;/g, ',').replace(/\bVRAI\b(?!\()/gi, 'TRUE').replace(/\bFAUX\b(?!\()/gi, 'FALSE')).join('');
}

/** Ce que l'on tape dans une cellule, tel que le comprend un Excel français. */
export function entree(t) {
  if (!t || t[0] === "'") return t;
  if (t[0] === '=' && t.length > 1) return '=' + formule(t.slice(1));
  const s = t.trim().replace(/[\u00a0\u202f]/g, ' ');
  if (/^vrai$/i.test(s)) return 'TRUE';
  if (/^faux$/i.test(s)) return 'FALSE';
  const n = s.match(/^([-+]?)(\d{1,3}(?: \d{3})+|\d+)(?:,(\d+))?( ?%)?$/);
  if (n) { const e = n[2].replace(/ /g, ''); return n[1] + (n[2].includes(' ') ? e.replace(/\B(?=(\d{3})+$)/g, ',') : e) + (n[3] ? '.' + n[3] : '') + (n[4] ? '%' : ''); }
  const d = s.match(/^(\d{1,2})[/.-](\d{1,2})[/.-](\d{4}|\d{2})( .+)?$/);
  if (d && +d[1] <= 31 && +d[2] <= 12) return `${+d[2]}/${+d[1]}/${d[3]}${d[4] || ''}`;
  return t;
}

let regles;
globalThis.__fr = {
  entree,
  nombres(calculer) {
    if (!regles) { regles = { ...calculer('fr-FR') }; regles.group = '\u00a0'; }
    return regles;
  }
};
