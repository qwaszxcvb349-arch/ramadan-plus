# Credits and audio licensing

Everything in RAMADAN+ that was not written by us, where it came from, and what its source says
about reuse. Read this before shipping the audio layer anywhere new.

## Quran text

Tanzil Uthmani, version 1.1, bundled verbatim in `core/quran/src/main/assets/quran/quran_uthmani.txt`
Tanzil Quran Metadata v1.0, the page division in `quran/pages.txt` and the juz division in `quran/juzs.txt`, CC BY 3.0
(sha256 `bf4f57b968d03f4131c070b1e285da9be0e0a108a21c910e872801ca273312c8`).

Terms (tanzil.net/docs/text_license, read 2026-12-10): CC BY 3.0. The text must be used verbatim,
without modification, with credit to Tanzil and a link back to tanzil.net.

## Prayer times

Computed on the device with the Adhan library (`com.batoulapps.adhan:adhan:1.2.0`, MIT licence).
Angles follow the Egyptian General Authority of Survey (19.5 / 17.5) because that is what Egyptian
timetables are published with; the library's own "Egyptian" preset uses 20 / 18 and was several
minutes off the published times.

## Recitation audio

Two sources are used. They are not equivalent, and the difference is a licensing difference.

### 1. cdn.islamic.network (AlQuran Cloud)

Terms, as they stood on 2026-12-10 (alquran.cloud/terms-and-conditions): free, no account, no API
key, per-ayah audio. Recitations remain the copyright of the reciters. The terms allow streaming,
embedding and downloading "for personal and educational use", state that reciters "may ask you to
remove them" if they are put in a commercial product, and ask apps to cache audio rather than
request the same files repeatedly. That is the basis for using this source. It is not an explicit
commercial licence.

### 2. everyayah.com

everyayah.com publishes no terms of use at all: there is no terms page, and the licence link its
own timing files point to (versebyversequran.com/site/license) returns 404. Files are served
openly and are used by a large number of Quran apps.

**Decision (owner-approved, 2026-12-10).** The product owner was told plainly that everyayah
publishes no terms, and approved shipping the reciters that exist only there anyway. This is a
decision made on his word, not a licence. It is recorded here so the choice is visible, and it is
to be revisited for the whole audio layer if the app ever becomes commercial.

### 3. Quran Foundation (word timings, and the recordings they belong to)

Quran Foundation's public API returns per-ayah segments for recitation ids 1-12. Those timings are
always paired with the recording they were measured against, which is why the app resolves that
file locally (see `TIMING_AUDIO_BASE`) instead of letting a timing failure swap in an everyayah
copy. Without the segments the app highlights the whole ayah.

Terms re-read on 2026-12-10 at api-docs.quran.com/legal/developer-terms (last updated 2026-11-20).
This replaces the earlier note in this file that their content was "non-commercial only": the
current terms allow a developer to charge for an application, sell subscriptions or in-app
purchases, show advertising and accept donations, provided Quran Foundation content is shown only
as part of the app's end-user experience, is not sold, sublicensed or redistributed as data, and
the app complies with the terms.

What that means for this app, in their words where it is specific:

- Recordings streamed straight from their audio hosts (audio.qurancdn.com, quranicaudio.com) are
  their content whether or not the API was used. Credit Quran Foundation and the reciter, do not
  rehost them, and keep downloaded files no longer than one week unless the end-user offline
  download conditions are met. This app streams and stores nothing, so the one-week rule does not
  bite yet.
- Font files and mushaf page images obtained from their APIs or documented CDN URLs may be cached
  or bundled if the developer keeps an active Developer Console account and credits Quran
  Foundation in a reasonably accessible place in the app or its credits, and only as part of the
  app, never as a separate download or asset package.
- Putting their content or raw API data into a public repository or downloadable data file counts
  as redistribution. The repository therefore holds none of it: no text, no audio, no segments,
  no fonts.
- The app itself must publish a privacy policy and terms of use.

Open, and the product owner's to decide: creating the Developer Console account, the in-app credit
line, and the privacy policy and terms pages. None of the three exists yet.

