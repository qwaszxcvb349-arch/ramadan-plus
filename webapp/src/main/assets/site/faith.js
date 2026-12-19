(function () {
  var QURAN = "https://api.quran.com/api/v4";
  var HADITH = "https://cdn.jsdelivr.net/gh/fawazahmed0/hadith-api@1";
  var TAFSIR_ID = 16;                 /* تفسير الميسر — عربي */
  var TAFSIR_NAME = "تفسير الميسر";
  var CACHE_KEY = "rp-faith-cache";
  var BOOKS = { bukhari: "صحيح البخاري", muslim: "صحيح مسلم" };

  function norm(text) {
    return String(text || "")
      .replace(/[\u064B-\u065F\u0670\u06D6-\u06ED]/g, "")
      .replace(/[\u0622\u0623\u0625\u0671]/g, "\u0627")
      .replace(/\u0649/g, "\u064A")
      .replace(/\u0629/g, "\u0647")
      .replace(/\u0640/g, "")
      .replace(/[^\u0621-\u064A0-9a-zA-Z\s:]/g, " ")
      .replace(/\s+/g, " ")
      .trim();
  }

  function readCache() {
    try { return JSON.parse(localStorage.getItem(CACHE_KEY) || "{}"); } catch (error) { return {}; }
  }
  function writeCache(key, value) {
    try {
      var all = readCache();
      all[key] = { a: value, at: Date.now() };
      localStorage.setItem(CACHE_KEY, JSON.stringify(all));
    } catch (error) {}
  }

  function looksReligious(q) {
    var t = norm(q);
    return /(حديث|البخاري|مسلم|الترمذي|ابو داود|النسائي|ابن ماجه|قال النبي|قال رسول|روى)/.test(t) ||
      /(ايه|اية|سوره|سورة|تفسير|معني|معنى|القران|القرآن|حكم|يجوز|حرام|حلال|واجب|سنه|فرض)/.test(t);
  }

  function getJson(url) {
    return fetch(url, { cache: "force-cache" }).then(function (r) {
      if (!r.ok) throw new Error("http " + r.status);
      return r.json();
    }).catch(function (error) {
      /* بنرمي خطأ من نوعه عشان الواجهة تفرّق بين «مفيش مصدر» و«مفيش اتصال» */
      throw new Error("fetch_failed: " + (error && error.message ? error.message : "unknown"));
    });
  }

  var SURAH_NAMES = ["الفاتحة","البقرة","آل عمران","النساء","المائدة","الأنعام","الأعراف","الأنفال","التوبة","يونس","هود","يوسف","الرعد","إبراهيم","الحجر","النحل","الإسراء","الكهف","مريم","طه","الأنبياء","الحج","المؤمنون","النور","الفرقان","الشعراء","النمل","القصص","العنكبوت","الروم","لقمان","السجدة","الأحزاب","سبأ","فاطر","يس","الصافات","ص","الزمر","غافر","فصلت","الشورى","الزخرف","الدخان","الجاثية","الأحقاف","محمد","الفتح","الحجرات","ق","الذاريات","الطور","النجم","القمر","الرحمن","الواقعة","الحديد","المجادلة","الحشر","الممتحنة","الصف","الجمعة","المنافقون","التغابن","الطلاق","التحريم","الملك","القلم","الحاقة","المعارج","نوح","الجن","المزمل","المدثر","القيامة","الإنسان","المرسلات","النبأ","النازعات","عبس","التكوير","الانفطار","المطففين","الانشقاق","البروج","الطارق","الأعلى","الغاشية","الفجر","البلد","الشمس","الليل","الضحى","الشرح","التين","العلق","القدر","البينة","الزلزلة","العاديات","القارعة","التكاثر","العصر","الهمزة","الفيل","قريش","الماعون","الكوثر","الكافرون","النصر","المسد","الإخلاص","الفلق","الناس"];

  function parseAyah(q) {
    var t = norm(q);
    var m = t.match(/(\d{1,3})\s*:\s*(\d{1,3})/);
    if (m) return { s: Number(m[1]), a: Number(m[2]) };
    for (var i = 0; i < SURAH_NAMES.length; i++) {
      var name = norm(SURAH_NAMES[i]);
      if (name && name.length >= 3 && t.indexOf(name) >= 0) {
        var n = t.match(new RegExp(name + "\\s*(?:ايه|اية)?\\s*(\\d{1,3})"));
        return { s: i + 1, a: n ? Number(n[1]) : 1 };
      }
    }
    return null;
  }

  function surahName(n) {
    return SURAH_NAMES[Number(n) - 1] || ("سورة " + n);
  }

  function verseWithTafsir(s, a) {
    var key = s + ":" + a;
    return Promise.all([
      getJson(QURAN + "/verses/by_key/" + key + "?fields=text_uthmani&language=ar").catch(function () { return null; }),
      getJson(QURAN + "/tafsirs/" + TAFSIR_ID + "/by_ayah/" + key).catch(function () { return null; })
    ]).then(function (res) {
      var verse = res[0] && res[0].verse ? res[0].verse : null;
      var tafsir = res[1] && res[1].tafsir ? String(res[1].tafsir.text || "") : "";
      tafsir = tafsir.replace(/<[^>]+>/g, " ").replace(/\s+/g, " ").trim();
      if (!verse && !tafsir) return "";
      var out = "";
      if (verse && verse.text_uthmani) out += "﴿" + verse.text_uthmani + "﴾\n";
      out += "المصدر: " + surahName(s) + " · آية " + a;
      if (tafsir) out += "\n\n" + TAFSIR_NAME + ": " + tafsir.slice(0, 600) + (tafsir.length > 600 ? "…" : "");
      else out += "\n\n(مفيش تفسير متاح للآية دي من المصدر)";
      return out;
    });
  }

  var STOP = ["ايه","ايات","اية","عن","في","من","ما","هل","هو","هي","اللي","علي","الى","مع","علي","قال","معني","معنى","تفسير","سوره","سورة","قران","القران","القرآن","حكم","يجوز","حرام","حلال","واجب","سنه","فرض","ذكر","ورد","فيها","فيه","حديث","احاديث","رواه","روي"];

  function keywords(term) {
    return String(term || "")
      .replace(/[\u064B-\u065F\u0670\u06D6-\u06ED]/g, "")
      .replace(/[^\u0621-\u064A0-9a-zA-Z\s]/g, " ")
      .replace(/\s+/g, " ")
      .trim()
      .split(" ")
      .filter(function (w) { return w.length > 2 && STOP.indexOf(norm(w)) < 0; })
      .join(" ");
  }

  /* سؤال قرآني = بيتكلم عن القرآن نفسه، مش أي سؤال فيه كلمة عامة */
  function looksQuranic(term) {
    var t = String(term || "");
    if (/(قرآن|قران|سورة|سوره|آية|ايه من|تفسير|مصحف|جزء من|صفحة من)/.test(t)) return true;
    if (/سورة\s+[\u0621-\u064A]+/.test(t)) return true;
    return false;
  }

  function searchQuran(term) {
    var q = keywords(term) || norm(term);
    return getJson(QURAN + "/search?q=" + encodeURIComponent(q) + "&size=3").then(function (data) {
      var list = (data && data.search && data.search.results) || [];
      if (!list.length) return "";
      var rows = list.slice(0, 3).map(function (row) {
        var parts = String(row.verse_key || "").split(":");
        return "﴿" + String(row.text || "").slice(0, 220) + "﴾\nالمصدر: " + surahName(parts[0]) + " · آية " + parts[1];
      });
      return rows.join("\n\n") + "\n\n(أقرب ٣ آيات بكلمة «" + q + "» — من بحث quran.com)";
    });
  }

  var HADITH_TOPICS = [
    { keys: ["النية"], book: "bukhari", n: 1 },
    { keys: ["بر الوالدين"], book: "muslim", n: 256 },
    { keys: ["صلاة الجماعة"], book: "muslim", n: 1477 },
    { keys: ["الصدق"], book: "muslim", n: 6639 },
    { keys: ["صلة الرحم"], book: "bukhari", n: 5986 },
    { keys: ["الصبر"], book: "bukhari", n: 1469 },
    { keys: ["الذكر"], book: "bukhari", n: 6406 },
    { keys: ["الوضوء"], book: "bukhari", n: 136 },
    { keys: ["الصدقة"], book: "bukhari", n: 1417 },
    { keys: ["الغيبة"], book: "muslim", n: 6593 },
    { keys: ["الكذب"], book: "bukhari", n: 6094 },
    { keys: ["الحسد"], book: "muslim", n: 6539 },
    { keys: ["الغضب"], book: "bukhari", n: 6116 },
    { keys: ["الحياء"], book: "muslim", n: 154 },
    { keys: ["الإخلاص"], book: "muslim", n: 7475 },
    { keys: ["التوبة"], book: "bukhari", n: 6309 },
    { keys: ["القرآن"], book: "bukhari", n: 5027 },
    { keys: ["الجار"], book: "bukhari", n: 6015 },
    { keys: ["الضيافة"], book: "bukhari", n: 6018 },
    { keys: ["السواك"], book: "bukhari", n: 7240 },
    { keys: ["النوم"], book: "bukhari", n: 5010 },
    { keys: ["السفر"], book: "bukhari", n: 5429 },
    { keys: ["المريض"], book: "bukhari", n: 5174 },
    { keys: ["الجنازة"], book: "bukhari", n: 1325 },
    { keys: ["الصيام"], book: "bukhari", n: 38 },
    { keys: ["الحج"], book: "muslim", n: 3292 },
    { keys: ["الزكاة"], book: "muslim", n: 112 },
    { keys: ["الوالدين"], book: "muslim", n: 256 },
    { keys: ["الأخوة"], book: "bukhari", n: 6951 },
    { keys: ["السلام"], book: "muslim", n: 194 }
  ];

  var indexCache = null;
  function loadHadithIndex() {
    if (indexCache) return Promise.resolve(indexCache);
    return getJson("hadith-index.json").then(function (list) {
      indexCache = Array.isArray(list) ? list : [];
      return indexCache;
    }).catch(function () { return []; });
  }

  function score(text, words) {
    var t = norm(text);
    var n = 0;
    words.forEach(function (w) {
      if (w.length < 3) return;
      var stem = w.replace(/^ال/, "");
      if (t.indexOf(w) >= 0 || (stem.length > 2 && t.indexOf(stem) >= 0)) n++;
    });
    return n;
  }

  function topicHadith(term) {
    var q = norm(term);
    var best = null, bestLen = 0;
    HADITH_TOPICS.forEach(function (topic) {
      topic.keys.forEach(function (k) {
        var key = norm(k);
        if (key && q.indexOf(key) >= 0 && key.length > bestLen) { best = topic; bestLen = key.length; }
      });
    });
    if (!best) return Promise.resolve("");
    return getJson(HADITH + "/editions/ara-" + best.book + "/" + best.n + ".min.json").then(function (data) {
      var h = data && data.hadiths && data.hadiths[0];
      if (!h) return "";
      var book = BOOKS[best.book] || best.book;
      var grades = Array.isArray(h.grades) ? h.grades : [];
      var gradeLine = grades.length
        ? grades.map(function (g) { return (g.name ? g.name + ": " : "") + (g.grade || ""); }).join(" · ")
        : (best.book === "bukhari" || best.book === "muslim"
            ? "الكتاب نفسه صحيح (متفق على صحته) — مفيش حكم فردي على الحديث"
            : "مالقيتش درجة");
      var text = matnOf(h.text);
      return "«" + text.slice(0, 700) + (text.length > 700 ? "…" : "") + "»\n\nالمصدر: " + book +
        " · حديث " + (h.hadithnumber || best.n) + "\nالدرجة: " + gradeLine;
    }).catch(function () { return ""; });
  }

  function searchHadith(term) {
    if (!window.RP_HADITH_SEARCH) return Promise.resolve("");
    return searchHadithRaw(term);
  }

  function searchHadithRaw(term) {
    var words = norm(keywords(term)).split(" ").filter(function (w) { return w.length > 2; });
    if (!words.length) return Promise.resolve("");
    return loadHadithIndex().then(function (list) {
      var best = null, bestScore = 0;
      list.forEach(function (row) {
        var s = score(row.t, words);
        if (s > bestScore) { bestScore = s; best = row; }
      });
      var need = words.length <= 1 ? 1 : Math.max(2, Math.ceil(words.length * 0.6));
      if (!best || bestScore < need) return "";
      return getJson(HADITH + "/editions/ara-" + best.b + "/" + best.n + ".min.json").then(function (data) {
        var h = data && data.hadiths && data.hadiths[0];
        if (!h) return "";
        var book = BOOKS[best.b] || best.b;
        var grades = Array.isArray(h.grades) ? h.grades : [];
        var gradeLine;
        if (grades.length) {
          gradeLine = grades.map(function (g) { return (g.name ? g.name + ": " : "") + (g.grade || ""); }).join(" · ");
        } else if (best.b === "bukhari" || best.b === "muslim") {
          gradeLine = "الكتاب نفسه صحيح (متفق على صحته) — مفيش حكم فردي على الحديث";
        } else {
          gradeLine = "مالقيتش درجة";
        }
        var text = matnOf(h.text);
        return "«" + text.slice(0, 700) + (text.length > 700 ? "…" : "") + "»\n\nالمصدر: " + book + " · حديث " + (h.hadithnumber || best.n) + "\nالدرجة: " + gradeLine;
      });
    });
  }

  function matnOf(raw) {
    var text = String(raw || "").replace(/\s+/g, " ").trim();
    var plain = "", map = [];
    for (var i = 0; i < text.length; i++) {
      var ch = text.charAt(i);
      if (/[\u064B-\u065F\u0670\u06D6-\u06ED]/.test(ch)) continue;
      plain += ch; map.push(i);
    }
    function clean(str) {
      return str.replace(/[\u200e\u200f]/g, "").replace(/["\u201c\u201d\u00ab\u00bb\u201e]/g, " ").replace(/\s+/g, " ").trim();
    }
    /* ١) كلام النبي ﷺ بين علامتي تنصيص في نفس المصدر — أدق من أي تخمين */
    var quotes = [];
    for (var j = 0; j < plain.length; j++) { if (/["\u201c\u201d\u00ab\u00bb\u201e]/.test(plain.charAt(j))) quotes.push(j); }
    if (quotes.length) {
      var a = quotes[0], b = quotes[quotes.length - 1];
      var from = map[a + 1], to = (b > a + 25 && map[b] !== undefined) ? map[b] : text.length;
      var quoted = clean(text.slice(from, to)).replace(/^[:\u060c.\-]+/, "");
      if (quoted.length > 20) return "…" + quoted;
    }
    /* ٢) آخر ذكر للنبي ﷺ، وبعده نشيل «قال/يقول» عشان النص يبدأ بالكلام */
    var marks = ["رسول الله", "النبي", "نبي الله"], cut = -1;
    marks.forEach(function (m) { var at = plain.lastIndexOf(m); if (at > cut) cut = at; });
    if (cut > 0) {
      var rest = clean(text.slice(map[cut] || 0)).replace(/^[\s:\u060c.\-]+/, "");
      rest = rest.replace(/^(?:صلى الله عليه وسلم)?\s*[:\u060c]?\s*/, "").replace(/^(?:قال|فقال|يقول|تقول)\s*[:\u060c]?\s*/, "");
      if (rest.length > 20) return "…" + rest;
    }
    return text;
  }

  var NO_SOURCE = "مالقيتش مصدر موثوق في المصادر المتاحة.";
  var OFFLINE_MSG = "مش قادر أوصل للمصادر دلوقتي (النت واقف). جرّب تاني لما يرجع.";
  /* سؤال حكم شرعي مش سؤال «إيه الدليل» — التطبيق مش بيصدر فتاوى، ورد آية مكان الحكم
     أسوأ من الرفض الصريح. بنرفض بوضوح ومن غير أي نص ديني في المكان الغلط. */
  var RULING_NO = "ده سؤال حكم شرعي، والتطبيق مش بيصدر فتاوى. مالقيتش مصدر متخصص أنسب له الحكم، " +
    "فمش هحط آية أو حديث مكان الحكم. اسأل عالمًا تثق فيه.";
  function isRulingQuestion(q) {
    var t = " " + norm(q) + " ";
    return /\s(حكم|حكمه|حكمها|حكمهم|يجوز|جائز|لا يجوز|حرام|حلال|مكروه|واجب|مندوب|فتوى|بدعه|بدعة)\s/.test(t);
  }

  function ask(question) {
    var q = String(question || "").trim();
    if (!q) return Promise.resolve(NO_SOURCE);
    var key = "v3:" + norm(q);   /* v2: إجابات قديمة اتخزنت بمصدر غلط — مابنستخدمهاش */
    var cached = readCache()[key];
    if (cached && cached.a) return Promise.resolve(cached.a);

    if (isRulingQuestion(q)) { writeCache(key, RULING_NO); return Promise.resolve(RULING_NO); }

    var wantsHadith = /(حديث|البخاري|مسلم|الترمذي|ابو داود|النسائي|ابن ماجه|قال النبي|قال رسول)/.test(norm(q));
    var ayah = parseAyah(q);

    var chain;
    if (ayah) {
      chain = verseWithTafsir(ayah.s, ayah.a);
    } else if (wantsHadith) {
      chain = topicHadith(q).then(function (text) {
        if (text) return text;
        return searchHadith(q);
      });
    } else if (looksQuranic(q)) {
      /* بحث الآيات لسؤال قرآني بس — «ايه أهم أحداث غزوة بدر؟» مش سؤال قرآن */
      chain = searchQuran(q).then(function (text) { return text || searchHadith(q); });
    } else {
      /* سؤال عام: مفيش بحث آيات. لو ديني، نجرب الحديث؛ وإلا نقول مش عندنا إجابة */
      chain = looksReligious(q) ? searchHadith(q) : Promise.resolve("");
    }

    return chain.then(function (text) {
      var answer = text || NO_SOURCE;
      writeCache(key, answer);
      return answer;
    }).catch(function (error) {
      /* فشل شبكة ≠ «مالقيتش مصدر». المستخدم لازم يعرف إن المشكلة في الاتصال. */
      var offline = String(error && error.message ? error.message : "").indexOf("fetch_failed") === 0;
      return offline ? OFFLINE_MSG : NO_SOURCE;
    });
  }

  window.FaithAsk = { ask: ask, looksReligious: looksReligious, noSource: NO_SOURCE, offline: OFFLINE_MSG, parseAyah: parseAyah };
})();
