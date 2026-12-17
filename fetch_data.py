"""Derleme sirasinda tam Kur'an verisini (Arapca + Turkce Diyanet meali + Ingilizce + Latin okunus) indirir
ve www/quran.json olarak uygulamanin icine gomer. Basarisiz olursa uygulama ilk acilista internetten ceker."""
import json, re, sys, time, urllib.request

BASE = "https://api.alquran.cloud/v1/quran/"

def get(ed):
    for i in range(5):
        try:
            req = urllib.request.Request(BASE + ed, headers={"User-Agent": "hafiz-yusuf-build"})
            with urllib.request.urlopen(req, timeout=120) as r:
                return json.loads(r.read().decode("utf-8"))["data"]
        except Exception as e:
            print("tekrar deneniyor", ed, e)
            time.sleep(3 * (i + 1))
    raise RuntimeError("indirilemedi: " + ed)

def strip(w):
    return re.sub("[\u064B-\u065F\u0670]", "", w)

def conv(ar, tr, en, tl=None):
    surahs = [{"n": s["number"], "name": s["name"], "en": s["englishName"],
               "ent": s["englishNameTranslation"], "ty": s["revelationType"], "c": len(s["ayahs"])}
              for s in ar["surahs"]]
    ayahs = []
    for i, s in enumerate(ar["surahs"]):
        for k, a in enumerate(s["ayahs"]):
            x = a["text"]
            if s["number"] not in (1, 9) and k == 0:
                w = x.split(" ")
                if len(w) > 4 and strip(w[0]) == "بسم":
                    x = " ".join(w[4:])
            ayahs.append([a["number"], s["number"], a["numberInSurah"], a.get("juz", 0), x,
                          tr["surahs"][i]["ayahs"][k]["text"], en["surahs"][i]["ayahs"][k]["text"],
                          tl["surahs"][i]["ayahs"][k]["text"] if tl else "", a.get("page", 0)])
    return {"surahs": surahs, "ayahs": ayahs}

try:
    ar, tr, en = get("quran-uthmani"), get("tr.diyanet"), get("en.sahih")
    try:
        tl = get("en.transliteration")
    except Exception as e:
        print("okunus verisi alinamadi:", e)
        tl = None
    db = conv(ar, tr, en, tl)
    assert len(db["surahs"]) == 114 and len(db["ayahs"]) == 6236, (len(db["surahs"]), len(db["ayahs"]))
    with open("www/quran.json", "w", encoding="utf-8") as f:
        json.dump(db, f, ensure_ascii=False, separators=(",", ":"))
    print("quran.json hazir:", len(db["ayahs"]), "ayet")
except Exception as e:
    print("UYARI: veri gomulemedi, uygulama internetten yukleyecek:", e)
    sys.exit(0)


# ---- Turkce tefsir (Muhtasar Tefsir - QuranEnc) ----
def enc(key, s):
    req = urllib.request.Request("https://quranenc.com/api/v1/translation/sura/%s/%d" % (key, s),
                                 headers={"User-Agent": "hafiz-yusuf-build"})
    with urllib.request.urlopen(req, timeout=60) as r:
        return json.loads(r.read().decode("utf-8")).get("result", [])

def clean(x):
    x = re.sub(r"<[^>]+>", "", x or "")
    x = re.sub(r"\[\d+\]", "", x)
    return re.sub(r"\s+", " ", x).strip()

def discover():
    keys = []
    try:
        req = urllib.request.Request("https://quranenc.com/api/v1/translations/list/tr",
                                     headers={"User-Agent": "hafiz-yusuf-build"})
        with urllib.request.urlopen(req, timeout=60) as r:
            d = json.loads(r.read().decode("utf-8"))
        items = d.get("translations", d) if isinstance(d, dict) else d
        for it in items:
            k = it.get("key", "") if isinstance(it, dict) else ""
            if k and ("mokhtasar" in k or "tafsir" in k or "tefsir" in k):
                keys.append(k)
    except Exception as e:
        print("tefsir listesi alinamadi:", e)
    return keys + ["turkish_mokhtasar", "turkish_rwwad"]

try:
    counts = [s["c"] for s in db["surahs"]]
    done = False
    for key in discover():
        try:
            if len(enc(key, 1)) < 7:
                continue
            out = []
            for s in range(1, 115):
                arr = [""] * counts[s - 1]
                for x in enc(key, s):
                    k = int(x.get("aya", 0)) - 1
                    if 0 <= k < len(arr):
                        arr[k] = clean(x.get("translation", ""))
                out.append(arr)
            with open("www/tefsir.json", "w", encoding="utf-8") as fh:
                json.dump({"key": key, "title": key, "s": out}, fh, ensure_ascii=False, separators=(",", ":"))
            print("tefsir hazir:", key)
            done = True
            break
        except Exception as e:
            print("tefsir anahtari basarisiz:", key, e)
    if not done:
        print("UYARI: tefsir verisi gomulemedi")
except NameError:
    print("UYARI: Kuran verisi yok, tefsir atlandi")
