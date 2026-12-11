import {
  PERSIAN_LEXICON,
  PERSIAN_WORD_SET,
  type WordCategory,
  canFormWord,
  normalizePersian,
  splitPersianLetters,
  toPersianDigits,
} from './persianLexicon.ts';

export type DifficultyLabel = 'خیلی ساده' | 'ساده' | 'متوسط' | 'چالش‌برانگیز' | 'استادانه';

export interface LevelDefinition {
  id: number;
  chapterId: number;
  letters: string[];
  answers: string[];
  answerLengths: number[];
  bonusWords: string[];
  difficulty: DifficultyLabel;
  difficultyScore: number;
  rewardCoins: number;
  category: WordCategory;
  source: 'curated' | 'generated' | 'pack';
}

export interface ChapterDefinition {
  id: number;
  title: string;
  subtitle: string;
  category: WordCategory;
  startLevel: number;
  endLevel: number;
  accentColor: string;
}

export interface LevelPackChunk {
  packId: string;
  levels: LevelDefinition[];
}

export const TOTAL_LEVELS = 5000;

export const CHAPTERS: ChapterDefinition[] = [
  {
    id: 1,
    title: 'سرزمین واژه‌ها',
    subtitle: 'آغاز سفر با واژه‌های آشنا و شیرین فارسی',
    category: 'general',
    startLevel: 1,
    endLevel: 200,
    accentColor: '#0FA3B1',
  },
  {
    id: 2,
    title: 'باغ طبیعت',
    subtitle: 'گل‌ها، فصل‌ها، پرندگان و زیبایی‌های ایران',
    category: 'nature',
    startLevel: 201,
    endLevel: 1000,
    accentColor: '#16A34A',
  },
  {
    id: 3,
    title: 'شهرهای ایران',
    subtitle: 'سفر به دیارهای کهن و سرزمین‌های پرآوازه',
    category: 'cities',
    startLevel: 1001,
    endLevel: 2000,
    accentColor: '#0284C7',
  },
  {
    id: 4,
    title: 'گنجینه تاریخ',
    subtitle: 'ادبیات، فرهنگ، هنر و حکمت ایران‌زمین',
    category: 'history',
    startLevel: 2001,
    endLevel: 3500,
    accentColor: '#D97706',
  },
  {
    id: 5,
    title: 'دنیای خوراکی‌ها',
    subtitle: 'میوه‌ها، ادویه‌ها و خوراک‌های اصیل ایرانی',
    category: 'food',
    startLevel: 3501,
    endLevel: 5000,
    accentColor: '#E11D48',
  },
];

// Fast 32-bit character presence mask for O(1) dictionary pre-filtering
const PERSIAN_ALPHABET_INDEX = new Map<string, number>();
const CORE_CHARS = Array.from('ابپتثجچحخدذرزژسشصضطظعغفقکگلمنوهی');
CORE_CHARS.forEach((ch, idx) => PERSIAN_ALPHABET_INDEX.set(ch, idx));

function computeBitmask(normalized: string): number {
  let mask = 0;
  for (const ch of normalized) {
    const bit = PERSIAN_ALPHABET_INDEX.get(ch);
    if (bit !== undefined) {
      mask |= 1 << bit;
    }
  }
  return mask;
}

interface IndexedLexiconWord {
  word: string;
  normalized: string;
  length: number;
  tier: 1 | 2 | 3 | 4 | 5;
  category: WordCategory;
  mask: number;
  counts: Map<string, number>;
}

function buildCharCounts(normalized: string): Map<string, number> {
  const m = new Map<string, number>();
  for (const ch of normalized) {
    m.set(ch, (m.get(ch) ?? 0) + 1);
  }
  return m;
}

const INDEXED_WORDS: IndexedLexiconWord[] = PERSIAN_LEXICON.map((entry) => ({
  ...entry,
  mask: computeBitmask(entry.normalized),
  counts: buildCharCounts(entry.normalized),
}));

