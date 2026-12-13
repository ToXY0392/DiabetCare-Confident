// Note des sorties « phrase<TAB>sortie<TAB>ms » sur data/ia/test_nouvelles.tsv, comme entrainer_270m.py.
// Usage : node tools/ia/noter.js banc_nouvelles.tsv
const fs = require('fs');
const lignes = f => fs.readFileSync(f, 'utf8').replace(/\r/g, '').split('\n').filter(l => l.trim()).map(l => l.split('\t'));
const attendus = new Map(lignes('data/ia/test_nouvelles.tsv').slice(1).map(([p, a]) => [p, a || '']));
const norm = s => s.toLowerCase().normalize('NFD').replace(/[̀-ͯ]/g, '').replace(/s\b/g, '').trim();
const elements = t => t.split('|').filter(l => l.includes(';')).map(l => {
  const i = l.indexOf(';');
  const n = Number(l.slice(i + 1).trim().replace(',', '.') || NaN);
  return `${norm(l.slice(0, i))};${Number.isNaN(n) ? '' : n}`;
}).sort().join('|');

const sorties = lignes(process.argv[2]);
const rates = sorties.filter(([p, s]) => elements(s || '') !== elements(attendus.get(p)));
const ms = sorties.reduce((a, l) => a + Number(l[2]), 0) / sorties.length;
console.log(`NOTE ${sorties.length - rates.length} / ${sorties.length}, ${Math.round(ms)} ms par phrase`);
for (const [p, s] of rates.slice(0, 10)) console.log(`RATE ${p} -> ${s}`);
