import test from 'node:test';
import assert from 'node:assert/strict';
import {
  PERSIAN_WORD_SET,
  canFormWord,
  normalizePersian,
  splitPersianLetters,
  toPersianDigits,
} from './persianLexicon';
import {
  TOTAL_LEVELS,
  evaluateSwipedWord,
  getDailyChallengeLevel,
  getLevel,
  registerLevelPack,
} from './levelEngine';

test('normalizes Arabic Kaf/Yeh, Alef Madda, and diacritics accurately', () => {
  assert.equal(normalizePersian('كِتَابُ'), 'کتاب');
  assert.equal(normalizePersian('شِيرْ'), 'شیر');
  assert.equal(normalizePersian('آسمان'), 'اسمان');
  assert.equal(normalizePersian('پائيز'), 'پاییز');
  assert.equal(toPersianDigits(258), '۲۵۸');
});

test('canFormWord respects exact letter multiset counts', () => {
  assert.equal(canFormWord('مار', ['م', 'ا', 'ر']), true);
  assert.equal(canFormWord('نان', ['ن', 'ا', 'ر']), false); // Needs two ن letters
  assert.equal(canFormWord('باران', ['ب', 'ا', 'ر', 'ا', 'ن']), true);
  assert.equal(canFormWord('کتاب', ['ك', 'ت', 'ا', 'ب']), true);
});

test('all 5000 levels generate rapidly with valid Persian dictionary words only', () => {
  const start = Date.now();
  assert.equal(TOTAL_LEVELS, 5000);

  for (let id = 1; id <= TOTAL_LEVELS; id++) {
    const lvl = getLevel(id);
    assert.equal(lvl.id, id);
    assert.ok(lvl.answers.length >= 3, `Level ${id} must have at least 3 answers`);
    assert.ok(lvl.letters.length >= 5 && lvl.letters.length <= 8, `Level ${id} wheel size valid`);

    for (let i = 0; i < lvl.answers.length; i++) {
      const ans = lvl.answers[i];
      assert.ok(
        PERSIAN_WORD_SET.has(normalizePersian(ans)),
        `Level ${id} answer "${ans}" must exist in verified Persian dictionary`
      );
      assert.ok(
        canFormWord(ans, lvl.letters),
        `Level ${id} answer "${ans}" must be formable from [${lvl.letters.join(',')}]`
      );
      assert.equal(lvl.answerLengths[i], splitPersianLetters(ans).length);
    }

    for (const bonus of lvl.bonusWords) {
      assert.ok(
        PERSIAN_WORD_SET.has(normalizePersian(bonus)),
        `Level ${id} bonus "${bonus}" must exist in verified Persian dictionary`
      );
      assert.ok(canFormWord(bonus, lvl.letters));
    }
  }

  const elapsedMs = Date.now() - start;
  assert.ok(elapsedMs < 8000, `Generating & checking 5000 levels took ${elapsedMs}ms`);
});

test('all 5000 levels contain only 4+ letter everyday answers, exclude rejected words, and never repeat back-to-back', () => {
  const BANNED = ['مست', 'نار', 'آه', 'اه', 'ید', 'مد', 'کیر', 'لخت', 'شراب', 'قمار', 'خمار', 'گور', 'حامل', 'شار', 'فام', 'خند', 'وان', 'کان', 'بان', 'تام', 'راد', 'یوز', 'بحر', 'عرش', 'موزه', 'هتل', 'ماشین', 'کیک', 'بودا', 'سام', 'زدن', 'کرد'];
  for (const w of BANNED) {
    assert.equal(PERSIAN_WORD_SET.has(normalizePersian(w)), false, `Banned word "${w}" must not exist in lexicon`);
  }

  let prevAnswers = new Set<string>();
  for (let id = 1; id <= TOTAL_LEVELS; id++) {
    const lvl = getLevel(id);
    const curAnswers = new Set<string>();
    for (let i = 0; i < lvl.answers.length; i++) {
      assert.ok(lvl.answerLengths[i] >= 4, `Level ${id} answer "${lvl.answers[i]}" must be at least 4 letters`);
      const norm = normalizePersian(lvl.answers[i]);
      assert.equal(prevAnswers.has(norm), false, `Level ${id} repeated "${lvl.answers[i]}" right after Level ${id - 1}`);
      curAnswers.add(norm);
    }
    prevAnswers = curAnswers;
  }
});

test('curated opening levels are 4+ letter answers and difficulty progresses cleanly to Level 4500', () => {
  let curatedCount = 0;
  for (let id = 1; id <= 40; id++) {
    if (getLevel(id).source === 'curated') curatedCount++;
  }
  assert.ok(curatedCount >= 20, `Expected >= 20 curated opening levels, got ${curatedCount}`);

  const l1 = getLevel(1);
  const l500 = getLevel(500);
  const l4500 = getLevel(4500);

  assert.equal(l1.difficulty, 'خیلی ساده');
  assert.ok(l1.letters.length >= 5, 'Opening wheel must be at least 5 letters');
  assert.ok(l1.answers.every((a) => [...a].length >= 4), 'Opening answers must be 4+ letters');
  assert.ok(l500.answers.length >= l1.answers.length);
  assert.ok(l4500.letters.length >= 7);
  assert.equal(l4500.difficulty, 'استادانه');
});

test('evaluateSwipedWord distinguishes required answers, bonus words, duplicates, and invalid words', () => {
  const lvl = getLevel(1);
  const firstAnswer = lvl.answers[0];

  const hit = evaluateSwipedWord(lvl, firstAnswer, [], []);
  assert.equal(hit.status, 'answer');

  const dup = evaluateSwipedWord(lvl, firstAnswer, [firstAnswer], []);
  assert.equal(dup.status, 'already_found');

  const invalid = evaluateSwipedWord(lvl, 'ضظط', [], []);
  assert.equal(invalid.status, 'invalid');

  if (lvl.bonusWords.length > 0) {
    const bonusHit = evaluateSwipedWord(lvl, lvl.bonusWords[0], [], []);
    assert.equal(bonusHit.status, 'bonus');
  }
});

test('daily challenge and external level pack registration work deterministically', () => {
  const d1 = getDailyChallengeLevel('2026-12-09');
  const d2 = getDailyChallengeLevel('2026-12-09');
  assert.deepEqual(d1.answers, d2.answers);
  assert.ok(d1.answers.length >= 3);

  const count = registerLevelPack({
    packId: 'test-pack',
    levels: [
      {
        id: 4999,
        chapterId: 5,
        letters: ['ب', 'ه', 'ا', 'ر', 'ه'],
        answers: ['بهار', 'بهره', 'کلمه_جعلی_نامعتبر'],
        answerLengths: [4, 4, 18],
        bonusWords: [],
        difficulty: 'استادانه',
        difficultyScore: 4999,
        rewardCoins: 10,
        category: 'nature',
        source: 'pack',
      },
    ],
  });
  assert.equal(count, 1);
  const loaded = getLevel(4999);
  assert.deepEqual(loaded.answers, ['بهار', 'بهره']);
});