function findAllFormableWords(letters: string[]): IndexedLexiconWord[] {
  const normLetters = letters.map((l) => normalizePersian(l)).filter(Boolean);
  let wheelMask = 0;
  const wheelCounts = new Map<string, number>();
  for (const ch of normLetters) {
    const bit = PERSIAN_ALPHABET_INDEX.get(ch);
    if (bit !== undefined) wheelMask |= 1 << bit;
    wheelCounts.set(ch, (wheelCounts.get(ch) ?? 0) + 1);
  }

  const matches: IndexedLexiconWord[] = [];
  for (const entry of INDEXED_WORDS) {
    if (entry.length > normLetters.length) continue;
    if ((entry.mask & ~wheelMask) !== 0) continue;

    let ok = true;
    for (const [ch, needed] of entry.counts.entries()) {
      if ((wheelCounts.get(ch) ?? 0) < needed) {
        ok = false;
        break;
      }
    }
    if (ok) matches.push(entry);
  }
  return matches;
}

// Handcrafted opening levels (Levels 1-80): wholesome 3+ letter everyday Iranian words with generous spacing
interface CuratedSeed {
  letters: string[];
  answers: string[];
  category?: WordCategory;
}

// Handcrafted opening levels: verified 5-6 letter wheels whose answers are all >= 4 letters
// Handcrafted opening levels: verified 5-6 letter wheels whose answers are all >= 4 letters
const CURATED_SEEDS: CuratedSeed[] = [
  { letters: ['ا', 'ا', 'ا', 'ب', 'د', 'م', 'ن'], answers: ['آباد', 'آبان', 'امان', 'دامن', 'دانا', 'بادام', 'آبادان'], category: 'cities' },
  { letters: ['ا', 'ا', 'ب', 'ر', 'ش', 'م'], answers: ['آرام', 'آمار', 'بارش', 'شمار', 'مربا', 'آبشار', 'آرامش'], category: 'nature' },
  { letters: ['ا', 'ب', 'د', 'ل', 'م', 'و', 'ی'], answers: ['امید', 'لیمو', 'مایل', 'یلدا', 'لوبیا', 'میلاد', 'آبلیمو'], category: 'food' },
  { letters: ['ا', 'ت', 'س', 'م', 'ن', 'ی'], answers: ['تماس', 'ماست', 'نسیم', 'نیما', 'آستین', 'سینما', 'یاسمن'], category: 'general' },
  { letters: ['ا', 'ز', 'ش', 'پ', 'ک', 'ی'], answers: ['آشپز', 'پاکی', 'پزشک', 'پیاز', 'کاشی', 'آشپزی', 'پزشکی'], category: 'food' },
  { letters: ['ا', 'ا', 'ر', 'ش', 'ن', 'ک'], answers: ['آشنا', 'اراک', 'انار', 'شکار', 'کنار', 'آشکار', 'کاشان'], category: 'general' },
  { letters: ['ا', 'د', 'ش', 'ن', 'و', 'ی'], answers: ['دانش', 'دنیا', 'شادی', 'شاید', 'نوید', 'آویشن', 'دیوان'], category: 'nature' },
  { letters: ['ا', 'ر', 'م', 'ه', 'ه', 'و', 'ی'], answers: ['امیر', 'رویا', 'ماهی', 'مهره', 'میوه', 'ارومیه', 'همراهی'], category: 'cities' },
  { letters: ['ا', 'د', 'د', 'ر', 'ن', 'و'], answers: ['اردو', 'دارو', 'درود', 'درون', 'روان', 'نوار', 'اروند'], category: 'cities' },
  { letters: ['ا', 'د', 'د', 'ر', 'ه', 'ک', 'ی'], answers: ['اردک', 'دریا', 'دیار', 'دیده', 'کارد', 'دیدار', 'ارکیده'], category: 'nature' },
  { letters: ['ا', 'ا', 'ت', 'خ', 'د', 'ر', 'ف'], answers: ['افرا', 'دختر', 'درخت', 'دفتر', 'فراخ', 'فردا', 'افتخار'], category: 'general' },
  { letters: ['ا', 'ت', 'ز', 'ن', 'ه', 'گ', 'ی'], answers: ['آهنگ', 'آینه', 'تازه', 'نگاه', 'نیاز', 'تازگی', 'انگیزه'], category: 'general' },
  { letters: ['ا', 'ب', 'ب', 'ر', 'س', 'ل', 'ن'], answers: ['بابل', 'رباب', 'سراب', 'سنبل', 'لباس', 'سبلان', 'بابلسر'], category: 'cities' },
  { letters: ['ا', 'ب', 'ب', 'ش', 'ه', 'و', 'ک'], answers: ['آبکش', 'شکوه', 'کاهو', 'کاوش', 'کاوه', 'کباب', 'باشکوه'], category: 'general' },
  { letters: ['خ', 'د', 'ر', 'ش', 'م', 'و', 'ی'], answers: ['خرید', 'خمیر', 'خورش', 'خویش', 'رویش', 'مدیر', 'خورشید'], category: 'nature' },
  { letters: ['ا', 'ح', 'خ', 'ش', 'ل', 'م', 'و'], answers: ['حلوا', 'شامل', 'شمال', 'لواش', 'خاموش', 'شاملو', 'خوشحال'], category: 'general' },
  { letters: ['ا', 'د', 'س', 'ه', 'پ', 'ی'], answers: ['ساده', 'سایه', 'سپاه', 'سپید', 'سیاه', 'پیدا', 'سپیده'], category: 'nature' },
  { letters: ['ا', 'د', 'ف', 'ل', 'ن', 'ه', 'و'], answers: ['دانه', 'لانه', 'نهاد', 'نهال', 'الوند', 'فولاد', 'فالوده'], category: 'food' },
  { letters: ['د', 'ر', 'س', 'ف', 'ه', 'و', 'ی'], answers: ['رسید', 'سرود', 'سفره', 'سفید', 'سفیر', 'فرود', 'فردوسی'], category: 'history' },
  { letters: ['ا', 'ب', 'ر', 'ن', 'ن', 'گ', 'ی'], answers: ['برای', 'بینا', 'نگین', 'گران', 'رنگین', 'نارنگی', 'نگارین'], category: 'food' },
  { letters: ['ا', 'ت', 'خ', 'ش', 'م', 'ن', 'ه'], answers: ['خاتم', 'خامه', 'خانه', 'شاخه', 'شانه', 'هشتم', 'هخامنش'], category: 'history' },
  { letters: ['ا', 'ب', 'ت', 'س', 'ن', 'و', 'ک'], answers: ['بانو', 'تنبک', 'توان', 'ستون', 'کتاب', 'بوستان'], category: 'nature' },
  { letters: ['ا', 'ت', 'خ', 'ر', 'س', 'ی'], answers: ['اسیر', 'خیار', 'راست', 'ساری', 'سرای', 'تاریخ'], category: 'history' },
  { letters: ['ر', 'ز', 'ف', 'ن', 'ه', 'و', 'ی'], answers: ['زرین', 'زیره', 'فرنی', 'هنوز', 'وزیر', 'فیروزه'], category: 'history' },
];

