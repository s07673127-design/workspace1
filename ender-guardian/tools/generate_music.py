#!/usr/bin/env python3
"""Composes and plays "Ender Song", the record she dances to: 120 beats a minute, so that a beat lasts exactly ten ticks.

  python3 tools/generate_music.py      (needs numpy, scipy and ffmpeg with libvorbis)
"""
import subprocess
from pathlib import Path

import numpy as np
from scipy.signal import butter, fftconvolve, sosfilt

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/assets/enderguardian/sounds/records/ender_song.ogg"
RATE = 44100
BEAT = 0.5
BARS = 44
rng = np.random.default_rng(4)
length = int((BARS * 4 * BEAT + 3) * RATE)
dry, wet, bass_bus = np.zeros(length), np.zeros(length), np.zeros(length)

# D minor with a bright turn: Dm, B flat, F, C and, in the middle part, Gm, B flat, Dm, A.
CHORDS = {"Dm": (50, 53, 57), "Bb": (46, 50, 53), "F": (53, 57, 60), "C": (48, 52, 55), "Gm": (43, 46, 50), "A": (45, 49, 52)}
VERSE, MIDDLE = ["Dm", "Bb", "F", "C"], ["Gm", "Bb", "Dm", "A"]
# (beat, length, note) over four bars
HOOK = [(0, 1.5, 74), (1.5, .5, 77), (2, 1, 81), (3, .5, 79), (3.5, .5, 77), (4, 1.5, 74), (5.5, .5, 77), (6, 2, 70 + 12), (8, 1.5, 81), (9.5, .5, 79),
        (10, 1, 77), (11, .5, 76), (11.5, .5, 77), (12, 1.5, 79), (13.5, .5, 76), (14, 1.5, 72)]
ANSWER = [(0, 1, 79), (1, 1, 82), (2, 1, 81), (3, 1, 79), (4, 1, 77), (5, 1, 81), (6, 1.5, 82), (8, 1, 81), (9, .5, 77), (9.5, .5, 74), (10, 2, 77),
          (12, 1, 76), (13, 1, 73), (14, 1.5, 76)]


def hz(note):
    return 440 * 2 ** ((note - 69) / 12)


def env(n, attack, release, decay=0.0):
    t = np.arange(n) / RATE
    e = np.minimum(1, t / attack) * np.minimum(1, (n / RATE - t) / release)
    return np.clip(e, 0, 1) * np.exp(-t * decay)


def add(bus, at, sound, gain):
    start = int(at * RATE)
    end = min(length, start + len(sound))
    bus[start:end] += sound[: end - start] * gain


def lowpass(x, cut):
    return sosfilt(butter(2, cut, fs=RATE, output="sos"), x)


def lead(note, seconds):
    """A glassy flute: few overtones and a vibrato that comes in late."""
    n = int(seconds * RATE)
    t = np.arange(n) / RATE
    phase = 2 * np.pi * np.cumsum(hz(note) * (1 + 0.006 * np.minimum(1, t * 3) * np.sin(2 * np.pi * 5.4 * t))) / RATE
    x = np.sin(phase) + 0.34 * np.sin(2 * phase) + 0.16 * np.sin(3 * phase) + 0.05 * np.sin(5 * phase)
    return x * env(n, 0.03, 0.12, 0.5)


def pluck(note, seconds=0.34):
    n = int(seconds * RATE)
    t = np.arange(n) / RATE
    f = hz(note)
    return sum(np.sin(2 * np.pi * f * k * t) * np.exp(-t * (7 + 5 * k)) / k for k in range(1, 7)) * env(n, 0.003, 0.05)


def pad(notes, seconds):
    n = int(seconds * RATE)
    t = np.arange(n) / RATE
    x = np.zeros(n)
    for note in notes:
        for detune in (-0.08, 0.0, 0.08):
            f = hz(note + 12 + detune)
            x += sum(np.sin(2 * np.pi * f * k * t + rng.random() * 6.28) / k for k in range(1, 6))
    return lowpass(x, 1500) * env(n, 0.25, 0.35)


def bass(note, seconds):
    n = int(seconds * RATE)
    t = np.arange(n) / RATE
    f = hz(note)
    return np.tanh(1.6 * (np.sin(2 * np.pi * f * t) + 0.45 * np.sin(4 * np.pi * f * t) + 0.2 * np.sin(6 * np.pi * f * t))) * env(n, 0.006, 0.05, 2.2)


def kick():
    t = np.arange(int(0.32 * RATE)) / RATE
    return np.sin(2 * np.pi * (46 * t + 9 * (1 - np.exp(-t * 28)))) * np.exp(-t * 11)


