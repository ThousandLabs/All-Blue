// Compléments pour les téléphones dont Android System WebView n'est pas tout à fait à jour.
const ajouter = (o, k, f) => { if (o && !(k in o)) Object.defineProperty(o, k, { value: f, writable: true, configurable: true }); };
const I = Object.getPrototypeOf(Object.getPrototypeOf([][Symbol.iterator]()));
ajouter(I, 'map', function* (f) { let i = 0; for (const x of this) yield f(x, i++); });
ajouter(I, 'filter', function* (f) { let i = 0; for (const x of this) if (f(x, i++)) yield x; });
ajouter(I, 'flatMap', function* (f) { let i = 0; for (const x of this) yield* f(x, i++); });
ajouter(I, 'take', function* (n) { if (n <= 0) return; for (const x of this) { yield x; if (--n <= 0) return; } });
ajouter(I, 'drop', function* (n) { for (const x of this) if (n-- <= 0) yield x; });
ajouter(I, 'toArray', function () { return [...this]; });
ajouter(I, 'forEach', function (f) { let i = 0; for (const x of this) f(x, i++); });
ajouter(I, 'some', function (f) { let i = 0; for (const x of this) if (f(x, i++)) return true; return false; });
ajouter(I, 'every', function (f) { let i = 0; for (const x of this) if (!f(x, i++)) return false; return true; });
ajouter(I, 'find', function (f) { let i = 0; for (const x of this) if (f(x, i++)) return x; });
ajouter(I, 'reduce', function (f, a) { let i = 0, vide = arguments.length < 2; for (const x of this) { if (vide) { a = x; vide = false; } else a = f(a, x, i); i++; } return a; });
const S = Set.prototype;
ajouter(S, 'union', function (o) { return new Set([...this, ...o.keys()]); });
ajouter(S, 'intersection', function (o) { return new Set([...this].filter(x => o.has(x))); });
ajouter(S, 'difference', function (o) { return new Set([...this].filter(x => !o.has(x))); });
ajouter(S, 'isSubsetOf', function (o) { return [...this].every(x => o.has(x)); });
ajouter(S, 'isSupersetOf', function (o) { return [...o.keys()].every(x => this.has(x)); });
ajouter(S, 'isDisjointFrom', function (o) { return ![...this].some(x => o.has(x)); });
ajouter(Promise, 'withResolvers', function () { let resolve, reject; const promise = new Promise((a, b) => { resolve = a; reject = b; }); return { promise, resolve, reject }; });
ajouter(Object, 'groupBy', (l, f) => { const r = Object.create(null); let i = 0; for (const x of l) (r[f(x, i++)] ??= []).push(x); return r; });
if (!('popover' in HTMLElement.prototype)) {
  // fenêtres légères : affichées par une simple classe
  const st = document.createElement('style'); st.textContent = '[popover]:not([data-ouvert]){display:none!important}'; document.head.append(st);
  ajouter(HTMLElement.prototype, 'showPopover', function () { this.setAttribute('data-ouvert', ''); });
  ajouter(HTMLElement.prototype, 'hidePopover', function () { this.removeAttribute('data-ouvert'); });
  ajouter(HTMLElement.prototype, 'togglePopover', function () { this.toggleAttribute('data-ouvert'); return this.hasAttribute('data-ouvert'); });
}