// External pack registry for manually reviewed JSON level packs
const REGISTERED_PACK_LEVELS = new Map<number, LevelDefinition>();

export function registerLevelPack(pack: LevelPackChunk): number {
  let count = 0;
  for (const lvl of pack.levels) {
    const validAnswers = lvl.answers.filter(
      (ans) =>
        normalizePersian(ans).length >= 3 &&
        PERSIAN_WORD_SET.has(normalizePersian(ans)) &&
        canFormWord(ans, lvl.letters)
    );
    if (validAnswers.length >= 2) {
      REGISTERED_PACK_LEVELS.set(lvl.id, {
        ...lvl,
        answers: validAnswers,
        answerLengths: validAnswers.map((a) => splitPersianLetters(a).length),
        source: 'pack',
      });
      count += 1;
    }
  }
  return count;
}

export function getChapterForLevel(levelId: number): ChapterDefinition {
  const found = CHAPTERS.find((c) => levelId >= c.startLevel && levelId <= c.endLevel);
  return found ?? CHAPTERS[CHAPTERS.length - 1];
}

function getDifficultyForLevel(levelId: number): DifficultyLabel {
  if (levelId <= 40) return 'خیلی ساده';
  if (levelId <= 200) return 'ساده';
  if (levelId <= 700) return 'متوسط';
  if (levelId <= 1500) return 'چالش‌برانگیز';
  return 'استادانه';
}