def clap():
    t = np.arange(int(0.22 * RATE)) / RATE
    x = sosfilt(butter(2, [900, 5200], "band", fs=RATE, output="sos"), rng.normal(size=len(t)))
    return x * (np.exp(-t * 24) + 0.6 * np.exp(-np.abs(t - 0.012) * 300) + 0.6 * np.exp(-np.abs(t - 0.024) * 300))


def hat(decay):
    t = np.arange(int(0.12 * RATE)) / RATE
    return sosfilt(butter(4, 7000, "high", fs=RATE, output="sos"), rng.normal(size=len(t))) * np.exp(-t * decay)


# 4 intro, 8 verse, 8 with drums and hook, 8 middle, 12 full, 4 end
for bar in range(BARS):
    at = bar * 4 * BEAT
    middle = 20 <= bar < 28
    chord = CHORDS[(MIDDLE if middle else VERSE)[bar % 4]] if bar < BARS - 2 else CHORDS["Dm"]
    drums, full = 4 <= bar < 42 and not (20 <= bar < 22), 12 <= bar < 20 or 28 <= bar < 40
    add(wet, at, pad(chord, 4 * BEAT + 0.3), 0.020 if bar >= 4 else 0.030)
    if bar < 42:
        order = (0, 1, 2, 1, 0, 2, 1, 2)
        for i in range(16 if full else 8):
            step = 4 * BEAT / (16 if full else 8)
            add(wet, at + i * step, pluck(chord[order[i % 8]] + 24 + (12 if full and i % 8 == 5 else 0)), 0.060)
    if 2 <= bar < 42:
        for beat, size, up in ((0, .7, 0), (1, .4, 0), (1.5, .5, 12), (2.5, .5, 0), (3, .45, 7), (3.5, .45, 12)):
            add(bass_bus, at + beat * BEAT, bass(chord[0] - 12 + up, size * BEAT * 1.6), 0.20)
    if drums:
        for beat in range(4):
            add(dry, at + beat * BEAT, kick(), 0.62)
            add(dry, at + (beat + 0.5) * BEAT, hat(38), 0.10)
            if full:
                add(dry, at + (beat + 0.25) * BEAT, hat(80), 0.05)
                add(dry, at + (beat + 0.75) * BEAT, hat(80), 0.05)
            if beat % 2 and bar >= 8:
                add(dry, at + beat * BEAT, clap(), 0.20)
        if bar % 8 == 3 or bar == 19:
            for i in range(4):
                add(dry, at + (3 + i / 4) * BEAT, clap(), 0.09 + 0.03 * i)
for start, tune, up in ((8, HOOK, 0), (12, HOOK, 0), (16, HOOK, 0), (20, ANSWER, 0), (24, ANSWER, 0), (28, HOOK, 0), (32, HOOK, 0), (36, HOOK, 0)):
    for beat, size, note in tune:
        add(wet, (start * 4 + beat) * BEAT, lead(note + up, size * BEAT + 0.05), 0.125)
        if start >= 32:
            add(wet, (start * 4 + beat) * BEAT, lead(note - 12, size * BEAT + 0.05), 0.060)
add(wet, 40 * 4 * BEAT, lead(74, 6 * BEAT), 0.12)
add(wet, 42 * 4 * BEAT, lead(81, 7 * BEAT), 0.08)

t = np.arange(int(1.9 * RATE)) / RATE
hall = sosfilt(butter(2, [250, 5200], "band", fs=RATE, output="sos"), rng.normal(size=len(t))) * np.exp(-t * 3.2)
hall /= np.sqrt((hall ** 2).sum())
beat_time = (np.arange(length) / RATE) % BEAT
duck = np.where((np.arange(length) / RATE > 16 * BEAT) & (np.arange(length) / RATE < 42 * 4 * BEAT), 0.55 + 0.45 * np.minimum(1, beat_time / 0.22), 1.0)
mix = dry + bass_bus * duck + (wet + 0.35 * fftconvolve(wet, hall)[:length]) * (0.4 + 0.6 * duck)
mix = np.tanh(mix / np.abs(mix).max() * 2.0)
mix = mix / np.abs(mix).max() * 0.82
mix[-int(1.5 * RATE):] *= np.linspace(1, 0, int(1.5 * RATE))
OUT.parent.mkdir(parents=True, exist_ok=True)
subprocess.run(["ffmpeg", "-v", "error", "-y", "-f", "f32le", "-ar", str(RATE), "-ac", "1", "-i", "-", "-c:a", "libvorbis", "-q:a", "4",
                "-map_metadata", "-1", str(OUT)], input=mix.astype("<f4").tobytes(), check=True)
print(f"{length / RATE:.1f} s, {length / RATE * 20:.0f} ticks, rms {np.sqrt((mix ** 2).mean()):.3f}")