### Reciters and where each one comes from

| Reciter (Arabic) | Country | Source | Folder / edition | Word timings |
| --- | --- | --- | --- | --- |
| مشاري العفاسي | الكويت | CDN | ar.alafasy | yes (7) |
| عبد الباسط عبد الصمد (مرتل) | مصر | CDN | ar.abdulbasitmurattal | yes (2) |
| عبد الباسط عبد الصمد (مجود) | مصر | CDN | ar.abdulsamad | yes (1) |
| عبد الرحمن السديس | السعودية | CDN | ar.abdurrahmaansudais | yes (3) |
| عبد الله بصفر | السعودية | CDN | ar.abdullahbasfar | no |
| أبو بكر الشاطري | اليمن | CDN | ar.shaatree | yes (4) |
| أحمد بن علي العجمي | السعودية | CDN | ar.ahmedajamy | no |
| محمود خليل الحصري | مصر | CDN | ar.husary | yes (6) |
| محمود خليل الحصري (مجود) | مصر | CDN | ar.husarymujawwad | no |
| علي الحذيفي | السعودية | CDN | ar.hudhaify | no |
| ماهر المعيقلي | السعودية | CDN | ar.mahermuaiqly | no |
| محمد صديق المنشاوي (مرتل) | مصر | CDN | ar.minshawi | yes (9) |
| محمد صديق المنشاوي (مجود) | مصر | CDN | ar.minshawimujawwad | yes (8) |
| محمد أيوب | السعودية | CDN | ar.muhammadayyoub | no |
| محمد جبريل | مصر | CDN | ar.muhammadjibreel | no |
| سعود الشريم | السعودية | CDN | ar.saoodshuraym | yes (10) |
| أيمن سويد | سوريا | CDN | ar.aymanswoaid | no |
| ياسر الدوسري | السعودية | everyayah | Yasser_Ad-Dussary_128kbps | no |
| ناصر القطامي | السعودية | everyayah | Nasser_Alqatami_128kbps | no |
| عبد الله عواد الجهني | السعودية | everyayah | Abdullaah_3awwaad_Al-Juhaynee_128kbps | no |
| سعد الغامدي | السعودية | everyayah | Ghamadi_40kbps | no |
| سهل ياسين | السعودية | everyayah | Sahl_Yassin_128kbps | no |
| صلاح البدير | السعودية | everyayah | Salah_Al_Budair_128kbps | no |
| عبد الله المطرود | السعودية | everyayah | Abdullah_Matroud_128kbps | no |
| محسن القاسم | السعودية | everyayah | Muhsin_Al_Qasim_192kbps | no |
| إبراهيم الأخضر | السعودية | everyayah | Ibrahim_Akhdar_32kbps | no |
| فارس عباد | اليمن | everyayah | Fares_Abbad_64kbps | no |
| محمد الطبلاوي | مصر | everyayah | Mohammad_al_Tablaway_128kbps | yes (11) |
| مصطفى إسماعيل | مصر | everyayah | Mustafa_Ismail_48kbps | no |
| محمود علي البنا | مصر | everyayah | mahmoud_ali_al_banna_32kbps | no |
| أحمد نعينع | مصر | everyayah | Ahmed_Neana_128kbps | no |
| علي حجاج السويسي | مصر | everyayah | Ali_Hajjaj_AlSuesy_128kbps | no |
| كريم منصوري | إيران | everyayah | Karim_Mansoori_40kbps | no |
| شهريار پرهيزكار | إيران | everyayah | Parhizgar_48kbps | no |
| محمود خليل الحصري (المعلم) | مصر | everyayah | Husary_Muallim_128kbps | yes (12) |

Every row was verified on 2026-12-10 by fetching two ayahs of real audio (001001 and 002255 for
everyayah, ayah 262 on the CDN) and confirming HTTP 200 with an audio content type. Country comes
from the reciter's Arabic Wikipedia article or Wikidata's country-of-citizenship field.