function computeRewardCoins(_levelId: number, _answerCount: number): number {
  // Fixed reward per first-clear (player balance tuning): every level grants exactly 10 coins
  return 10;
}

// Deterministic seeded PRNG (Mulberry32) so level generation & shuffles are repeatable
function mulberry32(seed: number) {
  let t = seed >>> 0;
  return () => {
    t += 0x6d2b79f5;
    let r = Math.imul(t ^ (t >>> 15), 1 | t);
    r ^= r + Math.imul(r ^ (r >>> 7), 61 | r);
    return ((r ^ (r >>> 14)) >>> 0) / 4294967296;
  };
}

function deterministicShuffle<T>(arr: T[], seed: number): T[] {
  const copy = [...arr];
  const rand = mulberry32(seed);
  for (let i = copy.length - 1; i > 0; i--) {
    const j = Math.floor(rand() * (i + 1));
    [copy[i], copy[j]] = [copy[j], copy[i]];
  }
  return copy;
}

interface CandidatePuzzle {
  letters: string[];
  signature: string;
  matches: IndexedLexiconWord[];
  threePlusMatches: IndexedLexiconWord[];
  score: number;
  category: WordCategory;
}

let CACHED_LEVEL_TABLE: LevelDefinition[] | null = null;

function buildVerifiedLevelTable(): LevelDefinition[] {
  if (CACHED_LEVEL_TABLE) return CACHED_LEVEL_TABLE;

  const levels: LevelDefinition[] = [];
  const usedSignatures = new Map<string, number>();
  const wordLastUsedAtLevel = new Map<string, number>();
  const wordUseCount = new Map<string, number>();
  const usedAnswerSets = new Set<string>();

  const recordAnswers = (levelId: number, norms: string[]) => {
    for (const norm of norms) {
      wordLastUsedAtLevel.set(norm, levelId);
      wordUseCount.set(norm, (wordUseCount.get(norm) ?? 0) + 1);
    }
    const answerSetKey = [...norms].sort().join('|');
    usedAnswerSets.add(answerSetKey);
  };

  // 1. Build curated levels 1..CURATED_SEEDS.length (strictly 4+ letter everyday answers)
  CURATED_SEEDS.forEach((seed, idx) => {
    const levelId = idx + 1;
    const chapter = getChapterForLevel(levelId);
    const allMatches = findAllFormableWords(seed.letters);
    const matchByNorm = new Map(allMatches.map((m) => [m.normalized, m]));

    const validAnswers: string[] = [];
    const seenAns = new Set<string>();
    const maxAnswers = levelId <= 10 ? 4 : levelId <= 20 ? 5 : 6;
    for (const ans of seed.answers) {
      const norm = normalizePersian(ans);
      const entry = matchByNorm.get(norm);
      if (entry && entry.length >= 4 && !seenAns.has(norm) && validAnswers.length < maxAnswers) {
        seenAns.add(norm);
        validAnswers.push(entry.word);
      }
    }

    // Pad with non-recent 4+ letter words from the same wheel if needed
    if (validAnswers.length < 3) {
      const candidates = allMatches
        .filter((m) => m.length >= 4 && !seenAns.has(m.normalized))
        .sort((a, b) => {
          const useA = wordUseCount.get(a.normalized) ?? 0;
          const useB = wordUseCount.get(b.normalized) ?? 0;
          return useA - useB || a.length - b.length;
        });
      for (const m of candidates) {
        seenAns.add(m.normalized);
        validAnswers.push(m.word);
        if (validAnswers.length >= 4) break;
      }
    }

    validAnswers.sort((a, b) => splitPersianLetters(a).length - splitPersianLetters(b).length);
    const bonusWords = allMatches
      .filter((m) => !seenAns.has(m.normalized))
      .map((m) => m.word);

    const sig = [...seed.letters].map(normalizePersian).sort().join('');
    usedSignatures.set(sig, (usedSignatures.get(sig) ?? 0) + 1);
    recordAnswers(levelId, validAnswers.map(normalizePersian));

    levels.push({
      id: levelId,
      chapterId: chapter.id,
      letters: deterministicShuffle(seed.letters, levelId * 977 + 13),
      answers: validAnswers,
      answerLengths: validAnswers.map((a) => splitPersianLetters(a).length),
      bonusWords,
      difficulty: getDifficultyForLevel(levelId),
      difficultyScore: levelId,
      rewardCoins: computeRewardCoins(levelId, validAnswers.length),
      category: seed.category ?? chapter.category,
      source: 'curated',
    });
  });

  // 2. Build large pool of verified Persian word-combination puzzles (all with >= 3 four-plus-letter matches)
  const EXTRA_LETTERS = ['ا', 'ر', 'ن', 'م', 'س', 'د', 'ی', 'و', 'ت', 'ب', 'ک', 'ل', 'ه', 'ش', 'پ', 'ز', 'گ', 'خ', 'ج', 'چ'];
  const candidateMap = new Map<string, CandidatePuzzle>();

  const registerCandidate = (rawLetters: string[], preferredCat: WordCategory) => {
    const cleanLetters = rawLetters.map((c) => (c === 'آ' ? 'ا' : c));
    if (cleanLetters.length < 5 || cleanLetters.length > 8) return;
    const sig = [...cleanLetters].map(normalizePersian).sort().join('');
    if (candidateMap.has(sig)) return;

    const matches = findAllFormableWords(cleanLetters);
    const threePlus = matches.filter((m) => m.length >= 4);
    if (threePlus.length < 3) return;

    const avgLen = threePlus.reduce((acc, m) => acc + m.length, 0) / threePlus.length;
    const avgTier = threePlus.reduce((acc, m) => acc + m.tier, 0) / threePlus.length;
    const score =
      cleanLetters.length * 100 +
      Math.round(avgLen * 25) +
      Math.round(avgTier * 30) +
      Math.min(40, threePlus.length * 3);

    candidateMap.set(sig, {
      letters: cleanLetters,
      signature: sig,
      matches,
      threePlusMatches: threePlus,
      score,
      category: preferredCat,
    });
  };

  // Pass A: Direct 4-7 letter words + single-letter extensions across all categories
  for (const base of INDEXED_WORDS) {
    if (base.length < 4 || base.length > 7) continue;
    const baseChars = splitPersianLetters(base.word);
    if (base.length >= 5) {
      registerCandidate(baseChars, base.category);
    }
    for (let i = 0; i < EXTRA_LETTERS.length; i++) {
      if (candidateMap.size >= 7000) break;
      const ext = EXTRA_LETTERS[i];
      if (baseChars.length + 1 <= 8) {
        registerCandidate([...baseChars, ext], base.category);
      }
    }
    if (candidateMap.size >= 7000) break;
  }

  // Pass B: Additional two-letter extensions if pool needs padding
  if (candidateMap.size < 5500) {
    for (const base of INDEXED_WORDS) {
      if (base.length < 4 || base.length > 6) continue;
      const baseChars = splitPersianLetters(base.word);
      for (let i = 0; i < EXTRA_LETTERS.length; i += 2) {
        for (let j = i + 1; j < EXTRA_LETTERS.length; j += 3) {
          if (candidateMap.size >= 7000) break;
          if (baseChars.length + 2 <= 8) {
            registerCandidate([...baseChars, EXTRA_LETTERS[i], EXTRA_LETTERS[j]], base.category);
          }
        }
        if (candidateMap.size >= 7000) break;
      }
      if (candidateMap.size >= 7000) break;
    }
  }

  const sortedCandidates = Array.from(candidateMap.values()).sort((a, b) => a.score - b.score);
  const higherTierCandidates = sortedCandidates.filter((c) => c.letters.length >= 6);
  const expertCandidates = sortedCandidates.filter((c) => c.letters.length >= 7);

  const COOLDOWN_WINDOW = 24;

  // Fill remaining levels (CURATED_SEEDS.length + 1 .. TOTAL_LEVELS) with fast anti-repeat scoring
  const generatedStartId = CURATED_SEEDS.length + 1;
  while (levels.length < TOTAL_LEVELS && sortedCandidates.length > 0) {
    const levelId = levels.length + 1;
    const chapter = getChapterForLevel(levelId);

    const progressRatio = (levelId - generatedStartId) / Math.max(1, TOTAL_LEVELS - generatedStartId);
    const pool =
      levelId >= 3600 && expertCandidates.length > 0
        ? expertCandidates
        : levelId >= 1200 && higherTierCandidates.length > 0
        ? higherTierCandidates
        : sortedCandidates;
    const bandIdx = Math.min(pool.length - 1, Math.floor(progressRatio * pool.length));

    const minCount = levelId <= 150 ? 3 : levelId <= 500 ? 4 : levelId <= 1500 ? 5 : 5;
    const maxCount = levelId <= 150 ? 4 : levelId <= 500 ? 5 : levelId <= 1500 ? 6 : 7;

    let bestCandidate: CandidatePuzzle = pool[bandIdx];
    let bestAnswers: IndexedLexiconWord[] = [];
    let bestPenalty = Infinity;

    const scanLimit = Math.min(pool.length, 140);
    for (let offset = 0; offset < scanLimit; offset++) {
      // Spread out from bandIdx so higher-level ends don't stall on the same small tail
      const idx = (bandIdx + offset * 7) % pool.length;
      const cand = pool[idx];
      const sigUses = usedSignatures.get(cand.signature) ?? 0;

      // Fast O(n) partitioning: fresh unused words -> cooled-down words -> recent words (never gap<=1 if avoidable)
      const fresh: IndexedLexiconWord[] = [];
      const cooled: IndexedLexiconWord[] = [];
      const recent: IndexedLexiconWord[] = [];
      const adj: IndexedLexiconWord[] = [];

      for (const w of cand.threePlusMatches) {
        const last = wordLastUsedAtLevel.get(w.normalized) ?? -9999;
        const gap = levelId - last;
        if (gap <= 2) {
          adj.push(w);
        } else if (gap <= COOLDOWN_WINDOW) {
          recent.push(w);
        } else if ((wordUseCount.get(w.normalized) ?? 0) === 0) {
          fresh.push(w);
        } else {
          cooled.push(w);
        }
      }

      const targetCount = Math.min(
        cand.threePlusMatches.length,
        Math.max(minCount, Math.min(maxCount, cand.threePlusMatches.length))
      );

      // Prefer candidates that don't have to dip into adj or recent
      const picked = [...fresh, ...cooled, ...recent, ...adj].slice(0, targetCount);
      const answerSetKey = picked
        .map((p) => p.normalized)
        .sort()
        .join('|');

      let penalty = sigUses * 90 + (usedAnswerSets.has(answerSetKey) ? 20000 : 0);
      if (cand.category === chapter.category) penalty -= 15;

      for (const w of picked) {
        const last = wordLastUsedAtLevel.get(w.normalized) ?? -9999;
        const gap = levelId - last;
        if (gap <= 1) penalty += 500000;
        else if (gap <= 5) penalty += 2500;
        else if (gap <= COOLDOWN_WINDOW) penalty += (COOLDOWN_WINDOW - gap) * 40;
        penalty += (wordUseCount.get(w.normalized) ?? 0) * 14;
      }

      if (penalty < bestPenalty) {
        bestPenalty = penalty;
        bestCandidate = cand;
        bestAnswers = picked;
        if (penalty <= 10) break;
      }
    }

    if (bestAnswers.length === 0) {
      const targetCount = Math.min(bestCandidate.threePlusMatches.length, minCount);
      bestAnswers = bestCandidate.threePlusMatches.slice(0, targetCount);
    }

    bestAnswers.sort((a, b) => a.length - b.length || a.word.localeCompare(b.word, 'fa'));

    usedSignatures.set(
      bestCandidate.signature,
      (usedSignatures.get(bestCandidate.signature) ?? 0) + 1
    );
    recordAnswers(
      levelId,
      bestAnswers.map((a) => a.normalized)
    );

    const answerNorms = new Set(bestAnswers.map((a) => a.normalized));
    const bonusWords = bestCandidate.matches
      .filter((m) => !answerNorms.has(m.normalized))
      .map((m) => m.word);

    levels.push({
      id: levelId,
      chapterId: chapter.id,
      letters: deterministicShuffle(bestCandidate.letters, levelId * 2111 + 7),
      answers: bestAnswers.map((a) => a.word),
      answerLengths: bestAnswers.map((a) => splitPersianLetters(a.word).length),
      bonusWords,
      difficulty: getDifficultyForLevel(levelId),
      difficultyScore: bestCandidate.score,
      rewardCoins: computeRewardCoins(levelId, bestAnswers.length),
      category: bestCandidate.category,
      source: 'generated',
    });
  }

  CACHED_LEVEL_TABLE = levels;
  return levels;
}

