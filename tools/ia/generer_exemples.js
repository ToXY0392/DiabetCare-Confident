// Génère les exemples « phrase -> nom ; nombre » pour réentraîner Gemma (docs/plan-gemma-specialisee.md).
// Usage, depuis la racine du dépôt : node tools/ia/generer_exemples.js
// Sortie : data/ia/train.jsonl, val.jsonl, echantillon.md. Tirage à graine fixe : mêmes fichiers à chaque fois.
const fs = require('fs');

const TRAIN = 6000, VAL = 300, ECHANTILLON = 50;
let graine = 20261213;
const hasard = () => { // mulberry32
  let t = (graine += 0x6D2B79F5);
  t = Math.imul(t ^ (t >>> 15), t | 1);
  t ^= t + Math.imul(t ^ (t >>> 7), t | 61);
  return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
};
const choix = l => l[Math.floor(hasard() * l.length)];
const chance = p => hasard() < p;

const sansAccent = s => s.normalize('NFD').replace(/[̀-ͯ]/g, '');
const cle = s => sansAccent(s.toLowerCase()).replace(/[^a-z0-9]+/g, ' ').trim();
const de = nom => (/^[aeiouyàâéèêëîïôûœh]/i.test(nom) ? `d'${nom}` : `de ${nom}`);
const NOMBRES = ['un', 'deux', 'trois', 'quatre', 'cinq', 'six', 'sept', 'huit', 'neuf', 'dix'];
const dire = (n, genre) => (n === 1 ? (genre === 'f' ? 'une' : 'un') : chance(0.75) ? NOMBRES[n - 1] : String(n));
const combien = () => choix([2, 2, 2, 2, 3, 3, 3, 4, 4, 5, 6, 8]);
const elem = (texte, nom, nombre = null) => ({ texte, nom, nombre });

// Aliments à la pièce : « genre singulier / pluriel »
const PIECES = `f pomme/pommes;f banane/bananes;f poire/poires;f orange/oranges;f pêche/pêches;m kiwi/kiwis;m abricot/abricots;
f prune/prunes;f crêpe/crêpes;f gaufre/gaufres;m cookie/cookies;f madeleine/madeleines;m croissant/croissants;
m pain au chocolat/pains au chocolat;m pain aux raisins/pains aux raisins;m donut/donuts;m muffin/muffins;m beignet/beignets;
m éclair au chocolat/éclairs au chocolat;m macaron/macarons;f compote/compotes;m yaourt/yaourts;m petit suisse/petits suisses;
f crème dessert/crèmes dessert;m biscuit/biscuits;f biscotte/biscottes;m sandwich jambon beurre/sandwichs jambon beurre;
m sandwich au poulet/sandwichs au poulet;m sandwich thon mayonnaise/sandwichs thon mayonnaise;m burger/burgers;
m cheeseburger/cheeseburgers;m hot dog/hot dogs;m kebab/kebabs;m tacos/tacos;m croque monsieur/croque monsieur;
m panini/paninis;m wrap au poulet/wraps au poulet;m nem/nems;m samoussa/samoussas;m sushi/sushis;m maki/makis;
m nugget/nuggets;f boulette/boulettes;f saucisse/saucisses;f merguez/merguez;m oeuf/oeufs;m oeuf dur/oeufs durs;
f galette/galettes;f crêpe au nutella/crêpes au nutella;f crêpe au sucre/crêpes au sucre;f crêpe à la confiture/crêpes à la confiture;
f gaufre au chocolat/gaufres au chocolat;f tartine de confiture/tartines de confiture;f tartine de beurre/tartines de beurre;
f tartine au miel/tartines au miel;f brochette/brochettes;m blini/blinis;f chouquette/chouquettes;m chausson aux pommes/chaussons aux pommes;
f clémentine/clémentines;f figue/figues;f datte/dattes;m yaourt aux fruits/yaourts aux fruits;f pizza margherita/pizzas margherita`;

