# أذكار النوم — the thirteen rows, read off the book

Chapter ٢٨ of حصن المسلم, shamela pages 67-75 (printed 68-76). The chapter opens mid-page, so the
range starts at 67: page 68 would have begun inside the first remembrance.

Book items ٩٩ to ١١١, in the book's order.

| # | id | Short title | Repeat | Page (shamela) | Reference (the book's footnote, shortened) |
| --- | --- | --- | --- | --- | --- |
| ١ | sleep_three_quls | الإخلاص والفلق والناس | 3 | 69 | البخاري مع الفتح ٩/٦٢ برقم ٥٠١٧، ومسلم برقم ٢١٩٢ |
| ٢ | sleep_ayat_al_kursi | آية الكرسي | 1 | 69 | البقرة ٢٥٥؛ البخاري مع الفتح ٤/٤٨٧ برقم ٢٣١١ |
| ٣ | sleep_baqara_end | خواتيم البقرة | 1 | 71 | البخاري مع الفتح ٩/٩٤ برقم ٤٠٠٨، ومسلم ١/٥٥٤ برقم ٨٠٧ (البقرة ٢٨٥-٢٨٦) |
| ٤ | sleep_bismika_rabbi | باسمك ربي وضعت جنبي | 1 | 71 | البخاري مع الفتح ١١/١٢٦ برقم ٦٣٢٠، ومسلم ٤/٢٠٨٤ برقم ٢٧١٤ |
| ٥ | sleep_khalaqta_nafsi | اللهم إنك خلقت نفسي | 1 | 72 | مسلم ٤/٢٠٨٣ برقم ٢٧١٢، وأحمد ٢/٧٩ برقم ٥٥٠٢ |
| ٦ | sleep_qini_adhabak | اللهم قني عذابك | 1 | 72 | أبو داود ٤/٣١١ برقم ٥٠٤٥، والترمذي برقم ٣٣٩٨ |
| ٧ | sleep_amutu_ahya | باسمك اللهم أموت وأحيا | 1 | 72 | البخاري مع الفتح ١١/١١٣ برقم ٦٣٢٤، ومسلم ٤/٢٠٨٣ برقم ٢٧١١ |
| ٨ | sleep_tasbih | التسبيح والتحميد والتكبير | 33+33+34 | 73 | البخاري مع الفتح ٧/٧١ برقم ٣٧٠٥، ومسلم ٤/٢٠٩١ برقم ٢٧٢٦ |
| ٩ | sleep_rabb_ssamawat | اللهم رب السماوات السبع | 1 | 74 | مسلم ٤/٢٠٨٤ برقم ٢٧١٣ |
| ١٠ | sleep_atamana | الحمد لله الذي أطعمنا وسقانا | 1 | 74 | مسلم ٤/٢٠٨٥ برقم ٢٧١٥ |
| ١١ | sleep_alim_alghayb | اللهم عالم الغيب والشهادة | 1 | 75 | أبو داود ٤/٣١٧ برقم ٥٠٦٧، والترمذي برقم ٣٦٢٩ |
| ١٢ | sleep_surat_al_mulk | سورة الملك والسجدة | 1 | 75 | الترمذي برقم ٣٤٠٤، والنسائي في عمل اليوم والليلة برقم ٧٠٧ |
| ١٣ | sleep_aslamtu | اللهم أسلمت نفسي إليك | 1 | 75 | مسلم ٤/٢٠٨١ برقم ٢٧١٠ (والوضوء والاضطجاع على الشق الأيمن قبله) |

## Notes on the mapping, so it can be checked

- **Item ١** is the three Quls recited into the cupped hands and wiped over the body, three times. The
  repeat belongs to the act, not to one surah, so it is one row with repeat 3.
- **Item ٨** prints the counts inside the wording («ثلاثاً وثلاثين» … «أربعاً وثلاثين»), which is the book's
  editorial instruction, not recited text; it moves to `printedRepeat` the way section 27's instructions
  did. The app's counter therefore counts 33 + 33 + 34 taps, not three.
- **Item ١٣** opens with an instruction (make wudu, lie on the right side, then say this). It goes in
  the note, and the recited text keeps only the supplication.
- **Two footnotes on page 71** belong to different items: the first («من قرأهما في ليلة كفتاه») is item
  ٣'s, the second (the hadith about shaking the bed) is a note on item ٤ and is not its reference.
- **Pages 68 and 70 carry no footnote at all**, which is why items ١ and ٣ are attributed to 69 and 71 -
  the page their own footnote sits on, not the page their wording starts on. That is the same rule
  section 27 follows, so the existing page check keeps working.