export function getLevel(levelId: number): LevelDefinition {
  const clamped = Math.max(1, Math.min(TOTAL_LEVELS, Math.floor(levelId)));
  const packOverride = REGISTERED_PACK_LEVELS.get(clamped);
  if (packOverride) return packOverride;

  const table = buildVerifiedLevelTable();
  return table[clamped - 1];
}

export function getLevelsRange(startId: number, count: number): LevelDefinition[] {
  const result: LevelDefinition[] = [];
  const end = Math.min(TOTAL_LEVELS, startId + count - 1);
  for (let id = Math.max(1, startId); id <= end; id++) {
    result.push(getLevel(id));
  }
  return result;
}

export function getDailyChallengeLevel(dateKey: string): LevelDefinition {
  let hash = 2166136261;
  for (let i = 0; i < dateKey.length; i++) {
    hash ^= dateKey.charCodeAt(i);
    hash = Math.imul(hash, 16777619);
  }
  const index = 500 + (Math.abs(hash) % 1500);
  const base = getLevel(index);
  return {
    ...base,
    id: 9000 + (Math.abs(hash) % 999),
    rewardCoins: 65,
  };
}

export type WordCheckOutcome =
  | { status: 'answer'; matchedWord: string; answerIndex: number }
  | { status: 'already_found'; matchedWord: string }
  | { status: 'bonus'; matchedWord: string }
  | { status: 'already_bonus'; matchedWord: string }
  | { status: 'invalid' };