// Parts : « une part de pizza » -> pizza ; 1
const PARTS = `f pizza;f pizza reine;f pizza au chorizo;f quiche;f quiche lorraine;f tarte aux pommes;f tarte au citron;f tarte aux fraises;
m gâteau au chocolat;m gâteau au yaourt;m fondant au chocolat;m brownie;m cheesecake;m clafoutis;m far breton;m flan;f galette des rois;
f brioche;m quatre quarts;f tourte à la viande;m cake aux olives;m marbré;f charlotte aux fraises;m fraisier;m tiramisu`;

// Toujours au pluriel
const PLURIELS = `chips;frites;cacahuètes;amandes;noisettes;pistaches;noix de cajou;olives;bonbons;popcorn;tortillas;crackers;biscuits apéritifs;
fraises;cerises;framboises;raisins secs;croûtons;pommes dauphines;potatoes;curly;pringles;doritos;haribo;dragibus;m&m's`;

// Masses : « partitif nom »
const MASSES = `du riz;des pâtes;de la semoule;de la purée;des lentilles;des haricots rouges;du quinoa;des gnocchis;des spaghettis;des coquillettes;
du poulet;du jambon;du saumon;du thon;du boeuf;du porc;de la dinde;du poisson pané;du fromage;du camembert;de l'emmental;du saucisson;
du pain;de la salade;des haricots verts;des carottes;des courgettes;de la ratatouille;des épinards;de la soupe;des céréales;du muesli;
des flocons d'avoine;du chocolat;de la glace;du sorbet;du fromage blanc;de la confiture;du miel;du beurre;de la mayonnaise;du ketchup;
du houmous;du guacamole;du riz au lait;de la chantilly;du tofu;des pois chiches;du blé;du boulgour;de la polenta;du maïs`;

// Plats (une seule ligne)
const PLATS = `f raclette;f fondue;f paella;m couscous;m cassoulet;f choucroute;m hachis parmentier;f lasagne;f moussaka;m gratin dauphinois;
m gratin de pâtes;m risotto;m chili con carne;m curry de poulet;f blanquette de veau;m boeuf bourguignon;f tartiflette;f salade césar;
f salade niçoise;f salade de riz;f salade de fruits;f soupe de légumes;f soupe à l'oignon;f omelette au fromage;m steak frites;
m poulet curry avec riz;f purée de carottes;m pad thaï;m ramen;f pizza quatre fromages;m burrito;f galette complète;m croque monsieur;
f endive au jambon;m riz cantonais;f mousse au chocolat;f crème brûlée;f île flottante;m banana split;f poire belle hélène`;

// Friandises et produits de marque (tous présents dans l'extrait Open Food Facts)
const MARQUES = `m twix;m bounty;m snickers;m kit kat;m kinder bueno;m oreo;m prince;m granola;m pépito;f danette;m actimel;m yop;m kiri;m babybel;
m big mac;m bn;m chocapic;m miel pops`;

const BOISSONS_FROIDES = `coca;coca zéro;pepsi;sprite;fanta;orangina;oasis;ice tea;schweppes;limonade;red bull;monster;capri sun;jus d'orange;
jus de pomme;jus d'ananas;jus de raisin;jus multivitaminé;lait;lait chocolaté;smoothie fraise banane;sirop de menthe;diabolo fraise;eau pétillante`;
const BOISSONS_CHAUDES = `café;café au lait;thé;cappuccino;chocolat chaud;expresso;tisane;thé à la menthe`;
const BIERES = `f bière;f blonde;f brune;f blanche;f despé;f desperados;f heineken;f leffe;f corona;f 1664`;

const liste = s => s.split(';').map(x => x.trim()).filter(Boolean);
const genre = s => ({ g: s.slice(0, 1), nom: s.slice(2) });