Husary (المعلم), the slowed teaching recitation, is the default for the kids' teaching mode.

### Not yet in the catalogue

Nine reciters have verified, playing audio but no country I could confirm from a source:
هاني الرفاعي, علي جابر, خليفة الطنيجي, صلاح بوخاطر, عزيز عليلي, ياسر سلامة, أكرم العلاقمي,
خالد القحطاني, إبراهيم الدوسري (ورش). Arabic Wikipedia has no article for seven of them, and
Wikidata only returns namesakes. They go in once their country is confirmed rather than guessed.

## The iqama recording

`webapp/src/main/res/raw/iqama.mp3` — the call that says «قد قامت الصلاة», 19.71 s, 237,341 bytes,
MP3 96 kbps mono. Taken from the site's own `sounds/iqama.mp3` on 2026-12-19, which is the same file.

| file | what it is | who made it | licence |
|---|---|---|---|
| `iqama.mp3` | "Iqama during Ramadan" | daSupremo | CC BY-SA 4.0 |

Reported as Wikimedia Commons, author daSupremo. **The Commons file page itself was not confirmed
from here** (the category page for Iqama carries only an image, and the file page URL is not known
yet), so the source line above is the site's copy and the credit as it was given, not a verified
Commons URL. It goes in as a verified link once the file page is in hand.

CC BY-SA 4.0 makes the credit and the licence a condition of shipping the file, and share-alike
covers the file itself. The credits screen in the app has to name it and link
https://creativecommons.org/licenses/by-sa/4.0/ — a line in this repository is not where a listener
can read it.

## The adhan recordings

Three recordings are bundled in `app/src/main/res/raw/`, each cut where the call ends and encoded
Opus 32 kbps mono 48 kHz, with no other processing. The default is the first.

| file | what it is | who made it | licence |
|---|---|---|---|
| `adhan_makkah_maghrib.ogg` | Maghrib adhan at the Masjid al-Haram, Makkah, 25 Feb 2012 | filmed by 3omar Faruq | CC BY 3.0 |
| `adhan_cc0_beautiful.ogg` | "Beautiful adhan" | Adam-synagda | CC0 1.0 (no attribution required; credited anyway) |
| `adhan_makkah_2013.ogg` | Adhan at the Great Mosque of Mecca, 21 Jan 2013 | filmed by Seyfula Islam | CC BY 3.0 |

Sources, all three confirmed present on 2026-12-11 through the Commons API:

- https://commons.wikimedia.org/wiki/File:Maghrib_Adhan_at_the_Masjid_al_Haram,_Mecca_-_25_Feb,_2012.webm
- https://commons.wikimedia.org/wiki/File:Beautiful_adhan.ogg
- https://commons.wikimedia.org/wiki/File:Adhan,_Great_Mosque_of_Mecca_-_Jan_21,_2013.webm

Licence texts: https://creativecommons.org/licenses/by/3.0/ and
https://creativecommons.org/publicdomain/zero/1.0/

The credit is the filmer, not a guessed muezzin: the Commons pages name who filmed the video, and
none of them names the person who called. The same three lines are on the About credits page in the
app, with the source URLs, because CC BY makes the credit a condition of shipping the file and a
credits page in a repository is not where a listener can read it.

How each was cut, measured rather than guessed (RMS per 0.25 s, 8 kHz mono):

- CC0 "Beautiful adhan": the call ends at 151.5 s and the recording fades to near silence after it.
- Makkah 2013: a real pause runs 193.0-195.25 s; the file then resumes and stops mid-phrase at
  197.09 s, so the cut is at the pause and the truncated fragment is not shipped.
- Makkah Maghrib 2012: no silence anywhere in the file (continuous crowd noise), the level falls
  from speech to the noise floor between 289 s and 291 s, and the cut is at 291.0 s.

Speech recognition could not help with any of them ("no speech detected" on the extracted tails),
so these cut points come from the level envelope, not from a transcript. If a listener says an
ending sounds clipped, the file to re-cut is the one named above, and the original is still in the
project's download folder.