/**
 * Validates a swiped Persian word against the level's required answers and valid Persian lexicon.
 */
export function evaluateSwipedWord(
  level: LevelDefinition,
  rawWord: string,
  foundAnswers: string[],
  foundBonusWords: string[]
): WordCheckOutcome {
  const norm = normalizePersian(rawWord);
  if (norm.length < 2) return { status: 'invalid' };
  if (!canFormWord(norm, level.letters)) return { status: 'invalid' };

  const answerIndex = level.answers.findIndex((a) => normalizePersian(a) === norm);
  if (answerIndex !== -1) {
    const matchedWord = level.answers[answerIndex];
    const already = foundAnswers.some((f) => normalizePersian(f) === norm);
    if (already) {
      return { status: 'already_found', matchedWord };
    }
    return { status: 'answer', matchedWord, answerIndex };
  }

  const isBonus =
    level.bonusWords.some((b) => normalizePersian(b) === norm) || PERSIAN_WORD_SET.has(norm);
  if (isBonus) {
    const alreadyBonus = foundBonusWords.some((b) => normalizePersian(b) === norm);
    const displayBonus =
      level.bonusWords.find((b) => normalizePersian(b) === norm) ?? rawWord;
    if (alreadyBonus) {
      return { status: 'already_bonus', matchedWord: displayBonus };
    }
    return { status: 'bonus', matchedWord: displayBonus };
  }

  return { status: 'invalid' };
}

export function formatLevelTitle(levelId: number): string {
  return `مرحله ${toPersianDigits(levelId)}`;
}
