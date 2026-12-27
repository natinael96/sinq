// Vercel Serverless Function: Early Church Fathers Patristic Commentaries
//
// Proxies Catena Bible's tRPC API filtered strictly to 'EF' (Early Fathers —
// Church of Alexandria and Oriental Orthodox communion: St. John Chrysostom,
// St. Cyril of Alexandria, St. Athanasius, St. Basil, St. Gregory, etc.).
//
// 100% On-Demand: Zero local file bloat. Responses cached at the Vercel Edge for 7 days.

const https = require('https');

// LXX Psalm numbering to Masoretic numbering
const PSALM_TO_MASORETIC = [
  1, 2, 3, 4, 5, 6, 7, 8, 10, 11,
  12, 13, 14, 15, 16, 17, 18, 19, 20, 21,
  22, 23, 24, 25, 26, 27, 28, 29, 30, 31,
  32, 33, 34, 35, 36, 37, 38, 39, 40, 41,
  42, 43, 44, 45, 46, 47, 48, 49, 50, 51,
  52, 53, 54, 55, 56, 57, 58, 59, 60, 61,
  62, 63, 64, 65, 66, 67, 68, 69, 70, 71,
  72, 73, 74, 75, 76, 77, 78, 79, 80, 81,
  82, 83, 84, 85, 86, 87, 88, 89, 90, 91,
  92, 93, 94, 95, 96, 97, 98, 99, 100, 101,
  102, 103, 104, 105, 106, 107, 108, 109, 110, 111,
  112, 113, 114, 116, 116, 117, 118, 119, 120, 121,
  122, 123, 124, 125, 126, 127, 128, 129, 130, 131,
  132, 133, 134, 135, 136, 137, 138, 139, 140, 141,
  142, 143, 144, 145, 146, 147, 147, 148, 149, 150
];

// Psalms the Septuagint joins or splits also shift verse numbers.
function toMasoretic(ch, vs) {
  switch (ch) {
    case 9: return vs <= 20 ? [9, vs] : [10, vs - 20];
    case 113: return vs <= 8 ? [114, vs] : [115, vs - 8];
    case 114: return [116, vs];
    case 115: return [116, vs + 9];
    case 146: return [147, vs];
    case 147: return [147, vs + 11];
    default: return [PSALM_TO_MASORETIC[ch - 1] || ch, vs];
  }
}

const SLUG_TO_KEY = {
  // Pentateuch & Historical
  genesis: 'gn', exodus: 'ex', leviticus: 'lv', numbers: 'nm', deuteronomy: 'dt',
  joshua: 'jo', judges: 'jgs', ruth: 'ru', '1-samuel': '1sm', '2-samuel': '2sm',
  '1-kings': '1kgs', '2-kings': '2kgs', '1-chronicles': '1chr', '2-chronicles': '2chr',
  ezra: 'ezr', nehemiah: 'neh', esther: 'est', job: 'jb', psalms: 'ps',
  proverbs: 'prv', ecclesiastes: 'eccl', 'song-of-solomon': 'sg',
  // Major & Minor Prophets
  isaiah: 'is', jeremiah: 'jer', lamentations: 'lam', ezekiel: 'ez', daniel: 'dn',
  hosea: 'hos', joel: 'jl', amos: 'am', obadiah: 'ob', jonah: 'jon',
  micah: 'mi', nahum: 'na', habakkuk: 'hb', zephaniah: 'zep', haggai: 'hg',
  zechariah: 'zec', malachi: 'mal',
  // Deuterocanonical on Catena
  tobit: 'tb', judith: 'jdt', wisdom: 'ws', sirach: 'sir', baruch: 'bar',
  '1-maccabees': '1mc', '2-maccabees': '2mc',
  // New Testament
  matthew: 'mt', mark: 'mk', luke: 'lk', john: 'jn', acts: 'acts',
  romans: 'rom', '1-corinthians': '1cor', '2-corinthians': '2cor',
  galatians: 'gal', ephesians: 'eph', philippians: 'phil', colossians: 'col',
  '1-thessalonians': '1thes', '2-thessalonians': '2thes',
  '1-timothy': '1tm', '2-timothy': '2tm', titus: 'ti', philemon: 'phlm',
  hebrews: 'heb', james: 'jas', '1-peter': '1pt', '2-peter': '2pt',
  '1-john': '1jn', '2-john': '2jn', '3-john': '3jn', jude: 'jude', revelation: 'rv'
};

