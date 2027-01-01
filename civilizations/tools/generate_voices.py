#!/usr/bin/env python3
"""Makes the voices of the Endermen: the clips in tools/voices, and more speakers in an invented language spoken by the Kokoro voice model.

  pip install kokoro-onnx scipy      (ffmpeg with libvorbis must be installed)
  python3 tools/generate_voices.py <folder with kokoro-v1.0.onnx and voices-v1.0.bin>

Four groups: man and woman for everybody, wise_man and wise_woman for elders and sentinels.
"""
import json, subprocess, sys
from pathlib import Path
import numpy as np
from scipy.signal import butter, fftconvolve, resample_poly, sosfilt

ROOT = Path(__file__).resolve().parent
ASSETS = ROOT.parent / "src/main/resources/assets/civilizations"
OUT = ASSETS / "sounds/enderman"
RATE = 44100
# clips of tools/voices: a short cry, a question, a remark and a longer sentence by each of four speakers
CLIPS = {"woman": 1, "wise_woman": 5, "man": 9, "wise_man": 13}
# voice, accent, semitones, tempo
SPEAKERS = {
    "woman": [("bf_emma", "en-gb", 0.8, 1.0), ("bf_lily", "en-gb", 0.3, 1.0), ("ff_siwis", "fr-fr", 0.0, 1.0)],
    "wise_woman": [("bf_isabella", "en-gb", -3.0, 0.86), ("if_sara", "it", -3.5, 0.88), ("ef_dora", "es", -3.5, 0.86)],
    "man": [("bm_george", "en-gb", -1.5, 0.95), ("bm_lewis", "en-gb", -1.0, 0.95), ("im_nicola", "it", -1.5, 0.95)],
    "wise_man": [("bm_daniel", "en-gb", -7.0, 0.82), ("bm_fable", "en-gb", -8.0, 0.82), ("em_alex", "es", -7.0, 0.84)],
}
TEXT = {
    "idle": [["Selun a thara.", "Mira noven, ilu dara."], ["Oveth nalu sen.", "Isha vel doren."], ["Luma ori seth.", "Thalen, mira vo."]],
    "greet": [["Vaela, orin?"], ["Sei vaela?"], ["Orin, sei mira?"]],
    "angry": [["Nai! Veth kara!"], ["Kara nai doth!"], ["Veth! Nai ora!"]],
    "hurt": [["Nai!"], ["Keth!"], ["Dah!"]],
    "death": [["Luma... nai."], ["Ori... selun."], ["Thara... vo."]],
}
# as loud as the Endermen of the game
LEVEL = {"idle": 0.18, "greet": 0.18, "angry": 0.25, "hurt": 0.21, "death": 0.19}


def ffmpeg(x, filters):
    run = subprocess.run(["ffmpeg", "-v", "error", "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "-", "-af", filters, "-f", "f32le", "-"],
                         input=x.astype("<f4").tobytes(), capture_output=True, check=True)
    return np.frombuffer(run.stdout, "<f4")


def shift(x, semitones, tempo=1.0):
    f = 2 ** (semitones / 12)
    return ffmpeg(x, f"asetrate={RATE * f},aresample={RATE},atempo={tempo / f}")


def trim(x):
    loud = np.flatnonzero(np.abs(x) > 0.012 * max(1e-6, np.abs(x).max()) + 0.002)
    return x[max(0, loud[0] - 300): loud[-1] + 1500] if len(loud) else x


def finish(x, kind, wise):
    if kind == "angry":
        low = sosfilt(butter(2, 1100, fs=RATE, output="sos"), shift(x, -12))
        n = min(len(x), len(low))
        x = np.tanh(2.2 * (x[:n] + 0.6 * low[:n]) / max(1e-6, np.abs(x).max()))
    if kind == "death":
        x = shift(x, -2.0, 0.8)
        x = x * np.linspace(1, 0.25, len(x))
    # the emptiness of the End answers softly
    seconds = 0.9 if wise or kind == "death" else 0.6
    t = np.arange(int(RATE * seconds)) / RATE
    tail = np.random.default_rng(3).normal(size=len(t)) * np.exp(-t * 7)
    tail = sosfilt(butter(2, [300, 3800], "band", fs=RATE, output="sos"), tail)
    tail[: int(0.03 * RATE)] = 0
    dry = np.pad(x, (0, len(t)))
    wet = fftconvolve(dry, tail / np.sqrt((tail ** 2).sum()))[: len(dry)]
    x = dry + (0.22 if wise else 0.15) * wet
    loud = np.abs(dry) > 0.05 * np.abs(dry).max()
    x = x * LEVEL[kind] / np.sqrt((dry[loud] ** 2).mean())
    x = 0.92 * np.tanh(x / 0.92)
    fade = int(0.15 * RATE)
    x[-fade:] *= np.linspace(1, 0, fade)
    return x


def write(group, kind, number, x):
    path = OUT / group / f"{kind}{number}.ogg"
    path.parent.mkdir(parents=True, exist_ok=True)
    subprocess.run(["ffmpeg", "-y", "-v", "error", "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "-", "-c:a", "libvorbis", "-q:a", "4",
                    "-map_metadata", "-1", str(path)], input=x.astype("<f4").tobytes(), check=True)


def main(models):
    from kokoro_onnx import Kokoro
    model = Kokoro(f"{models}/kokoro-v1.0.onnx", f"{models}/voices-v1.0.bin")
    sounds = {}
    for group, speakers in SPEAKERS.items():
        wise = group.startswith("wise")
        files = {kind: [] for kind in TEXT}
        for offset, kinds in enumerate((("hurt",), ("idle", "greet"), ("idle", "angry"), ("idle", "death"))):
            raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(ROOT / f"voices/clip_{CLIPS[group] + offset:02d}.ogg"), "-ar", str(RATE), "-ac", "1",
                                  "-f", "f32le", "-"], capture_output=True, check=True).stdout
            clip = trim(np.frombuffer(raw, "<f4"))
            if group == "wise_man":
                clip = shift(clip, -3.5, 0.9)
            for kind in kinds:
                files[kind].append(clip)
        for number, (voice, accent, pitch, tempo) in enumerate(speakers):
            for kind, texts in TEXT.items():
                for text in texts[number]:
                    raw, rate = model.create(text, voice=voice, speed=1.0, lang=accent)
                    files[kind].append(shift(trim(resample_poly(raw, RATE, rate)), pitch, tempo * (1.12 if kind in ("hurt", "angry") else 1)))
        for kind, clips in files.items():
            names = []
            for number, clip in enumerate(clips, 1):
                write(group, kind, number, finish(clip, kind, wise))
                names.append(f"civilizations:enderman/{group}/{kind}{number}")
            what = {"idle": "speaks", "greet": "speaks"}.get(kind, kind)
            sounds[f"enderman.{group}.{kind}"] = {"subtitle": f"subtitles.civilizations.enderman.{what}", "sounds": names}
    (ASSETS / "sounds.json").write_text(json.dumps(sounds, indent=2) + "\n")
    print(sum(len(s["sounds"]) for s in sounds.values()), "sounds")


if __name__ == "__main__":
    main(sys.argv[1])
