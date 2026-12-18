// Free German translation in the browser.
// 1. Chrome's built-in on-device Translator API when the browser has it (private, works offline once downloaded).
// 2. Otherwise the free MyMemory API (text is sent to MyMemory; anonymous use is limited to a few thousand words a day).

const onDevice = new Map();

async function deviceTranslator(target) {
  if (!('Translator' in self)) return null;
  try {
    if (onDevice.has(target)) return onDevice.get(target);
    const opts = { sourceLanguage: 'de', targetLanguage: target };
    const availability = await self.Translator.availability(opts);
    if (availability === 'unavailable') return null;
    const t = await self.Translator.create(opts);
    onDevice.set(target, t);
    return t;
  } catch {
    return null;
  }
}

function chunks(text, max = 450) {
  const parts = text.match(/[^.!?\n]+[.!?\n]*|[.!?\n]+/g) || [text];
  const out = [];
  let cur = '';
  for (const p of parts) {
    if ((cur + p).length > max && cur) { out.push(cur); cur = ''; }
    if (p.length > max) { for (let i = 0; i < p.length; i += max) out.push(p.slice(i, i + max)); } else cur += p;
  }
  if (cur) out.push(cur);
  return out;
}

async function myMemory(text, target) {
  const results = [];
  for (const part of chunks(text)) {
    if (!part.trim()) { results.push(part); continue; }
    const url = `https://api.mymemory.translated.net/get?q=${encodeURIComponent(part)}&langpair=de|${target}`;
    const res = await fetch(url);
    if (!res.ok) throw new Error('The free translation service did not answer. Try again in a moment.');
    const json = await res.json();
    if (json.responseStatus && Number(json.responseStatus) !== 200) throw new Error(json.responseDetails || 'Daily free translation limit reached. Try again tomorrow.');
    const lead = part.match(/^\s*/)[0];
    const trail = part.match(/\s*$/)[0];
    results.push(lead + decode(json.responseData.translatedText).trim() + trail);
  }
  return results.join('');
}

function decode(s) {
  const t = document.createElement('textarea');
  t.innerHTML = s;
  return t.value;
}

/** Returns { text, engine } where engine says which service translated. */
export async function translate(text, target) {
  if (!text.trim()) return { text: '', engine: '' };
  const t = await deviceTranslator(target);
  if (t) {
    try { return { text: await t.translate(text), engine: 'On-device (Chrome)' }; } catch { /* fall back */ }
  }
  return { text: await myMemory(text, target), engine: 'MyMemory (free online)' };
}

// ---------- Speech ----------
export const speechSupported = () => !!(self.SpeechRecognition || self.webkitSpeechRecognition);

export function listen({ onText, onEnd, onError }) {
  const SR = self.SpeechRecognition || self.webkitSpeechRecognition;
  const rec = new SR();
  rec.lang = 'de-DE';
  rec.interimResults = true;
  // Chrome on Android repeats earlier sentences in continuous mode, so phones get one phrase per tap.
  rec.continuous = !/Android|iPhone|iPad/i.test(navigator.userAgent);
  let text = '';
  rec.onresult = (e) => {
    // Rebuild from this session's results every time instead of appending, so nothing is counted twice.
    text = Array.from(e.results, (r) => r[0].transcript.trim()).filter(Boolean).join(' ');
    onText(text);
  };
  rec.onerror = (e) => {
    if (e.error === 'aborted') return;
    if (e.error === 'no-speech') { onError("Didn't catch that. Tap the mic and speak German clearly."); return; }
    onError(e.error === 'not-allowed' ? 'Microphone permission was denied.' : `Speech recognition error: ${e.error}`);
  };
  rec.onend = () => onEnd(text);
  rec.start();
  return rec;
}

export function speak(text, lang = 'de-DE') {
  if (!('speechSynthesis' in self)) return false;
  speechSynthesis.cancel();
  const u = new SpeechSynthesisUtterance(text);
  u.lang = lang;
  u.rate = 0.9;
  const voice = speechSynthesis.getVoices().find((v) => v.lang.startsWith(lang.slice(0, 2)));
  if (voice) u.voice = voice;
  speechSynthesis.speak(u);
  return true;
}

// Resolves true when the browser/device has a voice for this language (voices load late in some browsers).
export function hasVoice(lang = 'de-DE') {
  if (!('speechSynthesis' in self)) return Promise.resolve(false);
  const check = () => speechSynthesis.getVoices().some((v) => v.lang.toLowerCase().startsWith(lang.slice(0, 2).toLowerCase()));
  if (speechSynthesis.getVoices().length) return Promise.resolve(check());
  return new Promise((resolve) => {
    const done = () => { speechSynthesis.removeEventListener('voiceschanged', done); resolve(check()); };
    speechSynthesis.addEventListener('voiceschanged', done);
    setTimeout(done, 1500);
  });
}

// ---------- Text recognition (camera / photo) ----------
let tesseractLoading;
function loadTesseract() {
  if (self.Tesseract) return Promise.resolve(self.Tesseract);
  tesseractLoading ??= new Promise((resolve, reject) => {
    const s = document.createElement('script');
    s.src = 'https://cdn.jsdelivr.net/npm/tesseract.js@5/dist/tesseract.min.js';
    s.onload = () => resolve(self.Tesseract);
    s.onerror = () => { tesseractLoading = null; reject(new Error('Could not load the text reader. Check your connection.')); };
    document.head.appendChild(s);
  });
  return tesseractLoading;
}

export async function readText(image, onProgress) {
  const T = await loadTesseract();
  const { data } = await T.recognize(image, 'deu', {
    logger: (m) => { if (m.status === 'recognizing text') onProgress?.(m.progress); },
  });
  return data.text.replace(/\n{3,}/g, '\n\n').trim();
}
