// Génère le tableau lisible et le fichier de l'appli depuis la liste des boissons.
// Usage : node tools/boissons/generer.js data/boissons/cocktails.csv data/boissons/cocktails.md feature/meal/src/main/assets/boissons_glucides.csv
const fs = require('fs');
const [, , src, out] = process.argv;
const C = (code, g) => ({ g, s: `Ciqual ${code}` });
const O = (code, g) => ({ g, s: `OFF ${code}` });
const Z = { g: 0, s: 'eau' };
const T = {
  'vodka': C(1008, 0), 'vodka citron': C(1008, 0), 'gin': C(1002, 0),
  'rhum': C(1004, 0), 'rhum blanc': C(1004, 0), 'rhum ambré': C(1004, 0), 'rhum agricole': C(1004, 0), 'rhum fort': C(1004, 0),
  'whisky': C(1005, 0.096), 'bourbon': C(1005, 0.096), 'scotch': C(1005, 0.096), 'whisky rye': C(1005, 0.096), 'whisky irlandais': C(1005, 0.096),
  'cognac': C(1023, 0.76), 'armagnac': C(1023, 0.76), 'calvados': C(1024, 0), 'applejack': C(1024, 0),
  'eau-de-vie': C(1001, 0.63), 'eau-de-vie de poire': C(1001, 0.63), 'eau-de-vie de mirabelle': C(1001, 0.63),
  'pastis': C(1000, 2.86), 'liqueur': C(1003, 25.4),
  'champagne': C(5207, 1.4), 'prosecco': C(5201, 1.78), 'vin blanc': C(5215, 0.17), 'vin rouge': C(5214, 0), 'vin rosé': C(5216, 1.4),
  'porto': C(1006, 9.96), 'muscat': C(1006, 9.96), 'pineau': C(1006, 9.96),
  'vermouth rouge': C(1007, 11.3), 'vermouth dry': C(1007, 11.3), 'Martini': C(1007, 11.3), 'Martini Bianco': C(1007, 11.3),
  'Martini Rosso': C(1007, 11.3), 'Lillet': C(1007, 11.3), 'Byrrh': C(1007, 11.3),
  'cidre': C(5003, 3.67), 'bière blonde': C(5001, 3.12), 'bière aromatisée': O(111119, 6.3),
  'cola': C(18018, 10), 'limonade': C(18010, 8.24), 'tonic': C(18344, 8.27), 'soda pamplemousse': C(18019, 11.3),
  'eau gazeuse': C(18046, 0), 'eau': Z, 'eau chaude': Z,
  'ginger ale': O(105567, 5.7), 'ginger beer': O(101146, 10.1), 'Red Bull': O(101346, 11), 'Monster': O(102947, 9.4),
  "jus d'orange": C(2012, 9.59), 'jus de pomme': C(2014, 11.3), "jus d'ananas": C(2073, 12.1), 'jus de cranberry': C(2381, 12.1),
  'jus de pamplemousse': C(2027, 8.89), 'jus de passion': C(2024, 14.3), 'jus de tomate': C(2053, 3.73), 'jus de fruits': C(2004, 10.2),
  'jus de citron': C(2007, 2.52), 'jus de citron vert': C(2031, 1.69), 'citron vert': C(2031, 1.69), 'citron': C(2007, 2.52),
  'grenadine': O(100851, 81), 'sirop de canne': O(178696, 82.5), 'sirop de sucre': O(178696, 82.5),
  "sirop d'orgeat": O(146049, 73), 'orgeat': O(146049, 73), 'sirop de menthe': O(116681, 70), 'sirop de citron vert': O(110219, 76),
  'sirop vanille': O(115919, 83.9), 'sirop de sureau': { g: 74.7, s: 'Monin fleur de sureau (laboetgato.fr)' }, 'sirop': C(18017, 62.5),
  'miel': C(31008, 82.1), 'crème': C(19403, 3.97), 'blanc d\'oeuf': C(22001, 0.73), 'espresso': C(18071, 1.16), 'café': C(18004, 1.35),
  'Aperol': O(115405, 36), 'Baileys': O(110310, 25), 'Picon': O(115211, 19), 'Suze': O(124989, 14),
  'liqueur de café': O(163823, 40.14), 'crème de coco': { g: 48.7, s: 'OFF 0071845098309' },
  'Campari': { g: 25, s: 'OFF 8000040000802' }, 'Jägermeister': { g: 14.2, s: 'OFF 4067700011015' },
  'crème de menthe verte': { g: 41.6, s: 'USDA 173168' }, 'crème de menthe blanche': { g: 41.6, s: 'USDA 173168' },
  'Cointreau': { g: 22.5, s: 'cointreau.com/int/en/nutritional-information' }, 'liqueur de passion': { g: 15, s: 'OFF 3035540001740 (à recouper)' },
  'tequila': { g: 0, s: 'inlivo.com tequila (base nutrition, faible)' },
  'amaretto': { g: 30, s: 'Disaronno, étiquette (shop.frankfurt-airport.com)' },
  'Malibu': { g: 18.1, s: 'pernod-ricard.com/en/brands/malibu' }, 'rhum coco': { g: 18.1, s: 'pernod-ricard.com/en/brands/malibu' },
  'Get 27': { g: 32, s: 'episaveurs.fr fiche Get 27 (autres sources 18,8 : à recouper)' },
  'crème de cassis': { g: 52, s: 'vedrenne.fr fiche crème de cassis' },
  'crème de pêche': { g: 34, s: 'vedrenne.fr fiche crème de pêche de vigne' },
  'crème de mûre': { g: 46, s: 'vedrenne.fr fiche crème de mûre' },
  'liqueur de pêche': { g: 29.1, s: 'alko.fi 922885 Peachtree' },
  'marasquin': { g: 43, s: 'OFF 8000353000025 Luxardo (à recouper)' },
  'limoncello': { g: 24, s: 'Casa Limonio, fiche producteur' },
  'curaçao bleu': { g: 25, s: 'Bols 1575 Blue, étiquette (delicando.com)' },
  'triple sec': { g: 22.2, s: 'alko.fi 951016 Bols Triple Sec' },
  'Grand Marnier': { g: 20, s: 'alko.fi 002215' },
  'absinthe': { g: 0, s: 'alko.fi 930147 Pernod Absinthe' },
  'cachaça': { g: 0.6, s: 'alko.fi 145407 Canario' },
  'pisco': { g: 0.2, s: 'alko.fi 919147 Waqar' },
  'sambuca': { g: 35, s: 'responsibledrinking.eu/drink/sambuca' },
  'Chartreuse': { g: 24, s: 'chartreuse.fr/qr/verte-011-fr' }, 'Chartreuse verte': { g: 24, s: 'chartreuse.fr/qr/verte-011-fr' },
  'Drambuie': { g: 32, s: 'williamgrant.com nutritional-information' },
  'Bénédictine': { g: 33, s: 'ocado.com Bénédictine DOM' },
  'Cherry Heering': { g: 46, s: 'weinquelle.com Heering' },
  'Amaro Nonino': { g: 20.8, s: 'alko.fi 937518 (sucres)' },
  'liqueur de sureau': { g: 34.2, s: 'St-Germain, sainsburys.co.uk' },
  'liqueur de pomme verte': { g: 16.5, s: 'Berentzen Saurer Apfel, vinello.de' },
  'vodka vanille': { g: 0, s: 'absolut.com Absolut Vanilia (sans sucre ajouté)' },
  'crème de cacao blanche': { g: 30, s: 'alko.fi 117636 Bols Cacao White' },
  'crème de cacao': { g: 42, s: 'alko.fi 926105 De Kuyper Cacao Brown' },
  'crème de violette': { g: 25, s: 'minimum légal UE 2019/787 (crème de)' },
  'rhum arrangé': { g: 0.7, s: 'Isautier, chronodrive.com' },
  'whisky ou rhum': C(1004, 0),
  "liqueur d'abricot": { g: 25, s: 'alko.fi 950086 Bols Apricot Brandy' },
  'Fernet': { g: 2.2, s: 'alko.fi 107596 Fernet-Branca' }, 'Cynar': { g: 26.2, s: 'alko.fi 950603' },
  'liqueur de framboise': { g: 28, s: 'Chambord, Vinmonopolet via spiritfacts.com/liqueur/chambord' },
  'Frangelico': { g: 24, s: 'alko.fi 231537' },
  'liqueur de cerise': { g: 35, s: 'Luxardo Sangue Morlacco, macoliquor.com (≈350 g/l)' },
  'liqueur de piment': { g: 10, s: 'minimum légal liqueur UE 2019/787 (Allspice Dram, aucune valeur publiée)' },
  'Lillet': { g: 9, s: 'alko.fi 921903 (90 g/l)' }, 'xérès': { g: 0.3, s: 'alko.fi 919581 amontillado (3 g/l)' },
  "jaune d'oeuf": C(22002, 1.09), "sirop d'agave": C(31089, 78), 'sirop de miel': { g: 81.3, s: 'Monin Honey (discountcream.co.uk)' },
  'sirop de passion': { g: 83.2, s: 'Monin fruit de la passion (laboetgato.fr)' },
  'sirop de camomille': { g: 81.3, s: 'équivalent sirop de miel Monin (cordial camomille sans valeur publiée)' },
  'jus de canne': { g: 15, s: 'Goya Sugarcane Juice, étiquette (giantfoodstores.com)' },
  'grappa': { g: 0.8, s: 'alko.fi 956595 Nonino (8 g/l)' }, 'mezcal': { g: 0, s: 'bcliquorstores.com Montelobos « 0 - Dry » (faible)' },
  'nectar de passion': C(2365, 15.2), 'lait': C(19033, 4.97), 'lait concentré sucré': C(19027, 56.5), 'lait de coco': C(18041, 4.29), 'nectar de goyave': C(2367, 10.9), 'sirop de fraise': C(18017, 62.5),
  'panaché': C(5004, 6.33), "sirop à l'eau": C(18058, 7.7), 'saké': C(1026, 0), 'bière brune': C(5000, 4.1),
  'sirop de cannelle': { g: 80.3, s: 'monin.fr sirop saveur cannelle' }, 'vermouth blanc': C(1007, 11.3),
  'Chartreuse jaune': { g: 24, s: 'équivalent Chartreuse verte chartreuse.fr (jaune non trouvée)' },
  'angostura': { g: 4.96, s: 'OFF 0075496002005 (à recouper)' },
  'curaçao':{ g: 20.1, s: 'alko.fi 900101 Ferrand Dry Curaçao' },
  'falernum': { g: 10.2, s: 'Velvet Falernum, Systembolaget (vinguiden.com)' },
  'sirop de pamplemousse cannelle': { g: 32.7, s: 'mélange 2/3 jus de pamplemousse Ciqual 2027 + 1/3 sirop cannelle monin.fr 80,3' },
  'sirop miel gingembre': { g: 70, s: 'équivalent : Monin Ginger, étiquette UK (amazon.co.uk)' },
  'sirop de framboise': { g: 85.1, s: 'monin.fr/products/sirop-framboise' },
  'purée de passion': { g: 13, s: 'Boiron passion pasteurisée (gourmet-versand.com)' },
  'purée de pêche blanche': { g: 10.5, s: 'Boiron pêche blanche (onacook.com)' },
  'purée de fraise': { g: 18.1, s: 'Boiron fraise sucrée (onacook.com)' },
  'Clamato': { g: 4.4, s: 'OFF 0065912001156' }, 'Galliano': { g: 6.4, s: 'OFF 0099990001575' },
};
// AJOUT BOISSONS
Object.assign(T, {
  "bière blanche": C(5009, 7.55),
  "bière brune": C(5000, 4.1),
  "bière d'abbaye": C(5011, 3.2),
  "bière forte": C(5002, 4.6),
  "bière spéciale": C(5010, 4.55),
  "bière sans alcool": C(5030, 6.08),
  "bière sans alcool aromatisée": C(5029, 7.36),
  "Heineken": O(112855, 3.2),
  "1664": O(102461, 3),
  "1664 Blanc": O(110326, 3.3),
  "1664 Fruits Rouges": O(168346, 5.5),
  "Kronenbourg": O(120723, 2),
  "Leffe Blonde": O(113680, 5.4),
  "Leffe Ruby": O(163711, 6.7),
  "Leffe Royale": O(174409, 4.8),
  "Leffe 9": O(168928, 6.8),
  "Desperados": O(111119, 6.3),
  "Desperados Red": O(131304, 7.5),
  "Desperados Lime": O(171628, 5.7),
  "Desperados Mojito": O(175339, 7),
  "Desperados Tropical": O(123890, 8),
  "Grimbergen Blonde": O(102898, 3.7),
  "Grimbergen Blanche": O(136833, 2.9),
  "Grimbergen Double Ambrée": O(114389, 4.4),
  "Pelforth Blonde": O(125298, 3.7),
  "Pelforth Brune": O(168497, 5.8),
  "Hoegaarden": O(152764, 3.7),
  "Guinness": O(118473, 2.7),
  "Corona": O(101523, 3.9),
  "Budweiser": O(105527, 2.5),
  "Beck's": O(150383, 2.2),
  "Stella Artois": O(167044, 3.4),
  "Jupiler": O(173703, 3.2),
  "Tripel Karmeliet": O(126924, 6.8),
  "La Chouffe": O(117153, 4.55),
  "Mort Subite Kriek": O(156299, 5.29),
  "Paulaner Weissbier": O(115198, 3.2),
  "Gallia": O(153006, 4.9),
  "Fischer Tradition": O(139159, 4.4),
  "San Miguel": O(122711, 4),
  "Tsingtao": O(146649, 2.2),
  "Birra Moretti": O(142872, 2.8),
  "Brewdog Hazy Jane": O(173279, 2.6),
  "Amstel Radler": O(136100, 5.9),
  "Lagunitas IPA": O(163485, 4),
  "Heineken 0.0": O(119657, 4.8),
  "1664 0.0": O(107415, 3.4),
  "Leffe 0.0": O(131802, 7.48),
  "Affligem 0.0": O(120254, 6.1),
  "Corona Cero": O(107688, 4),
  "Grimbergen 0.0": O(111532, 5.9),
  "Chouffe sans alcool": O(143355, 5.4),
  "Erdinger sans alcool": O(171952, 5.3),
  "Tourtel Twist": O(111750, 6.4),
  "Tourtel Twist sans sucres": O(112647, 1.8),
  "vin mousseux": C(5201, 1.78),
  "vin doux": C(1006, 9.96),
});
// AJOUT BOISSONS 2
Object.assign(T, {
  "Coca-Cola": { g: 10.6, s: "Open Food Facts, extrait off_glucides.csv ligne 113628" },
  "Coca-Cola Cherry": { g: 10.7, s: "Open Food Facts, extrait off_glucides.csv ligne 159696" },
  "Orangina": { g: 9.7, s: "Open Food Facts, extrait off_glucides.csv ligne 159378" },
  "Fanta Orange": { g: 6.5, s: "Open Food Facts, extrait off_glucides.csv ligne 105793" },
  "7UP": { g: 4.6, s: "Open Food Facts, extrait off_glucides.csv ligne 118414" },
  "Schweppes Tonic": { g: 8.9, s: "Open Food Facts, extrait off_glucides.csv ligne 168353" },
  "Schweppes Agrumes": { g: 5.73, s: "Open Food Facts, extrait off_glucides.csv ligne 153235" },
  "Canada Dry": { g: 4.9, s: "Open Food Facts, extrait off_glucides.csv ligne 104233" },
  "Oasis Pomme Cassis": { g: 7.5, s: "Open Food Facts, extrait off_glucides.csv ligne 168955" },
  "Aquarius": { g: 4.4, s: "Open Food Facts, extrait off_glucides.csv ligne 102779" },
  "jus d'orange frais": { g: 9.19, s: "https://ciqual.anses.fr/ aliment 2013" },
  "jus de pomme ciqual": { g: 11.3, s: "https://ciqual.anses.fr/ aliment 2014" },
  "jus d'ananas ciqual": { g: 11.9, s: "https://ciqual.anses.fr/ aliment 2000" },
  "jus de raisin": { g: 16.3, s: "https://ciqual.anses.fr/ aliment 2016" },
  "jus de pamplemousse ciqual": { g: 8.89, s: "https://ciqual.anses.fr/ aliment 2027" },
  "jus de tomate ciqual": { g: 3.32, s: "https://ciqual.anses.fr/ aliment 2032" },
  "jus de fruits ciqual": { g: 10.2, s: "https://ciqual.anses.fr/ aliment 2004" },
  "jus de mangue": { g: 9.5, s: "https://ciqual.anses.fr/ aliment 2023" },
  "jus de clémentine": { g: 10.4, s: "https://ciqual.anses.fr/ aliment 2034" },
  "jus de grenade": { g: 12.7, s: "https://ciqual.anses.fr/ aliment 2017" },
  "nectar d'abricot": { g: 13.7, s: "https://ciqual.anses.fr/ aliment 2043" },
  "pommeau": { g: 10, s: "https://www.auchan.fr/auchan-pommeau-de-normandie-17/pr-C1206422" },
  "White Claw": { g: 0.6, s: "https://www.tesco.com/groceries/en-GB/products/306826177" },
});
// AJOUT BOISSONS 3
Object.assign(T, {
  "cidre brut": {"g":2.62,"s":"Ciqual 5006"},
  "cidre doux": {"g":6.4,"s":"Ciqual 5007"},
  "cidre aromatisé": {"g":7.07,"s":"Ciqual 5022"},
  "chouchen": {"g":5,"s":"OFF 3426390602049"},
});
const NON_DOSE = new Set(['menthe', 'épices', 'sel', 'glace pilée', 'fruits', 'orange', 'angostura', "Peychaud's"]);
const lignes = fs.readFileSync(src, 'utf8').trim().split(/\r?\n/).slice(1);
const appli = [];
const SANS_ALCOOL = /^(jus|nectar|sirop|grenadine|orgeat|cola|coca|limonade|tonic|eau|soda|ginger (ale|beer)|red bull|monster|lait|crème$|crème de coco|crème liquide|café|thé|jaune d'oeuf|purée|bière sans alcool|tourtel|orangina|fanta|7up|schweppes|canada dry|oasis|aquarius|.* 0\.0|corona cero|chouffe sans alcool|erdinger sans alcool|sirop)/i;
const manquants = new Map();
let ok = 0;
const fiabs = {};
const rows = lignes.map(l => {
  const [nom, variantes, ingr, cat, fiab, source] = l.split(';');
  let total = 0, trous = [], approx = [];
  for (const p of ingr.split(' + ')) {
    const m = p.trim().match(/^(.+?)\s+([\d,]+)\s*cl$/);
    const morceau = p.trim().match(/^sucre (\d+) morceaux?$/);
    if (morceau) { total += parseInt(morceau[1]) * 5.95 * 0.997; continue; } // 5,95 g (Béghin Say n°4), sucre Ciqual 31016
    // Poids par unité : blanc d'oeuf 33 g (USDA 172183), citron vert 67 g (USDA 168155), fraise 12 g (USDA 167762), c. à café de miel 7 g (USDA 169640 : 21 g la c. à soupe)
    const UNITE = { "blanc d'oeuf": 33 * 0.73, 'citron vert 1': 67 * 3.14, 'citron vert 1/2': 33.5 * 3.14, 'fraises 6': 72 * 6.03, 'miel 1 cuillère': 7 * 82.1 };
    if (/ (trait|gouttes|morceaux|tranche|1)$|^(menthe|basilic|piment|girofle|épices|sel|gingembre frais|citron|orange)$/.test(p.trim()) && UNITE[p.trim()] === undefined) continue;
    const grammes = p.trim().match(/^sucre ([\d,]+) g$/);
    if (grammes) { total += parseFloat(grammes[1].replace(',', '.')) * 0.997; continue; } // sucre Ciqual 31016
    // Fruits frais en grammes, glucides Ciqual : banane 13005, orange 13034, citron 13009, pomme 13039, poire 13037, pêche 13043, kiwi 13021, fraise 13014, framboise 13015, ananas 13002
    const FRUIT = { banane: 19.7, orange: 8.03, citron: 1.56, pomme: 11.6, poire: 12.3, 'pêche': 7.55, kiwi: 11, fraise: 6.03, framboise: 5.83, ananas: 11.7 };
    const fg = p.trim().match(/^(\S+) ([\d,]+) g$/);
    if (fg && FRUIT[fg[1]] !== undefined) { total += parseFloat(fg[2].replace(',', '.')) * FRUIT[fg[1]] / 100; continue; }
    if (UNITE[p.trim()] !== undefined) { total += UNITE[p.trim()] / 100; continue; }
    const cuil =p.trim().match(/^sucre (\d+) cuill\S*$/);
    if (cuil) { total += parseInt(cuil[1]) * 4.2; continue; } // 1 c. à café = 4,2 g (USDA 169655)
    if (!m) {
      const n = p.trim().replace(/\s+[\d,/]+\s*\S*$/, '');
      if (NON_DOSE.has(n) || NON_DOSE.has(p.trim())) continue;
      approx.push(p.trim()); continue;
    }
    const [, ing, q] = m;
    const t = T[ing];
    if (!t) { trous.push(ing); manquants.set(ing, (manquants.get(ing) || 0) + 1); continue; }
    total += parseFloat(q.replace(',', '.')) * 10 * t.g / 100;
  }
  let g;
  if (trous.length) g = `? (manque : ${trous.join(', ')})`;
  else { ok++; g = `${Math.round(total)} g` + (approx.length ? ` + non compté : ${approx.join(', ')}` : ''); }
  fiabs[fiab] = (fiabs[fiab] || 0) + 1;
  // Export appli : volume des liquides (cl) et présence d'alcool d'après les ingrédients
  const liquides = ingr.split(' + ').map(p => p.trim().match(/^(.+?)\s+([\d,]+)\s*cl$/)).filter(Boolean);
  const volume = liquides.reduce((a, x) => a + parseFloat(x[2].replace(',', '.')), 0) * 10;
  const alcool = liquides.some(([, k]) => !SANS_ALCOOL.test(k));
  if (!trous.length && volume > 0) appli.push({ nom, variantes, g100: total / volume * 100, volume, alcool });
  return `| ${nom} | ${variantes.split('|').join(', ')} | ${ingr} | ${g} | ${fiab} | ${source} |`;
});
const md = [
  '# Boissons et cocktails',
  '',
  `${lignes.length} boissons. Glucides calculés pour ${ok}. 1 cl compté comme 10 g. Recettes : ${Object.entries(fiabs).map(([k, n]) => `${n} ${k}`).join(', ')}.`,
  '',
  'officielle = recette IBA ; sourcée = doses lues sur une source citée.',
  '',
  '| Boisson | Aussi appelé | Recette | Glucides | Fiabilité | Source |',
  '|---|---|---|---|---|---|',
  ...rows,
  '',
  '## Ingrédients sans valeur fiable',
  '',
  ...[...manquants].sort((a, b) => b[1] - a[1]).map(([k, n]) => `- ${k} (${n} boisson${n > 1 ? 's' : ''})`),
  '',
  '## Sources des valeurs (g pour 100 g)',
  '',
  '| Ingrédient | g/100 | Source |', '|---|---|---|',
  ...Object.entries(T).map(([k, v]) => `| ${k} | ${v.g} | ${v.s} |`),
];
fs.writeFileSync(out, md.join('\n') + '\n');
// 3e argument : fichier de l'appli « code;nom;glucides_100g;boisson;alcool;portion_ml;variantes »
if (process.argv[4]) {
  const sansAcc = s => s.normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase().replace(/[^a-z0-9]+/g, ' ').trim();
  // Mots courants hors boisson : jamais seuls comme variante (« blanc de poulet », « mousse au chocolat »)
  const AMBIGU = new Set('blanc blanche blonde brune rouge rose jaune poire tomate demi grande triple champ coupe mousse chemical love lit illegal paradise momie alice alibi zone zero get ti jb rb cardinal cardinale casino coccinelle fenouil barbarie scandinave fantasia halloween sombrero summit revolver poudreuse taureau epo viagra bmw tgv speciale jack parrain vento flai zone'.split(' '));
  // Un surnom qui est le nom exact d'une autre boisson ne désigne que celle-ci (« desperados » → Desperados, pas Bière aromatisée)
  const noms = new Set(appli.map(b => sansAcc(b.nom)));
  const csv = ['code;nom;glucides_100g;boisson;alcool;portion_ml;variantes', ...appli.map((b, i) =>
    [900000 + i, b.nom, Math.round(b.g100 * 100) / 100, 1, b.alcool ? 1 : 0, Math.round(b.volume),
      [...new Set([b.nom, ...b.variantes.split('|')].map(sansAcc).filter(v => v && !AMBIGU.has(v.replace(/^(un verre de |verre de |un |une )/, "")) && (v === sansAcc(b.nom) || !noms.has(v))))].join('|')].join(';'))];
  fs.writeFileSync(process.argv[4], csv.join('\n') + '\n');
  console.log(`appli : ${appli.length} boissons -> ${process.argv[4]}`);
}
console.log(`${lignes.length} boissons, ${ok} calculées, ${manquants.size} ingrédients manquants`);