const pieces = liste(PIECES).map(s => { const { g, nom } = genre(s); const [sing, plur] = nom.split('/'); return { g, sing, plur }; });
const parts = liste(PARTS).map(genre);
const pluriels = liste(PLURIELS);
const masses = liste(MASSES).map(s => { const m = s.match(/^(du |des |de la |de l')(.+)$/); return { partitif: m[1], nom: m[2] }; });
const plats = liste(PLATS).map(genre);
const marques = liste(MARQUES).map(genre);
const froides = liste(BOISSONS_FROIDES);
const chaudes = liste(BOISSONS_CHAUDES);
const bieres = liste(BIERES).map(genre);

// Cocktails et surnoms : la liste des boissons de l'appli ; noms Ciqual courts : pour les pesées
const lire = f => fs.readFileSync(`feature/meal/src/main/assets/${f}`, 'utf8').trim().split(/\r?\n/).slice(1).map(l => l.split(';'));
const boissons = lire('boissons_glucides.csv');
const alcoolisees = boissons.filter(b => b[4] === '1');
const connues = alcoolisees.slice(0, 180); // le début de la liste : les plus courantes
const ciqual = [...new Set(lire('ciqual_glucides.csv').map(c => c[1].split(',')[0].trim().toLowerCase())
  .filter(n => /^[a-zàâçéèêëîïôûùœ' -]{4,30}$/.test(n) && n.split(' ').length <= 4 && !/^eau/.test(n)))];

function piece() {
  const p = choix(pieces);
  const r = hasard();
  if (r < 0.42) return elem(`${dire(1, p.g)} ${p.sing}`, p.sing, 1);
  if (r < 0.85) { const n = combien(); return elem(`${dire(n, p.g)} ${p.plur}`, p.sing, n); }
  if (r < 0.95) return elem(`des ${p.plur}`, p.sing);
  const [mot, n] = choix([['une dizaine', 10], ['une douzaine', 12]]);
  return chance(0.5) ? elem(`${mot} ${de(p.plur)}`, p.sing, n) : elem(`des ${p.plur}, ${mot}`, p.sing, n);
}
function part() {
  const p = choix(parts);
  const r = hasard();
  if (r < 0.4) return elem(`une ${choix(['part', 'part', 'tranche'])} ${de(p.nom)}`, p.nom, 1);
  if (r < 0.75) { const n = choix([2, 2, 3, 4]); return elem(`${dire(n, 'f')} parts ${de(p.nom)}`, p.nom, n); }
  if (r < 0.85) return elem(`${dire(1, p.g)} ${p.nom} ${p.g === 'f' ? 'entière' : 'entier'}`, p.nom, 1);
  if (r < 0.92) return elem(`${p.g === 'f' ? 'une demi' : 'un demi'} ${p.nom}`, p.nom, 0.5);
  return elem(`${p.g === 'f' ? 'de la' : 'du'} ${p.nom}`, p.nom);
}
function pluriel() {
  const nom = choix(pluriels);
  const r = hasard();
  if (r < 0.4) return elem(`des ${nom}`, nom);
  if (r < 0.8) return elem(`${choix(['une poignée', 'un bol', 'un paquet', 'un sachet', 'une petite portion'])} ${de(nom)}`, nom, 1);
  const g = choix([30, 40, 50, 80, 100, 150]);
  return elem(`${g}${choix([' g', 'g', ' grammes'])} ${de(nom)}`, nom, g);
}
function masse() {
  const m = choix(masses);
  const r = hasard();
  if (r < 0.3) return elem(`${m.partitif}${m.nom}`, m.nom);
  if (r < 0.65) { const g = choix([20, 30, 50, 80, 100, 120, 150, 180, 200, 250, 300, 400]); return elem(`${g}${choix([' g', 'g', ' grammes'])} ${de(m.nom)}`, m.nom, g); }
  return elem(`${choix(['une assiette', 'un bol', 'une portion'])} ${de(m.nom)}`, m.nom, 1);
}
function pesee() {
  const nom = choix(ciqual);
  const g = choix([30, 50, 60, 80, 100, 125, 150, 200, 250, 300]);
  return elem(`${g}${choix([' g', 'g', ' grammes'])} ${de(nom)}`, nom, g);
}
// Toute la base Ciqual, pour apprendre à recopier des mots variés sans les couper
function varie() {
  const nom = choix(ciqual);
  const r = hasard();
  if (r < 0.2) return elem(nom, nom);
  if (r < 0.45) return elem(`${choix(['une assiette', 'une portion', 'un bol'])} ${de(nom)}`, nom, 1);
  if (r < 0.6 || nom.includes(' ') || /[sx]$/.test(nom)) return elem(`un peu ${de(nom)}`, nom);
  if (r < 0.85) { const n = combien(); return elem(`${dire(n, 'm')} ${nom}s`, nom, n); }
  const [mot, n] = choix([['une dizaine', 10], ['une douzaine', 12]]);
  return elem(`${mot} ${de(nom + 's')}`, nom, n);
}
// Un aliment et ce qu'il y a dessus ou dedans : une seule ligne
function garni() {
  const [base, g] = choix([['yaourt', 'm'], ['fromage blanc', 'm'], ['crêpe', 'f'], ['gaufre', 'f'], ['pancake', 'm'], ['brioche', 'f'], ['tartine', 'f'], ['glace', 'f']]);
  const nom = `${base} ${choix(['au miel', 'au sucre', 'au chocolat', 'à la confiture', 'à la chantilly', 'à la vanille', 'au caramel', 'à la crème de marron'])}`;
  return chance(0.75) ? elem(`${dire(1, g)} ${nom}`, nom, 1) : elem(`${g === 'f' ? 'de la' : 'du'} ${nom}`, nom);
}
// « un verre de blanc » est un vin ; certains noms contiennent un chiffre qui n'est pas une quantité
function piege() {
  if (chance(0.6)) {
    const c = choix(['blanc', 'rouge', 'rosé']);
    const n = choix([1, 1, 1, 2, 3]);
    return elem(`${dire(n, 'm')} verre${n > 1 ? 's' : ''} de ${c}`, `vin ${c}`, n);
  }
  const [nom, g] = choix([['pizza 4 saisons', 'f'], ['pizza trois fromages', 'f'], ['sandwich trois fromages', 'm'], ['7up', 'm'], ['1664', 'f'], ['quatre quarts', 'm'], ['get 27', 'm']]);
  return elem(`${dire(1, g)} ${nom}`, nom, 1);
}
// « du X et du Y » : deux lignes sans quantité, jamais « aucun »
function paire() {
  const a = choix(masses), b = choix(masses);
  return [elem(`${a.partitif}${a.nom}`, a.nom), elem(`${b.partitif}${b.nom}`, b.nom)];
}
function plat() {
  const p = choix(plats);
  if (chance(0.3)) return elem(`${choix(['une assiette', 'une portion'])} ${de(p.nom)}`, p.nom, 1);
  return elem(`${dire(1, p.g)} ${p.nom}`, p.nom, 1);
}
function marque() {
  const m = choix(marques);
  if (chance(0.7)) return elem(`${dire(1, m.g)} ${m.nom}`, m.nom, 1);
  const n = choix([2, 2, 3, 4]);
  return elem(`${dire(n, m.g)} ${m.nom}`, m.nom, n);
}
function froide() {
  const nom = choix(froides);
  const r = hasard();
  if (r < 0.3) return elem(`un ${nom}`, nom, 1);
  if (r < 0.42) { const n = choix([2, 3]); return elem(`${dire(n, 'm')} ${nom}`, nom, n); }
  if (r < 0.65) { const [c, g] = choix([['verre', 'm'], ['canette', 'f'], ['bouteille', 'f']]); return elem(`${dire(1, g)} ${c} ${de(nom)}`, nom, 1); }
  if (r < 0.85) { const cl = choix([20, 25, 33, 50, 75]); return elem(`${cl}${choix([' cl', 'cl'])} ${de(nom)}`, nom, cl); }
  return elem(`${/^eau/.test(nom) ? "de l'" : 'du '}${nom}`, nom);
}
function chaude() {
  const nom = choix(chaudes);
  if (chance(0.7)) return elem(`un ${nom}`.replace('un tisane', 'une tisane'), nom, 1);
  const n = choix([2, 3]);
  return elem(`${dire(n, 'm')} ${nom}`, nom, n);
}
function biere() {
  const b = choix(bieres);
  const r = hasard();
  if (r < 0.45) return elem(`une ${b.nom}`, b.nom, 1);
  if (r < 0.75) { const n = choix([2, 2, 3, 4]); return elem(`${dire(n, 'f')} ${b.nom}s`.replace(/ss$/, 's').replace(/1664s$/, '1664'), b.nom, n); }
  return elem(`${choix(['une pinte', 'un demi', 'une canette', 'une bouteille'])} ${de(b.nom)}`, b.nom, 1);
}
function cocktail() {
  const b = choix(chance(0.75) ? connues : alcoolisees);
  const variantes = (b[6] || '').split('|').filter(v => v && !/^(un|une) |verre/.test(v));
  const nom = chance(0.6) || !variantes.length ? b[1].toLowerCase() : choix(variantes);
  const r = hasard();
  if (r < 0.6) return elem(`un ${nom}`, nom, 1);
  if (r < 0.8) { const n = choix([2, 2, 3, 4]); return elem(`${dire(n, 'm')} ${nom}`, nom, n); }
  return elem(`un ${choix(['verre', 'verre', 'shot'])} ${de(nom)}`, nom, 1);
}

const MANGER = [[piece, 24], [part, 12], [pluriel, 10], [masse, 14], [pesee, 6], [plat, 9], [marque, 7], [varie, 20], [garni, 8], [piege, 5]];
const BOIRE = [[froide, 9], [chaude, 3], [biere, 4], [cocktail, 12]];
function tirer(familles) {
  let r = hasard() * familles.reduce((a, [, p]) => a + p, 0);
  for (const [f, p] of familles) if ((r -= p) < 0) return f();
  return familles[0][0]();
}

const DEBUTS = ['', '', '', '', '', "j'ai mangé ", "j'ai pris ", 'je viens de manger ', "j'ai englouti ", 'ce midi ', 'ce soir ', 'au goûter ',
  'au petit déj ', 'euh ', 'alors ', 'du coup ', "j'me suis fait ", 'je vais manger ', 'là je mange ', "c'était ", 'ajoute ', 'bon bah '];
const DEBUTS_BOIRE = ['', '', '', '', "j'ai bu ", 'je bois ', 'je prends ', "je viens de boire ", 'ce soir ', 'euh ', 'là je sirote ', "j'ai commandé "];
const FINS = ['', '', '', '', '', '', " s'il te plait", ' stp', ' voilà', ' à midi', ' ce soir', ' là', " tout à l'heure"];
const HORS_SUJET = ['bonjour', 'salut', 'coucou ça va', 'merci', 'merci beaucoup', 'ok', "d'accord", 'non', 'oui', 'annule', 'laisse tomber',
  "j'ai rien pris", "j'ai pas mangé", 'rien du tout', 'quelle est ma glycémie', 'je suis à combien', "c'est quoi mon ratio", 'change mon ratio',
  'ouvre les réglages', 'coupe les rappels', 'je vais courir', 'je fais du sport', "j'ai faim", "j'ai soif", 'je suis fatigué', 'bonne nuit',
  'tu es qui', 'tu peux répéter', "c'est beaucoup non ?", "combien de glucides tout à l'heure", 'comment tu vas', 'aide moi',
  'il fait chaud', 'je me sens bizarre', 'à plus tard', 'stop'];

/** Dictée vocale et clavier : accents, apostrophes et majuscules perdus. La réponse reste bien écrite. */
function brouiller(phrase) {
  if (chance(0.10)) phrase = sansAccent(phrase);
  if (chance(0.06)) phrase = phrase.replace(/'/g, '');
  if (chance(0.10)) phrase = phrase.charAt(0).toUpperCase() + phrase.slice(1);
  return phrase;
}

const BOISSONS = new Set([...froides, ...chaudes, ...bieres.map(b => b.nom)]);

function exemple() {
  if (chance(0.03)) return { phrase: brouiller(choix(HORS_SUJET)), reponse: 'aucun' };
  if (chance(0.06)) {
    const [a, b] = paire();
    if (a.nom !== b.nom) return { phrase: brouiller(choix(DEBUTS) + `${a.texte} et ${b.texte}` + choix(FINS)), reponse: `${a.nom} ;\n${b.nom} ;` };
  }
  const n = choix([1, 1, 1, 2, 2, 2, 2, 3, 3, 4]);
  const boireSeul = chance(0.18);
  const elements = [];
  for (let i = 0; i < n; i++) {
    const e = tirer(boireSeul || (i > 0 && chance(0.35)) ? BOIRE : MANGER);
    if (elements.some(x => cle(x.nom) === cle(e.nom))) continue;
    elements.push(e);
  }
  let phrase = choix(boireSeul ? DEBUTS_BOIRE : DEBUTS);
  elements.forEach((e, i) => {
    if (i > 0) {
      // Après une quantité dite à la fin (« des nems, une dizaine »), « et » seulement
      const dernier = i === elements.length - 1;
      // « avec » seulement devant une boisson ou un accompagnement : ailleurs il désigne une garniture
      const accompagne = BOISSONS.has(e.nom) || ['frites', 'salade', 'pain', 'potatoes'].includes(e.nom);
      const liens = dernier ? [' et ', ' et ', ' et ', accompagne ? ' avec ' : ' et ', ' et puis ', ' et aussi ', ' + '] : [', ', ', ', ' et ', ' puis '];
      phrase += choix(liens);
    }
    phrase += e.texte;
  });
  phrase += choix(FINS);
  return { phrase: brouiller(phrase), reponse: elements.map(e => `${e.nom} ; ${e.nombre ?? ''}`.trim()).join('\n') };
}

// Aucune phrase de test (banc Kotlin et phrases nouvelles) dans l'entraînement
const banc = fs.readFileSync('app/src/androidTest/java/fr/diabetcare/confident/BancComprehensionTest.kt', 'utf8');
const test = [
  ...[...banc.matchAll(/^\s+"([^"]+)" to listOf\(/gm)].map(m => m[1]),
  ...fs.readFileSync('data/ia/test_nouvelles.tsv', 'utf8').trim().split(/\r?\n/).slice(1).map(l => l.split('\t')[0]),
];
const vues = new Set(test.map(cle));

const exemples = [];
while (exemples.length < TRAIN + VAL) {
  const e = exemple();
  const k = cle(e.phrase);
  if (vues.has(k)) continue;
  vues.add(k);
  exemples.push(e);
}
const jsonl = l => l.map(e => JSON.stringify(e)).join('\n') + '\n';
fs.writeFileSync('data/ia/train.jsonl', jsonl(exemples.slice(0, TRAIN)));
fs.writeFileSync('data/ia/val.jsonl', jsonl(exemples.slice(TRAIN)));
const pas = Math.floor(TRAIN / ECHANTILLON);
fs.writeFileSync('data/ia/echantillon.md', ['# Échantillon à relire', '', '| Phrase | Réponse attendue |', '|---|---|',
  ...Array.from({ length: ECHANTILLON }, (_, i) => exemples[i * pas]).map(e => `| ${e.phrase} | ${e.reponse.replace(/\n/g, '<br>')} |`)].join('\n') + '\n');
console.log(`${TRAIN} entraînement, ${VAL} validation, ${test.length} phrases de test tenues à l'écart`);
