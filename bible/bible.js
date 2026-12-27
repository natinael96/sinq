// Sinq Bible Reader & Early Church Fathers Patristic Commentary Logic
// Impeccable Craft · 100% On-Demand Catena API Proxy

(function() {
  'use strict';

  // State
  let canon = [];
  let currentBook = null;
  let currentChapter = 1;
  let currentMode = 'amharic'; // 'amharic', 'english', 'parallel'
  let amharicBookData = null;
  let englishBookData = null;
  let activeRow = null;          // index into `verses` of the open verse
  let verses = [];               // merged verses of the current chapter
  let commentaryClosed = false;  // reader explicitly hid the panel
  let loadToken = 0;             // guards against out-of-order chapter loads
  let commentaryToken = 0;       // guards against out-of-order commentary responses
  const bookCache = new Map();

  // Listed in the canon, but neither edition has text for them yet.
  const NO_TEXT = new Set([
    '55-admonition.json', '95-jeremys-letter.json', '96-1-esdras.json',
    '97-2-esdras.json', '98-1-maccabees-greek.json', '99-2-maccabees-greek.json'
  ]);
  let currentFontSize = 1.15; // rem

  // DOM Elements
  const bookSelect = document.getElementById('bookSelect');
  const chapterSelect = document.getElementById('chapterSelect');
  const prevChapterBtn = document.getElementById('prevChapterBtn');
  const nextChapterBtn = document.getElementById('nextChapterBtn');
  const bottomPrevChapterBtn = document.getElementById('bottomPrevChapterBtn');
  const bottomNextChapterBtn = document.getElementById('bottomNextChapterBtn');
  const chapterTitle = document.getElementById('chapterTitle');
  const chapterSubtitle = document.getElementById('chapterSubtitle');
  const chapterBadge = document.getElementById('chapterBadge');
  const versesList = document.getElementById('versesList');
  const themeToggle = document.getElementById('themeToggle');
  const fontSizeDecBtn = document.getElementById('fontSizeDecBtn');
  const fontSizeIncBtn = document.getElementById('fontSizeIncBtn');

  // Commentary Panel Elements
  const commentaryPanel = document.getElementById('commentaryPanel');
  const commentaryBackdrop = document.getElementById('commentaryBackdrop');
  const closeCommentaryBtn = document.getElementById('closeCommentaryBtn');
  const commentaryVerseRef = document.getElementById('commentaryVerseRef');
  const commentaryVersePreview = document.getElementById('commentaryVersePreview');
  const commentaryVerseEn = document.getElementById('commentaryVerseEn');
  const commentaryContent = document.getElementById('commentaryContent');

  // Mode Pills
  const pillAmharic = document.getElementById('pillAmharic');
  const pillEnglish = document.getElementById('pillEnglish');
  const pillParallel = document.getElementById('pillParallel');

  function escapeHtml(v) {
    return String(v == null ? '' : v).replace(/[&<>"']/g, c => (
      { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
  }

  const isDesktop = () => window.innerWidth >= 901;

  // Ge'ez Numeral Formatter
  function geezNumeral(n) {
    if (n < 1) return String(n);
    const ones = ['', '፩', '፪', '፫', '፬', '፭', '፮', '፯', '፰', '፱'];
    const tens = ['', '፲', '፳', '፴', '፵', '፶', '፷', '፸', '፹', '፺'];

    if (n <= 10) return n === 10 ? '፲' : ones[n];
    if (n < 100) {
      const t = Math.floor(n / 10);
      const o = n % 10;
      return tens[t] + ones[o];
    }
    if (n === 100) return '፻';
    if (n < 1000) {
      const h = Math.floor(n / 100);
      const rem = n % 100;
      const hStr = h === 1 ? '፻' : ones[h] + '፻';
      if (rem === 0) return hStr;
      const t = Math.floor(rem / 10);
      const o = rem % 10;
      return hStr + tens[t] + ones[o];
    }
    return String(n);
  }

  // Initialize
  async function init() {
    setupTheme();
    setupFontSize();
    setupEventListeners();
    await loadCanon();
    
    // Check URL parameters for book/chapter
    const params = new URLSearchParams(window.location.search);
    const bookParam = params.get('b') || 'matthew';
    const chParam = Math.max(1, parseInt(params.get('c'), 10) || 1);
    const modeParam = params.get('m');
    if (modeParam && ['amharic', 'english', 'parallel'].includes(modeParam)) {
      setMode(modeParam);
    }

    const matched = canon.find(b => b.slug === bookParam || (b.file && b.file.includes(bookParam))) ||
                    canon.find(b => b.slug === 'matthew') ||
                    canon[0];
    if (matched) {
      currentBook = matched;
      bookSelect.value = matched.slug;
      await loadChapter(matched, chParam);
    }
  }

  function setupTheme() {
    if (themeToggle) {
      themeToggle.addEventListener('click', () => {
        const doc = document.documentElement;
        const cur = doc.getAttribute('data-theme') || (window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light');
        const next = cur === 'dark' ? 'light' : 'dark';
        doc.setAttribute('data-theme', next);
        try { localStorage.setItem('sinq-theme', next); } catch(e) {}
      });
    }
  }

  function setupFontSize() {
    try {
      const saved = parseFloat(localStorage.getItem('sinq-bible-font-size'));
      if (saved && saved >= 0.9 && saved <= 1.8) {
        currentFontSize = saved;
        applyFontSize();
      }
    } catch(e) {}

    if (fontSizeIncBtn) {
      fontSizeIncBtn.addEventListener('click', () => {
        if (currentFontSize < 1.6) {
          currentFontSize = Math.round((currentFontSize + 0.1) * 100) / 100;
          applyFontSize();
        }
      });
    }

    if (fontSizeDecBtn) {
      fontSizeDecBtn.addEventListener('click', () => {
        if (currentFontSize > 0.95) {
          currentFontSize = Math.round((currentFontSize - 0.1) * 100) / 100;
          applyFontSize();
        }
      });
    }
  }

  function applyFontSize() {
    document.documentElement.style.setProperty('--verse-font-size', `${currentFontSize}rem`);
    document.documentElement.style.setProperty('--en-verse-font-size', `${Math.max(0.88, currentFontSize - 0.12)}rem`);
    try { localStorage.setItem('sinq-bible-font-size', String(currentFontSize)); } catch(e) {}
  }

  function setupEventListeners() {
    bookSelect.addEventListener('change', async (e) => {
      const slug = e.target.value;
      const b = canon.find(x => x.slug === slug);
      if (b) {
        currentBook = b;
        await loadChapter(b, 1);
      }
    });

    chapterSelect.addEventListener('change', async (e) => {
      await loadChapter(currentBook, parseInt(e.target.value, 10) || 1);
    });

    const step = async (delta) => {
      const list = chapterNumbers();
      const target = list[list.indexOf(currentChapter) + delta];
      if (target === undefined) return;
      window.scrollTo({ top: 0, behavior: 'smooth' });
      await loadChapter(currentBook, target);
    };
    const goToPrev = () => step(-1);
    const goToNext = () => step(1);

    if (prevChapterBtn) prevChapterBtn.addEventListener('click', goToPrev);
    if (nextChapterBtn) nextChapterBtn.addEventListener('click', goToNext);
    if (bottomPrevChapterBtn) bottomPrevChapterBtn.addEventListener('click', goToPrev);
    if (bottomNextChapterBtn) bottomNextChapterBtn.addEventListener('click', goToNext);

    pillAmharic.addEventListener('click', () => setMode('amharic'));
    pillEnglish.addEventListener('click', () => setMode('english'));
    pillParallel.addEventListener('click', () => setMode('parallel'));

    const toggleCommentaryBtn = document.getElementById('toggleCommentaryBtn');
    if (toggleCommentaryBtn) {
      toggleCommentaryBtn.addEventListener('click', () => {
        const workspace = document.getElementById('bibleWorkspace');
        const isClosed = workspace ? workspace.classList.contains('commentary-closed') : true;
        if (isClosed) {
          openCommentary(activeRow || 0);
        } else {
          closeCommentary();
        }
      });
    }

    if (closeCommentaryBtn) {
      closeCommentaryBtn.addEventListener('click', closeCommentary);
    }
    if (commentaryBackdrop) {
      commentaryBackdrop.addEventListener('click', closeCommentary);
    }

    document.addEventListener('keydown', (e) => {
      if (e.key === 'Escape') {
        closeCommentary();
      } else if (!e.altKey && !e.ctrlKey && !e.metaKey && !e.shiftKey &&
                 !(e.target.closest && e.target.closest('select')) &&
                 (isDesktop() || !commentaryPanel.classList.contains('open'))) {
        if (e.key === 'ArrowLeft' && !prevChapterBtn.disabled) {
          goToPrev();
        } else if (e.key === 'ArrowRight' && !nextChapterBtn.disabled) {
          goToNext();
        }
      }
    });
  }

  function updateUrl() {
    if (!currentBook) return;
    const url = new URL(window.location.href);
    url.searchParams.set('b', currentBook.slug);
    url.searchParams.set('c', currentChapter);
    url.searchParams.set('m', currentMode);
    window.history.replaceState({}, '', url);
  }

  function setMode(mode) {
    currentMode = mode;
    pillAmharic.classList.toggle('active', mode === 'amharic');
    pillEnglish.classList.toggle('active', mode === 'english');
    pillParallel.classList.toggle('active', mode === 'parallel');
    
    document.body.classList.toggle('mode-english', mode === 'english');
    document.body.classList.toggle('mode-parallel', mode === 'parallel');
    
    // During init the mode is applied before any book is loaded.
    if (!amharicBookData && !englishBookData) return;
    updateUrl();
    renderCurrentVerses();
  }

  async function loadCanon() {
    // 1. Instant load from bundled script if available
    if (window.SINQ_CANON && Array.isArray(window.SINQ_CANON) && window.SINQ_CANON.length > 0) {
      canon = window.SINQ_CANON.filter(b => !NO_TEXT.has(b.file));
      populateBookDropdown(canon);
      return;
    }

    // 2. Fallback to the raw canon file
    try {
      const res = await fetch('/content/bible/canon.json');
      if (res.ok) {
        canon = (await res.json()).filter(b => !NO_TEXT.has(b.file));
        populateBookDropdown(canon);
      }
    } catch (e) {
      console.error('Failed to load canon:', e);
    }
  }

  function populateBookDropdown(books) {
    bookSelect.innerHTML = '';
    const groups = {
      'Pentateuch': 'ኦሪት (Pentateuch)',
      'Historical': 'ታሪክ (Historical)',
      'PoetryWisdom': 'መዝሙርና ጥበብ (Wisdom & Psalms)',
      'MajorProphet': 'ዐበይት ነቢያት (Major Prophets)',
      'MinorProphet': 'ደቂቀ ነቢያት (Minor Prophets)',
      'Gospel': 'ወንጌል (Gospels)',
      'Acts': 'የሐዋርያት ሥራ (Acts)',
      'PaulineEpistle': 'የጳውሎስ መልእክታት (Pauline Epistles)',
      'GeneralEpistle': 'መልእክታት (General Epistles)',
      'Revelation': 'ራእይ (Revelation)',
      'Deuterocanonical': 'አዋልድ መጻሕፍት (Deuterocanonical)'
    };

    const categorized = {};
    for (const b of books) {
      const sec = b.section || 'Deuterocanonical';
      if (!categorized[sec]) categorized[sec] = [];
      categorized[sec].push(b);
    }

    for (const [secKey, secLabel] of Object.entries(groups)) {
      if (!categorized[secKey]) continue;
      const optGroup = document.createElement('optgroup');
      optGroup.label = secLabel;
      for (const b of categorized[secKey]) {
        const opt = document.createElement('option');
        opt.value = b.slug;
        opt.textContent = b.name_am ? `${b.name_am} · ${b.name_en}` : `${b.name_en}`;
        optGroup.appendChild(opt);
      }
      bookSelect.appendChild(optGroup);
    }
  }

  // Real chapter numbers: some books (e.g. Ezra Sutuel) skip a few.
  function chapterNumbers() {
    const src = amharicBookData || englishBookData;
    return src ? src.chapters.map(c => c.n) : [];
  }

  function updateChapterDropdown() {
    chapterSelect.innerHTML = '';
    for (const n of chapterNumbers()) {
      const opt = document.createElement('option');
      opt.value = n;
      opt.textContent = `ምዕራፍ ${geezNumeral(n)} · Chapter ${n}`;
      chapterSelect.appendChild(opt);
    }
  }

  // Resolves to null when the edition lacks the book (404); throws on real failures.
  async function fetchEdition(edition, file) {
    const res = await fetch(`/content/bible/${edition}/books/${file}`);
    if (res.status === 404) return null;
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    return res.json();
  }

  async function loadBook(book) {
    if (book.slug === 'matthew' && window.SINQ_MATTHEW_AM && window.SINQ_MATTHEW_EN) {
      return { am: window.SINQ_MATTHEW_AM, en: window.SINQ_MATTHEW_EN };
    }
    if (bookCache.has(book.slug)) return bookCache.get(book.slug);
    const [am, en] = await Promise.all([
      fetchEdition('am-1980', book.file),
      fetchEdition('en-nkjv', book.file)
    ]);
    if (!am && !en) throw new Error('No text for this book');
    const data = { am, en };
    bookCache.set(book.slug, data);
    return data;
  }

  async function loadChapter(book, chapter) {
    const token = ++loadToken;
    commentaryToken++; // drop any commentary still in flight for the old chapter
    activeRow = null;

    if (book.slug !== 'matthew' && !bookCache.has(book.slug)) {
      versesList.innerHTML = `
        <div class="commentary-loading">
          <div class="spinner"></div>
          <span>ምዕራፉን በማዘጋጀት ላይ...</span>
        </div>`;
    }

    let data = null;
    try {
      data = await loadBook(book);
    } catch (e) {
      console.error('Failed to load book:', e);
    }
    if (token !== loadToken) return; // the reader has already moved on

    amharicBookData = data && data.am;
    englishBookData = data && data.en;

    const list = chapterNumbers();
    currentChapter = list.includes(chapter) ? chapter
      : (list.filter(n => n < chapter).pop() || list[0] || 1);
    updateChapterDropdown();
    chapterSelect.value = currentChapter;
    updateUrl();

    const pos = list.indexOf(currentChapter);
    const hasPrev = pos > 0;
    const hasNext = pos >= 0 && pos < list.length - 1;
    if (prevChapterBtn) prevChapterBtn.disabled = !hasPrev;
    if (nextChapterBtn) nextChapterBtn.disabled = !hasNext;
    if (bottomPrevChapterBtn) bottomPrevChapterBtn.disabled = !hasPrev;
    if (bottomNextChapterBtn) bottomNextChapterBtn.disabled = !hasNext;

    chapterBadge.textContent = `${book.section || 'Holy Scripture'} · ${book.name_en}`;
    chapterTitle.textContent = `${book.name_am || book.name_en} · ምዕራፍ ${geezNumeral(currentChapter)}`;
    chapterSubtitle.textContent = `${book.name_en} ${currentChapter}${englishBookData ? ' (NKJV)' : ''}`;

    if (!data) {
      verses = [];
      closePanel();
      versesList.innerHTML = '<div class="commentary-empty"><h3>መጽሐፉን መጫን አልተቻለም</h3><p>Could not load this book. Check your connection and try again.</p></div>';
      const retry = document.createElement('button');
      retry.type = 'button';
      retry.className = 'chapter-nav-btn commentary-retry';
      retry.textContent = 'እንደገና ሞክር · Retry';
      retry.addEventListener('click', () => loadChapter(book, chapter));
      versesList.firstElementChild.appendChild(retry);
      return;
    }

    renderCurrentVerses();

    // On desktop the commentary sits beside the text, so keep it in step.
    if (verses.length && isDesktop() && !commentaryClosed) openCommentary(0);
    else closePanel();
  }

  // The Amharic psalter follows Septuagint divisions. In a few psalms the
  // English file holds the whole Hebrew psalm (or only its second half), so
  // verse numbers need shifting. null = no counterpart in this chapter.
  function englishVerseToAmharic(n) {
    if (!amharicBookData || currentBook.slug !== 'psalms') return n;
    switch (currentChapter) {
      case 9: return n + 20;                  // file holds Hebrew Ps 10 only
      case 114: return n <= 9 ? n : null;     // Hebrew 116:1-9
      case 115: return n > 9 ? n - 9 : null;  // Hebrew 116:10-19
      case 146: return n <= 11 ? n : null;    // Hebrew 147:1-11
      case 147: return n > 11 ? n - 11 : null; // Hebrew 147:12-20
      default: return n;
    }
  }

  function geezValue(str) {
    const ones = '፩፪፫፬፭፮፯፰፱', tens = '፲፳፴፵፶፷፸፹፺';
    let total = 0;
    for (const ch of str) {
      if (ones.includes(ch)) total += ones.indexOf(ch) + 1;
      else if (tens.includes(ch)) total += (tens.indexOf(ch) + 1) * 10;
      else if (ch === '፻') total = (total || 1) * 100;
    }
    return total;
  }

  // Pair both editions by verse number (never by position).
  function mergeVerses() {
    const find = data => data?.chapters?.find(c => c.n === currentChapter)?.verses || [];
    const english = new Map();
    for (const v of find(englishBookData)) {
      const n = englishVerseToAmharic(v.n);
      if (n !== null) english.set(n, v.t);
    }
    const out = find(amharicBookData).map(v => {
      let n = v.n, am = v.t || '';
      if (n == null) { // a few source verses carry the number inside the text
        const m = am.match(/^\s*([፩-፼]+)\s*/);
        if (m) { n = geezValue(m[1]); am = am.slice(m[0].length); }
      }
      const en = english.get(n) || '';
      english.delete(n);
      return { n: n == null ? null : n, am, en };
    });
    for (const [n, en] of english) out.push({ n, am: '', en });
    return out;
  }

  function renderCurrentVerses() {
    versesList.innerHTML = '';
    verses = mergeVerses();

    if (verses.length === 0) {
      versesList.innerHTML = `<div class="commentary-empty"><h3>ይቅርታ፣ ጥቅሶች አልተገኙም</h3><p>No verses found for this chapter.</p></div>`;
      return;
    }

    const addText = (parent, text, lang) => {
      if (!text) return;
      const span = document.createElement('span');
      span.className = `verse-text-${lang}`;
      span.lang = lang === 'amharic' ? 'am' : 'en';
      span.textContent = text;
      parent.appendChild(span);
    };

    // Manuscript layout: verses flow as inline text. Parallel mode uses CSS to switch to block.
    verses.forEach((v, idx) => {
      const row = document.createElement('span');
      row.className = 'verse-item';
      row.id = `verse-${idx}`;
      row.setAttribute('role', 'button');
      row.setAttribute('tabindex', '0');

      const wrap = document.createElement('span');
      wrap.className = 'verse-wrap';

      if (v.n !== null) {
        const numEl = document.createElement('span');
        numEl.className = 'verse-num';
        numEl.textContent = (currentMode === 'english') ? String(v.n) : geezNumeral(v.n);
        wrap.appendChild(numEl);
      }

      const bodyEl = document.createElement('span');
      bodyEl.className = 'verse-body';
      if (currentMode !== 'english') addText(bodyEl, v.am, 'amharic');
      if (currentMode !== 'amharic') addText(bodyEl, v.en, 'english');
      // Fall back to the other language where this edition lacks the verse
      if (!bodyEl.firstChild) {
        if (v.am) addText(bodyEl, v.am, 'amharic');
        else addText(bodyEl, v.en, 'english');
      }

      wrap.appendChild(bodyEl);
      row.appendChild(wrap);
      row.insertAdjacentText('beforeend', '\u00A0');

      const openFn = () => openCommentary(idx);
      row.addEventListener('click', openFn);
      row.addEventListener('keydown', (e) => {
        if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); openFn(); }
      });

      versesList.appendChild(row);
    });

    highlightActive();
  }

  function highlightActive() {
    versesList.querySelectorAll('.selected').forEach(el => el.classList.remove('selected'));
    if (activeRow === null) return;
    const row = document.getElementById(`verse-${activeRow}`);
    if (!row) return;
    row.classList.add('selected');
    row.querySelector('.verse-wrap').classList.add('selected');
  }

  // Commentary Drawer & Split-Screen Pane Logic
  async function openCommentary(idx) {
    const verse = verses[idx];
    if (!verse) return;
    const token = ++commentaryToken;
    const book = currentBook;
    const chapter = currentChapter;
    activeRow = idx;
    commentaryClosed = false;

    const workspace = document.getElementById('bibleWorkspace');
    if (workspace) workspace.classList.remove('commentary-closed');
    const toggleBtn = document.getElementById('toggleCommentaryBtn');
    if (toggleBtn) toggleBtn.classList.add('active');
    highlightActive();

    const amNum = verse.n === null ? '' : `፥${geezNumeral(verse.n)}`;
    const enNum = verse.n === null ? '' : `:${verse.n}`;
    commentaryVerseRef.textContent = `${book.name_am || book.name_en} ${geezNumeral(chapter)}${amNum} · ${book.name_en} ${chapter}${enNum}`;
    commentaryVersePreview.textContent = verse.am || verse.en;
    commentaryVerseEn.textContent = verse.am && verse.en ? `“${verse.en}”` : '';

    // Show Panel / Drawer
    if (commentaryBackdrop) commentaryBackdrop.classList.add('open');
    if (commentaryPanel) {
      commentaryPanel.classList.add('open');
    }

    // Show Loading
    commentaryContent.innerHTML = `
      <div class="commentary-loading">
        <div class="spinner"></div>
        <span>የቀደምት አበው ትርጓሜዎችን በመጫን ላይ...<br><small class="commentary-loading-source">Catena Bible · Early Fathers (Oriental Orthodox)</small></span>
      </div>`;

    // Fetch Commentary on-demand from API
    try {
      let list = [];
      if (verse.n !== null) {
        const res = await fetch(`/api/commentary?book=${encodeURIComponent(book.slug)}&chapter=${chapter}&verse=${verse.n}`);
        const data = await res.json().catch(() => ({}));
        if (!data.ok) throw new Error(data.message || data.error || `HTTP ${res.status}`);
        list = data.commentaries || [];
      }
      if (token !== commentaryToken) return; // another verse was opened meanwhile

      commentaryContent.scrollTop = 0;
      if (list.length === 0) {
        commentaryContent.innerHTML = `
          <div class="commentary-empty">
            <h3>ለዚህ ቁጥር ትርጓሜ አልተመዘገበም</h3>
            <p>No Early Church Father commentary is recorded for this verse. Try a neighbouring verse.</p>
          </div>`;
        return;
      }

      renderCommentaries(list);
    } catch (err) {
      if (token !== commentaryToken) return;
      console.error('Commentary failed:', err);
      commentaryContent.innerHTML = `
        <div class="commentary-empty">
          <h3>ትርጓሜውን ማምጣት አልተቻለም</h3>
          <p>Could not reach the commentary service. Please try again.</p>
          <button type="button" class="chapter-nav-btn commentary-retry">እንደገና ሞክር · Retry</button>
        </div>`;
      commentaryContent.querySelector('button').addEventListener('click', () => openCommentary(idx));
    }
  }

  function renderCommentaries(list) {
    commentaryContent.innerHTML = '';

    list.forEach(c => {
      const card = document.createElement('div');
      card.className = 'father-card';

      // Initials for avatar
      const initials = (c.author || 'EF').split(' ').filter(Boolean).map(w => w[0]).slice(0, 2).join('').toUpperCase();

      card.innerHTML = `
        <div class="father-header">
          <div class="father-avatar" title="${escapeHtml(c.author)}">${escapeHtml(initials)}</div>
          <div class="father-meta">
            <div class="father-name">${escapeHtml(c.author)}</div>
            <div class="father-dates">${escapeHtml(c.dates || 'Early Church Father')}</div>
          </div>
        </div>
        ${c.source ? `<div class="father-source">${escapeHtml(c.source)}</div>` : ''}
        <div class="father-commentary-text">${escapeHtml(c.text)}</div>
      `;

      commentaryContent.appendChild(card);
    });
  }

  // Reader dismissed the panel. On desktop, remember that across chapters.
  function closeCommentary() {
    commentaryClosed = true;
    closePanel();
  }

  function closePanel() {
    commentaryToken++;
    const workspace = document.getElementById('bibleWorkspace');
    if (workspace) {
      workspace.classList.add('commentary-closed');
    }
    const toggleBtn = document.getElementById('toggleCommentaryBtn');
    if (toggleBtn) {
      toggleBtn.classList.remove('active');
    }
    if (commentaryPanel) {
      commentaryPanel.classList.remove('open');
    }
    if (commentaryBackdrop) {
      commentaryBackdrop.classList.remove('open');
    }
    activeRow = null;
    highlightActive();
  }

  // Run on load
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }

})();
