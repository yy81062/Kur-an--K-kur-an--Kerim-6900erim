"""Derleme sirasinda erkek Turkce ses dosyalarini (Microsoft Edge neural ses: tr-TR-AhmetNeural) uretir.
Ucretsiz ve anahtarsizdir. Basarisiz olursa uygulama telefonun kendi sesine duser. Her zaman cikis kodu 0 doner."""
import asyncio, json, os, shutil, subprocess, sys, time, urllib.request

VOICE = os.environ.get("VOICE_NAME", "tr-TR-AhmetNeural")
MAX_MB = float(os.environ.get("VOICE_MAX_MB", "240"))
MAX_SEC = float(os.environ.get("VOICE_MAX_SEC", "7000"))
CONC = int(os.environ.get("VOICE_CONC", "8"))
KINDS = [k.strip() for k in os.environ.get("VOICE_KINDS", "x,m,t").split(",") if k.strip()]
OUT = os.environ.get("VOICE_OUT", "www/voice")

try:
    import edge_tts
except Exception as e:
    print("edge-tts kurulu degil, ses dosyalari uretilmeyecek:", e)
    sys.exit(0)

T0 = time.time()
TOTAL = [0]
HAVE = {"x": [], "m": [], "t": []}
FFMPEG = shutil.which("ffmpeg")


def over():
    return TOTAL[0] / 1e6 > MAX_MB or time.time() - T0 > MAX_SEC


def save_index():
    os.makedirs(OUT, exist_ok=True)
    with open(os.path.join(OUT, "index.json"), "w", encoding="utf-8") as f:
        json.dump(HAVE, f, ensure_ascii=False, separators=(",", ":"))


TRIM = ("silenceremove=start_periods=1:start_duration=0.02:start_threshold=-50dB:detection=peak,areverse,"
        "silenceremove=start_periods=1:start_duration=0.02:start_threshold=-50dB:detection=peak,areverse,"
        "loudnorm=I=-16:TP=-1.5:LRA=7")


def reencode(path, kind="m"):
    if not FFMPEG:
        return
    tmp = path + ".tmp.mp3"
    attempts = []
    if kind == "x":
        attempts.append(["-af", TRIM, "-ac", "1", "-ar", "24000", "-b:a", "48k"])
    attempts.append(["-ac", "1", "-ar", "24000", "-b:a", "32k"])
    for extra in attempts:
        try:
            subprocess.run([FFMPEG, "-y", "-loglevel", "error", "-i", path] + extra + [tmp], check=True, timeout=90)
            if os.path.exists(tmp) and os.path.getsize(tmp) > 500:
                os.replace(tmp, path)
                break
        except Exception:
            pass
        finally:
            if os.path.exists(tmp):
                os.remove(tmp)


def scan_existing():
    for kind in ("x", "m", "t"):
        d = os.path.join(OUT, kind)
        if not os.path.isdir(d):
            continue
        for f in os.listdir(d):
            fp = os.path.join(d, f)
            if f.endswith(".mp3") and os.path.getsize(fp) > 500:
                HAVE[kind].append(f[:-4])
                TOTAL[0] += os.path.getsize(fp)
    for k in HAVE:
        HAVE[k] = sorted(set(HAVE[k]))


async def synth(sem, kind, key, text):
    if not text or not text.strip():
        return False
    d = os.path.join(OUT, kind)
    os.makedirs(d, exist_ok=True)
    path = os.path.join(d, key + ".mp3")
    if key in HAVE[kind]:
        return True
    loop = asyncio.get_running_loop()
    async with sem:
        for i in range(4):
            try:
                await asyncio.wait_for(edge_tts.Communicate(text.strip(), VOICE).save(path), 120)
                if os.path.getsize(path) > 500:
                    await loop.run_in_executor(None, reencode, path, kind)
                    TOTAL[0] += os.path.getsize(path)
                    HAVE[kind].append(key)
                    return True
            except Exception as e:
                await asyncio.sleep(2 * (i + 1))
        if os.path.exists(path):
            os.remove(path)
    return False


def download_besmele():
    urls = ["https://cdn.islamic.network/quran/audio/128/ar.mahermuaiqly/1.mp3",
            "https://everyayah.com/data/MaherAlMuaiqly128kbps/001001.mp3",
            "https://everyayah.com/data/Maher_AlMuaiqly_64kbps/001001.mp3"]
    os.makedirs(os.path.join(OUT, "x"), exist_ok=True)
    path = os.path.join(OUT, "x", "besmele.mp3")
    for u in urls:
        try:
            req = urllib.request.Request(u, headers={"User-Agent": "kuran-build"})
            with urllib.request.urlopen(req, timeout=60) as r:
                data = r.read()
            if len(data) > 2000:
                with open(path, "wb") as f:
                    f.write(data)
                HAVE["x"].append("besmele")
                print("besmele indirildi:", u)
                return
        except Exception as e:
            print("besmele alinamadi:", u, e)


def narr(r):
    return "%s. %s %s Örnekler: %s." % (r["t"], r["s"], r["d"], ", ".join(e["r"] for e in r["ex"]))


async def main():
    scan_existing()
    HAVE_SET = {k: set(v) for k, v in HAVE.items()}
    for k in HAVE:
        HAVE[k] = list(HAVE[k])
    sem = asyncio.Semaphore(CONC)
    clips = json.load(open("voice_clips.json", encoding="utf-8"))
    tec = json.load(open("tecvit.json", encoding="utf-8"))
    if "x" in KINDS:
        await asyncio.gather(*[synth(sem, "x", k, v) for k, v in clips.items()])
        save_index()
        await asyncio.gather(*[synth(sem, "x", "tc_" + r["id"], narr(r)) for r in tec])
        save_index()
        if "besmele" not in HAVE["x"]:
            download_besmele()
        save_index()
        print("kisa ses dosyalari:", len(HAVE["x"]))
    if "m" not in KINDS and "t" not in KINDS:
        return
    if not os.path.exists("www/quran.json"):
        print("quran.json yok, meal/tefsir sesi atlandi")
        return
    q = json.load(open("www/quran.json", encoding="utf-8"))
    by = {}
    for a in q["ayahs"]:
        by.setdefault(a[1], []).append(a)
    for s in range(1, 115):
        if "m" not in KINDS or over():
            break
        await asyncio.gather(*[synth(sem, "m", "%03d%03d" % (a[1], a[2]), a[5]) for a in by.get(s, [])])
        save_index()
        if s % 10 == 0:
            print("meal sesi: sure", s, "toplam MB", round(TOTAL[0] / 1e6, 1), "sn", int(time.time() - T0))
    if "t" in KINDS and os.path.exists("www/tefsir.json") and not over():
        tf = json.load(open("www/tefsir.json", encoding="utf-8"))["s"]
        for s in range(1, 115):
            if over():
                break
            arr = tf[s - 1] if s - 1 < len(tf) else []
            await asyncio.gather(*[synth(sem, "t", "%03d%03d" % (s, i + 1), tx) for i, tx in enumerate(arr)])
            save_index()
            if s % 10 == 0:
                print("tefsir sesi: sure", s, "toplam MB", round(TOTAL[0] / 1e6, 1), "sn", int(time.time() - T0))
    print("bitti. meal:", len(HAVE["m"]), "tefsir:", len(HAVE["t"]), "MB:", round(TOTAL[0] / 1e6, 1))


try:
    asyncio.run(main())
except Exception as e:
    print("ses uretimi hatasi:", e)
finally:
    try:
        save_index()
    except Exception:
        pass
sys.exit(0)
