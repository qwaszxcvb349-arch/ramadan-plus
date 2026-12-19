/* ذكر متكرر بالصوت — قايمة أذكار قصيرة + مدة حرة (ساعات ودقايق) + نطق متكرر.
   الحالة بتتحفظ في state.repeatDhikr وفي localStorage["rp-repeat-dhikr"] عشان
   الغلاف يقراها وينطق والتطبيق مقفول. مفيش نص مُختلق هنا: كل ذكر مأثور. */
(function () {
  var PHRASES = {"تسبيح": ["سبحان الله","سبحان الله وبحمده","سبحان الله العظيم","سبحان الله وبحمده سبحان الله العظيم","سبحان الله والحمد لله ولا إله إلا الله والله أكبر","سبحان الله وبحمده عدد خلقه ورضا نفسه وزنة عرشه ومداد كلماته","سبحان ذي الجبروت والملكوت والكبرياء والعظمة","سبحانك اللهم وبحمدك وتبارك اسمك وتعالى جدك ولا إله غيرك","سبوح قدوس رب الملائكة والروح","سبحان الملك القدوس","سبحان الله العظيم وبحمده","سبحان الله ربي ورب كل شيء","سبحان من لا يعلم أحد ما يعلمه","سبحان الله عدد ما خلق","سبحان الله ملء ما خلق","سبحان الله عدد ما في الأرض والسماء","سبحان الله الذي يعلم ما في السماوات والأرض","سبحان الله حين تمسون وحين تصبحون"],"استغفار": ["أستغفر الله","أستغفر الله العظيم","أستغفر الله وأتوب إليه","أستغفر الله العظيم وأتوب إليه","أستغفر الله الذي لا إله إلا هو الحي القيوم وأتوب إليه","أستغفر الله العظيم من كل ذنب وأتوب إليه","رب اغفر لي وتب علي إنك أنت التواب الغفور","رب اغفر لي وارحمني واهدني وعافني وارزقني","اللهم اغفر لي ذنبي كله دقه وجله أوله وآخره سره وعلانيته","اللهم اغفر لي وارحمني واجبرني وارفعني وارزقني واهدني","أستغفر الله العظيم الذي لا إله إلا هو وأتوب إليه","ربنا ظلمنا أنفسنا وإن لم تغفر لنا وترحمنا لنكونن من الخاسرين","ربنا اغفر لنا وارحمنا وأنت خير الغافرين","اللهم إني ظلمت نفسي ظلما كثيرا ولا يغفر الذنوب إلا أنت"],"صلاة على النبي": ["اللهم صل على محمد","اللهم صل وسلم على نبينا محمد","اللهم صل وسلم وبارك على سيدنا محمد","صلى الله على محمد","اللهم صل على محمد وعلى آل محمد","اللهم بارك على محمد وعلى آل محمد","اللهم صل على محمد كما صليت على إبراهيم وعلى آل إبراهيم","اللهم بارك على محمد كما باركت على إبراهيم وعلى آل إبراهيم","اللهم صل على محمد وعلى أزواجه وذريته","اللهم اجز محمدا عنا ما هو أهله","اللهم صل على محمد في الأولين والآخرين","اللهم صل وسلم وبارك على سيدنا محمد وعلى آله وصحبه أجمعين","صلى الله على سيدنا محمد وعلى آله وصحبه وسلم"],"تهليل": ["لا إله إلا الله","لا إله إلا الله وحده لا شريك له","لا إله إلا الله وحده لا شريك له له الملك وله الحمد وهو على كل شيء قدير","لا إله إلا الله وحده لا شريك له له الملك وله الحمد يحيي ويميت وهو حي لا يموت بيده الخير وهو على كل شيء قدير","لا إله إلا الله العظيم الحليم","لا إله إلا الله رب العرش العظيم","لا إله إلا الله الحكيم الكريم","لا إله إلا الله رب السماوات ورب الأرض ورب العرش العظيم","لا إله إلا أنت سبحانك إني كنت من الظالمين","لا إله إلا الله وحده أنجز وعده ونصر عبده","لا إله إلا الله عدد ما كان وما يكون"],"تحميد": ["الحمد لله","الحمد لله رب العالمين","الحمد لله الذي بنعمته تتم الصالحات","الحمد لله على كل حال","الحمد لله كثيرا طيبا مباركا فيه","اللهم لك الحمد كما ينبغي لجلال وجهك وعظيم سلطانك","الحمد لله الذي هدانا لهذا وما كنا لنهتدي لولا أن هدانا الله","الحمد لله رب السماوات ورب الأرض رب العالمين","اللهم لك الحمد حتى ترضى ولك الحمد إذا رضيت","لك الحمد يا ذا الجلال والإكرام","الحمد لله الذي رزقني وعافاني"],"تكبير وحول": ["الله أكبر","الله أكبر كبيرا والحمد لله كثيرا وسبحان الله بكرة وأصيلا","الله أكبر كبيرا والحمد لله كثيرا","لا حول ولا قوة إلا بالله","لا حول ولا قوة إلا بالله العلي العظيم","لا حول ولا قوة إلا بالله ولا منجى منه إلا إليه","حسبي الله ونعم الوكيل","حسبنا الله ونعم الوكيل","الله أكبر ولله الحمد","الله أكبر الله أكبر لا إله إلا الله"],"أدعية قصيرة": ["اللهم إني أسألك العفو والعافية","اللهم آتنا في الدنيا حسنة وفي الآخرة حسنة وقنا عذاب النار","ربنا لا تزغ قلوبنا بعد إذ هديتنا وهب لنا من لدنك رحمة إنك أنت الوهاب","اللهم أعني على ذكرك وشكرك وحسن عبادتك","اللهم إني أعوذ بك من الهم والحزن والعجز والكسل","اللهم طهر قلبي ونور بصري","رب اشرح لي صدري ويسر لي أمري","اللهم اجعل القرآن ربيع قلبي ونور صدري","اللهم إني أسألك الهدى والتقى والعفاف والغنى","اللهم عافني في بدني اللهم عافني في سمعي اللهم عافني في بصري","اللهم إني أعوذ بك من زوال نعمتك وتحول عافيتك","اللهم اغفر لوالدي وارحمهما كما ربياني صغيرا","رب هب لي من لدنك ذرية طيبة إنك سميع الدعاء","ربنا هب لنا من أزواجنا وذرياتنا قرة أعين واجعلنا للمتقين إماما","اللهم إني أسألك علما نافعا ورزقا طيبا وعملا متقبلا","اللهم إني أعوذ بك من علم لا ينفع","اللهم اجعل خير عمري آخره وخير أعمالي خواتيمها","اللهم إني أسألك الجنة وأعوذ بك من النار","اللهم ثبت قلبي على دينك","اللهم إني أعوذ بك من عذاب القبر ومن فتنة المحيا والممات","اللهم إني أسألك الرضا بعد القضاء","اللهم أصلح لي ديني الذي هو عصمة أمري","اللهم لا سهل إلا ما جعلته سهلا","اللهم إني أعوذ بك من الكفر والفقر","ربنا آمنا فاغفر لنا وارحمنا وأنت خير الراحمين","ربنا آتنا من لدنك رحمة وهيئ لنا من أمرنا رشدا","اللهم إني أسألك من فضلك ورحمتك","اللهم اكفني بحلالك عن حرامك","اللهم إني أعوذ بك من القهر ومن تحت القهر","اللهم اجعلني من التوابين واجعلني من المتطهرين","اللهم إني أسألك صدق التوكل عليك وحسن الظن بك","اللهم اجعل آخر كلامي من الدنيا لا إله إلا الله","رب زدني علما","ربنا تقبل منا إنك أنت السميع العليم","ربنا واجعلنا مسلمين لك","اللهم إني أسألك برحمتك التي وسعت كل شيء أن تغفر لي","اللهم إني أعوذ بك من شر ما عملت ومن شر ما لم أعمل","اللهم اغفر لي وللمؤمنين والمؤمنات","اللهم انصر المستضعفين وفرج هم المهمومين","اللهم اشف مرضانا وارحم موتانا","اللهم اجعلنا من أهل القرآن","اللهم إني أسألك حسن الخاتمة","اللهم إني أعوذ بك من سوء القضاء ودرك الشقاء","اللهم اقسم لنا من خشيتك ما تحول به بيننا وبين معصيتك","اللهم اجعلنا من الذاكرين الشاكرين","اللهم إني أسألك الإخلاص في القول والعمل","اللهم إني أسألك قلبا سليما ولسانا صادقا","اللهم إني أعوذ بك من الغفلة","اللهم أرزقني حبك وحب من يحبك وحب عمل يقربني إلى حبك","اللهم إني أسألك الفردوس الأعلى","ربنا لا تؤاخذنا إن نسينا أو أخطأنا","ربنا ولا تحمل علينا إصرا كما حملته على الذين من قبلنا","اللهم إني أعوذ بك من جهد البلاء ودرك الشقاء وسوء القضاء وشماتة الأعداء","اللهم يا مقلب القلوب ثبت قلبي على دينك","اللهم إني أسألك من كل خير سألك منه محمد صلى الله عليه وسلم"],"أدعية قرآنية": ["ربنا آتنا من لدنك رحمة وهيئ لنا من أمرنا رشدا","رب اشرح لي صدري ويسر لي أمري","ربنا اغفر لنا ذنوبنا وإسرافنا في أمرنا وثبت أقدامنا","ربنا لا تجعلنا مع القوم الظالمين","رب نجني من القوم الظالمين","رب هب لي حكما وألحقني بالصالحين","ربنا وسعت كل شيء رحمة وعلما فاغفر للذين تابوا واتبعوا سبيلك","ربنا اصرف عنا عذاب جهنم إن عذابها كان غراما","ربنا أفرغ علينا صبرا وثبت أقدامنا","ربنا لا تحملنا ما لا طاقة لنا به","ربنا إننا آمنا فاغفر لنا ذنوبنا وقنا عذاب النار","ربنا آمنا بما أنزلت واتبعنا الرسول فاكتبنا مع الشاهدين","رب اجعلني مقيم الصلاة ومن ذريتي","ربنا عليك توكلنا وإليك أنبنا وإليك المصير","ربنا افتح بيننا وبين قومنا بالحق وأنت خير الفاتحين","ربنا أتمم لنا نورنا واغفر لنا","ربنا ما خلقت هذا باطلا سبحانك","ربنا إننا سمعنا مناديا ينادي للإيمان","ربنا فاغفر لنا ذنوبنا وكفر عنا سيئاتنا وتوفنا مع الأبرار","ربنا إنك من تدخل النار فقد أخزيته","رب لا تذرني فردا وأنت خير الوارثين","رب اغفر وارحم وأنت خير الراحمين","ربنا هب لنا من لدنك ذرية طيبة","ربنا آتنا من لدنك رحمة","ربنا لا تزغ قلوبنا","ربنا واجعلنا مسلمين لك ومن ذريتنا أمة مسلمة لك","ربنا تقبل منا إنك أنت السميع العليم","رب زدني علما","ربنا آمنوا فاغفر لنا وارحمنا"],"أذكار قصيرة": ["أعوذ بالله من الشيطان الرجيم","بسم الله الذي لا يضر مع اسمه شيء","اللهم إني أسألك من فضلك العظيم","اللهم اهدني وسددني","اللهم إني أسألك الثبات","اللهم طهرني من الذنوب","اللهم إني أسألك البر والتقوى","اللهم إني أسألك مكارم الأخلاق","اللهم إني أعوذ بك من سوء الخلق","اللهم إني أعوذ بك من الكبر","اللهم إني أعوذ بك من الرياء","اللهم إني أعوذ بك من النفاق","اللهم إني أعوذ بك من الجبن والبخل","اللهم إني أعوذ بك من فتنة الدنيا","اللهم بارك لنا في ما رزقتنا","اللهم اجعلني من عبادك الصالحين","اللهم إني أسألك الخير كله عاجله وآجله","اللهم إني أعوذ بك من الشر كله","اللهم إني أعوذ بك من الحسد","اللهم إني أسألك حسن الظن بك","اللهم إني أسألك من رحمتك","اللهم إني أسألك العافية","اللهم إني أسألك الهداية","اللهم إني أعوذ بك من الخبث والخبائث","اللهم إني أعوذ بك من العجز والكسل","اللهم إني أعوذ بك من البخل والجبن","اللهم إني أعوذ بك من غلبة الدين وقهر الرجال","اللهم إني أعوذ بك من الفقر","اللهم إني أعوذ بك من الضلال","اللهم إني أعوذ بك من الشقاق والنفاق","اللهم اجعلني من الصادقين","اللهم اجعلني من الصالحين","اللهم اجعلني من الشاكرين","اللهم اجعلني من الصابرين","اللهم اجعلني من المتوكلين","اللهم اجعلني من المقربين","اللهم اجعلني من أهل القرآن","اللهم اجعلني من أهل الجنة","اللهم أجرني من النار","اللهم إني أسألك الفردوس","اللهم إني أسألك النعيم المقيم","اللهم إني أسألك الرضا"]};

  var CATEGORIES = Object.keys(PHRASES);
  var KEY = "rp-repeat-dhikr";
  var DEFAULT = { enabled: false, text: "سبحان الله وبحمده", category: "تسبيح", everyMinutes: 5, nextAt: 0, lastAt: 0 };

  function bridge() { return window.RamadanApp || null; }

  function read() {
    var st = null;
    try { st = state.repeatDhikr || null; } catch (error) {}
    if (!st) {
      try { st = JSON.parse(localStorage.getItem(KEY) || "null"); } catch (error) { st = null; }
    }
    return Object.assign({}, DEFAULT, st || {});
  }

  function write(next) {
    var value = Object.assign({}, read(), next || {});
    if (value.everyMinutes < 1) value.everyMinutes = 1;
    if (value.everyMinutes > 24 * 60) value.everyMinutes = 24 * 60;
    try { state.repeatDhikr = value; saveState(); } catch (error) {}
    try { localStorage.setItem(KEY, JSON.stringify(value)); } catch (error) {}
    pushToBridge(value);
    return value;
  }

  function pushToBridge(value) {
    var b = bridge();
    if (!b) return;
    try {
      if (typeof b.setRepeatingDhikr === "function") {
        b.setRepeatingDhikr({ enabled: !!value.enabled, text: value.text, everyMinutes: Number(value.everyMinutes) || 0 });
      }
    } catch (error) {}
  }

  function stop() {
    var b = bridge();
    if (b && typeof b.stopRepeatingDhikr === "function") { try { b.stopRepeatingDhikr(); } catch (error) {} }
  }

  function speakNow() {
    var value = read();
    var b = bridge();
    if (!b || typeof b.speak !== "function") { showToast("النطق جوه التطبيق بس"); return; }
    try { b.speak(value.text); } catch (error) {}
    write({ lastAt: Date.now(), nextAt: Date.now() + value.everyMinutes * 60000 });
    showToast("بسمع الذكر");
    render();
  }

  function setEnabled(on) {
    var value = read();
    if (on && !bridge()) { showToast("التكرار جوه التطبيق بس"); return; }
    var nextAt = on ? Date.now() + value.everyMinutes * 60000 : 0;
    write({ enabled: !!on, nextAt: nextAt });
    if (!on) stop();
    render();
  }

  function minutesLeft() {
    var value = read();
    if (!value.enabled || !value.nextAt) return 0;
    return Math.max(0, Math.round((value.nextAt - Date.now()) / 60000));
  }

  /* قايمة بأرقام عربية — القيمة نفسها فضلت لاتينية فالقراءة ما اتغيّرتش */
  function arOpts(max, current) {
    var cur = Number(current) || 0;
    var out = "";
    for (var i = 0; i <= max; i++) {
      out += '<option value="' + i + '"' + (i === cur ? " selected" : "") + ">" +
        (typeof window.arabicDigits === "function" ? window.arabicDigits(i) : String(i)) + "</option>";
    }
    return out;
  }

  function everyLabel(mins) {
    var m = Number(mins) || 0;
    var h = Math.floor(m / 60), r = m % 60;
    if (h && r) return ar(m, "ساعة", "ساعتين", "ساعات") + " و" + ar(r, "دقيقة", "دقيقتين", "دقايق");
    if (h) return ar(h, "ساعة", "ساعتين", "ساعات");
    return ar(r || 1, "دقيقة", "دقيقتين", "دقايق");
  }

  /* عربي سليم: ١ ساعة / ٢ ساعتين / ٣–١٠ ساعات */
  function ar(n, one, two, many) {
    var v = Number(n) || 0;
    if (v === 1) return one;
    if (v === 2) return two;
    if (v >= 3 && v <= 10) return num(v) + " " + many;
    return num(v) + " " + one;
  }

  function num(n) {
    try { if (typeof arabicDigits === "function") return arabicDigits(n); } catch (error) {}
    return String(n);
  }

  function esc(text) {
    try { if (typeof escapeHtml === "function") return escapeHtml(text); } catch (error) {}
    return String(text || "");
  }

  /* بحث متسامح: من غير تشكيل ولا همزات — «استغفر» تلاقي «أستغفر» */
  function fold(text) {
    return String(text || "")
      .replace(/[\u064B-\u065F\u0670\u06D6-\u06ED]/g, "")
      .replace(/[\u0622\u0623\u0625\u0671]/g, "\u0627")
      .replace(/\u0649/g, "\u064A")
      .replace(/\u0629/g, "\u0647")
      .replace(/\u0640/g, "")
      .trim();
  }

  var ui = { q: "", cat: "" };

  function listItems() {
    var q = String(ui.q || "").trim();
    var out = [];
    CATEGORIES.forEach(function (cat) {
      if (ui.cat && ui.cat !== cat) return;
      PHRASES[cat].forEach(function (text) {
        if (q && fold(text).indexOf(fold(q)) < 0) return;
        out.push({ cat: cat, text: text });
      });
    });
    return out;
  }

  function render() {
    var host = document.getElementById("screen-dhikr-repeat");
    if (!host) return;
    var value = read();
    var inside = !!bridge();
    var left = minutesLeft();
    var items = listItems();
    var shown = items.slice(0, 60);

    var cats = ["", ...CATEGORIES].map(function (cat) {
      var label = cat || "الكل";
      return '<button class="qz-chip' + ((ui.cat || "") === cat ? " on" : "") + '" data-rp="cat" data-v="' + esc(cat) + '">' + esc(label) + "</button>";
    }).join("");

    var rows = shown.map(function (item) {
      var on = item.text === value.text;
      return '<button class="ios-row ios-row-action rp-dh' + (on ? " on" : "") + '" data-rp="pick" data-v="' + esc(item.text) + '">' +
        '<span class="ios-row-label">' + esc(item.text) + "</span>" +
        '<span class="ios-row-value muted tiny">' + esc(item.cat) + "</span></button>";
    }).join("");

    host.innerHTML =
      sectionTitle("ذكر متكرر") +
      '<div class="rp-back"><button class="btn" data-action="go-screen" data-screen="account">‹ حسابي</button></div>' +
      '<div class="card">' +
        '<div class="row"><div><b>النطق المتكرر</b>' +
          '<div class="muted small">' + (value.enabled ? "شغال — كل " + everyLabel(value.everyMinutes) : "مقفول") + "</div></div>" +
          '<button class="btn ' + (value.enabled ? "gold" : "") + '" data-rp="toggle">' + (value.enabled ? "إيقاف" : "تشغيل") + "</button></div>" +
        '<div class="rp-now">' + esc(value.text) + "</div>" +
        '<div class="muted small center">' + (value.enabled
            ? (left > 0 ? "الجاي بعد " + num(left) + " دقيقة" : "الجاي دلوقتي")
            : (inside ? "شغّله عشان يتقال لوحده" : "النطق جوه التطبيق بس")) + "</div>" +
        '<button class="btn wide" data-rp="now" style="margin-top:10px">اسمع دلوقتي</button>' +
      "</div>" +
      '<div class="card"><b>كل قد إيه؟</b>' +
        '<div class="muted small">اكتب المدة بنفسك — ساعات ودقايق.</div>' +
        '<div class="rp-dur">' +
          '<label><span>ساعات</span><select class="field" id="rp-hours">' + arOpts(23, Math.floor(value.everyMinutes / 60)) + '</select></label>' +
          '<label><span>دقايق</span><select class="field" id="rp-mins">' + arOpts(59, value.everyMinutes % 60) + '</select></label>' +
        "</div>" +
        '<div class="qz-bar">' +
          [5, 15, 30, 60, 120, 180].map(function (m) {
            return '<button class="qz-chip' + (Number(value.everyMinutes) === m ? " on" : "") + '" data-rp="every" data-v="' + m + '">' + everyLabel(m) + "</button>";
          }).join("") +
        "</div>" +
        '<button class="btn gold wide" data-rp="save-dur" style="margin-top:10px">احفظ المدة</button>' +
      "</div>" +
      '<div class="card"><b>اختار الذكر (' + num(items.length) + ')</b>' +
        '<input class="qz-search" id="rp-q" placeholder="ابحث بالكلمة" value="' + esc(ui.q) + '">' +
        '<div class="qz-bar" style="margin-top:8px">' + cats + "</div>" +
        '<div class="rp-list">' + (rows || '<div class="muted small">مفيش ذكر بالكلمة دي.</div>') + "</div>" +
        (items.length > shown.length ? '<div class="muted tiny center" style="margin-top:8px">بيبان ' + num(shown.length) + " من " + num(items.length) + " — ابحث أو اختار تصنيف.</div>" : "") +
      "</div>" +
      '<div class="card"><b>الأذونات</b>' +
        '<div class="muted small">عشان الذكر يتقال والتطبيق مقفول: إشعارات، منبه دقيق، خدمة في الخلفية، وإعفاء من توفير البطارية.</div>' +
        '<button class="btn wide" data-action="open-app-permissions" style="margin-top:10px">افتح إعدادات النظام</button>' +
      "</div>";
  }

  function saveDuration() {
    var h = Number((document.getElementById("rp-hours") || {}).value) || 0;
    var m = Number((document.getElementById("rp-mins") || {}).value) || 0;
    var total = h * 60 + m;
    if (total < 1) { showToast("حدّد دقيقة على الأقل"); return; }
    if (total > 24 * 60) total = 24 * 60;
    var value = read();
    write({ everyMinutes: total, nextAt: value.enabled ? Date.now() + total * 60000 : 0 });
    showToast("كل " + everyLabel(total));
    render();
  }

  document.addEventListener("click", function (event) {
    var el = event.target.closest ? event.target.closest("[data-rp]") : null;
    if (!el) return;
    var act = el.getAttribute("data-rp");
    if (act === "toggle") { event.preventDefault(); setEnabled(!read().enabled); return; }
    if (act === "now") { event.preventDefault(); speakNow(); return; }
    if (act === "cat") { event.preventDefault(); ui.cat = el.getAttribute("data-v") || ""; render(); return; }
    if (act === "pick") {
      event.preventDefault();
      write({ text: el.getAttribute("data-v") || DEFAULT.text });
      render();
      showToast("اختارت الذكر");
      return;
    }
    if (act === "every") {
      event.preventDefault();
      var mins = Number(el.getAttribute("data-v")) || 5;
      write({ everyMinutes: mins, nextAt: read().enabled ? Date.now() + mins * 60000 : 0 });
      render();
      return;
    }
    if (act === "save-dur") { event.preventDefault(); saveDuration(); return; }
  }, true);

  document.addEventListener("input", function (event) {
    if (event.target && event.target.id === "rp-q") {
      ui.q = event.target.value || "";
      render();
      var again = document.getElementById("rp-q");
      if (again) { try { again.focus(); } catch (error) {} }
    }
  });

  window.RPRepeat = {
    read: read, write: write, render: render, setEnabled: setEnabled, speakNow: speakNow, stop: stop,
    phrases: function () { return PHRASES; }, count: function () { return Object.keys(PHRASES).reduce(function (n, k) { return n + PHRASES[k].length; }, 0); }
  };

  function boot() {
    if (window.RP && typeof window.RP.register === "function") window.RP.register("dhikr-repeat", render);
    else if (window.SCREEN_RENDERERS) window.SCREEN_RENDERERS["dhikr-repeat"] = render;
    /* بنبلّغ الغلاف بالحالة المحفوظة أول ما الصفحة تقوم */
    setTimeout(function () { pushToBridge(read()); }, 1200);
  }
  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", boot);
  else boot();
})();