function cleanText(text) {
  if (!text) return '';
  return text
    .replace(/<note[^>]*>.*?<\/note>/gs, '')
    .replace(/<[^>]+>/g, '')
    .replace(/\s+/g, ' ')
    .trim();
}

function fetchFromCatena(bookKey, chapter, verse) {
  function tryFetch(retriesLeft) {
    return new Promise((resolve, reject) => {
      const params = {
        bookKey,
        chapter,
        verse,
        traditions: ['EF']
      };
      const enc = encodeURIComponent(JSON.stringify(params));
      const url = `https://catenabible.com/api/catena/trpc/verse.commentaries?input=${enc}`;

      const req = https.get(url, {
        headers: {
          'User-Agent': 'Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36',
          'Accept': 'application/json'
        },
        timeout: 15000
      }, (res) => {
        let data = '';
        res.on('data', chunk => data += chunk);
        res.on('end', () => {
          try {
            const json = JSON.parse(data);
            const raw = json.result?.data?.commentaries || [];
            const commentaries = raw.map(item => {
              const f = item.father || {};
              const b = item.book || {};
              const v = item.volume || {};
              return {
                author: f.name || 'Early Church Father',
                abbreviation: f.abbreviation || '',
                dates: (f.year_born || f.year_reposed) ? `${f.year_born || '?'}-${f.year_reposed || '?'} AD` : 'Patristic Era',
                source: b.title || v.title || '',
                text: cleanText(item.commentary || '')
              };
            }).filter(c => c.text.length > 0);
            resolve(commentaries);
          } catch (e) {
            if (retriesLeft > 0) {
              tryFetch(retriesLeft - 1).then(resolve).catch(reject);
            } else {
              reject(new Error('Invalid response from commentary service'));
            }
          }
        });
      });

        req.on('error', (err) => {
          if (retriesLeft > 0) {
            tryFetch(retriesLeft - 1).then(resolve).catch(reject);
          } else {
            reject(err);
          }
        });

        req.on('timeout', () => {
          req.destroy();
          if (retriesLeft > 0) {
            tryFetch(retriesLeft - 1).then(resolve).catch(reject);
          } else {
            reject(new Error('Commentary service timed out'));
          }
        });
    });
  }

  return tryFetch(1); // 1 retry on timeout or network error
}

module.exports = async function handler(req, res) {
  res.setHeader('Access-Control-Allow-Origin', '*');
  res.setHeader('Access-Control-Allow-Methods', 'GET, OPTIONS');
  res.setHeader('Access-Control-Allow-Headers', 'Content-Type');

  if (req.method === 'OPTIONS') {
    return res.status(200).end();
  }

  const { book, chapter, verse } = req.query;
  if (!book || !chapter || !verse) {
    return res.status(400).json({ ok: false, error: 'Missing book, chapter, or verse' });
  }

  const bookSlug = String(book).toLowerCase().trim();
  const chNum = parseInt(chapter, 10);
  const vsNum = parseInt(verse, 10);

  if (isNaN(chNum) || isNaN(vsNum) || chNum < 1 || vsNum < 1) {
    return res.status(400).json({ ok: false, error: 'Invalid chapter or verse' });
  }

  const bookKey = SLUG_TO_KEY[bookSlug] || bookSlug;
  const [srcCh, srcVs] = bookKey === 'ps' ? toMasoretic(chNum, vsNum) : [chNum, vsNum];

  try {
    const commentaries = await fetchFromCatena(bookKey, srcCh, srcVs);
    
    // Cache at the Vercel Edge for 7 days (604,800 seconds)
    res.setHeader('Cache-Control', 'public, max-age=86400, s-maxage=604800, stale-while-revalidate=86400');
    
    return res.status(200).json({
      ok: true,
      source: 'catena_ef',
      book: bookSlug,
      bookKey,
      chapter: chNum,
      verse: vsNum,
      commentaries
    });
  } catch (err) {
    return res.status(502).json({
      ok: false,
      error: 'Upstream gateway failure',
      message: err.message
    });
  }
};
