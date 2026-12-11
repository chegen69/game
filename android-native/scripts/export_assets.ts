import fs from 'node:fs';
import path from 'node:path';
import { PERSIAN_LEXICON, normalizePersian } from '../../src/data/persianLexicon.ts';
import { CHAPTERS, TOTAL_LEVELS, getLevel } from '../../src/data/levelEngine.ts';
import { DAILY_PROVERBS, getWordMeaning } from '../../src/data/persianMeanings.ts';

const ASSETS_DIR = path.resolve(process.cwd(), 'android-native/app/src/main/assets');
fs.mkdirSync(ASSETS_DIR, { recursive: true });

// 1. Export full Persian lexicon (1,442 words)
const lexiconPayload = {
  version: 1,
  count: PERSIAN_LEXICON.length,
  words: PERSIAN_LEXICON.map((entry) => ({
    w: entry.word,
    n: entry.normalized,
    l: entry.length,
    t: entry.tier,
    c: entry.category,
  })),
};
fs.writeFileSync(
  path.join(ASSETS_DIR, 'lexicon.json'),
  JSON.stringify(lexiconPayload),
  'utf8'
);

// 2. Export specific curated meanings + daily proverbs
const GENERIC_FALLBACKS = new Set([
  'واژه‌ای اصیل از گنجینه لغات روزمره زبان فارسی',
  'واژه‌ای برگرفته از طبیعت، گیاهان، جانوران و پدیده‌های آسمان',
  'نام یا واژه‌ای مرتبط با شهرها، کوه‌ها و دیارهای ایران‌زمین',
  'واژه‌ای از فرهنگ، ادب، هنر و تاریخ کهن ایران',
  'واژه‌ای از دنیای میوه‌ها، ادویه‌ها و خوراک‌های ایرانی',
]);

const meaningsMap: Record<string, string> = {};
for (const entry of PERSIAN_LEXICON) {
  const info = getWordMeaning(entry.word, entry.category);
  if (!GENERIC_FALLBACKS.has(info.meaning)) {
    meaningsMap[normalizePersian(entry.word)] = info.meaning;
  }
}

const meaningsPayload = {
  version: 1,
  meanings: meaningsMap,
  proverbs: DAILY_PROVERBS,
};
fs.writeFileSync(
  path.join(ASSETS_DIR, 'meanings.json'),
  JSON.stringify(meaningsPayload),
  'utf8'
);

// 3. Export all 2,500 verified levels + 5 chapters cleanly
const exportedLevels = [];
for (let id = 1; id <= TOTAL_LEVELS; id++) {
  const lvl = getLevel(id);
  exportedLevels.push({
    id: lvl.id,
    c: lvl.chapterId,
    l: lvl.letters,
    a: lvl.answers,
    d: lvl.difficulty,
    s: lvl.difficultyScore,
    r: lvl.rewardCoins,
    cat: lvl.category,
    src: lvl.source,
  });
}

const levelsPayload = {
  version: 1,
  totalLevels: TOTAL_LEVELS,
  chapters: CHAPTERS,
  levels: exportedLevels,
};
fs.writeFileSync(
  path.join(ASSETS_DIR, 'levels_2500.json'),
  JSON.stringify(levelsPayload),
  'utf8'
);

console.log(
  `Exported ${PERSIAN_LEXICON.length} lexicon words, ${Object.keys(meaningsMap).length} word meanings, ${DAILY_PROVERBS.length} proverbs, and ${exportedLevels.length} levels to ${ASSETS_DIR}`
);
