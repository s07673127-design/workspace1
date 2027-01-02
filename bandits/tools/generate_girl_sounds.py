#!/usr/bin/env python3
"""Makes the voice and the armour of the iron golem that looks like a woman (needs numpy and ffmpeg).

  python3 tools/generate_girl_sounds.py <folder>      (the same folder of recordings as for generate_sounds.py)

Battle cries and answers: 0 A.D. (Latin and Greek); pain, death and mace: Battle for Wesnoth; the clank of the armour is calculated.
"""
import json
import sys
from pathlib import Path

import numpy as np

import generate_sounds as g

ROOT = Path(__file__).resolve().parent.parent / "src/main/resources/girl_pack"
R = g.RATE
g.OUT = ROOT / "assets/bandits/sounds/girl"


def clank(seed, length=0.22, low=900.0, tight=26.0):
    """Two plates that touch: a few ringing tones that do not fit together, and a short scratch."""
    r = np.random.default_rng(seed)
    t = np.arange(int(R * length)) / R
    x = np.zeros_like(t)
    for start in (0.0, 0.018 + 0.03 * r.random()):
        late = np.maximum(t - start, 0)
        on = t >= start
        for _ in range(9):
            f = low * (1 + 5.5 * r.random() ** 1.4)
            x += on * np.sin(2 * np.pi * f * late + r.random() * 6) * np.exp(-late * tight * (0.7 + f / 2500)) * r.uniform(0.3, 1.0)
        noise = np.diff(r.normal(size=len(t) + 1))
        x += on * noise * np.exp(-late * 160) * 1.1
    x[:40] *= np.linspace(0, 1, 40)
    return x / np.abs(x).max()


def boot(seed):
    """A heavy boot on the ground."""
    r = np.random.default_rng(seed)
    t = np.arange(int(R * 0.2)) / R
    body = np.sin(2 * np.pi * (62 + 30 * np.exp(-t * 40)) * t) * np.exp(-t * 26)
    grit = np.convolve(r.normal(size=len(t)), np.ones(14) / 14, "same") * np.exp(-t * 34) * 1.6
    return body + grit


def mix(*parts):
    """Each part: sound, loudness, start in seconds."""
    out = np.zeros(max(int(s * R) + len(x) for x, _, s in parts))
    for x, loud, s in parts:
        a = int(s * R)
        out[a:a + len(x)] += x / np.abs(x).max() * loud
    return out


def main(folder):
    rec = lambda clip, longest=1.5: g.phrase(g.recording(folder, clip), longest)
    made = {}

    def save(kind, x, level):
        n = made[kind] = made.get(kind, 0) + 1
        seconds = g.save(f"{kind}{n}", x, level)
        print(f"{kind}{n} {seconds:.2f}s")

    swing, mace = rec("mace-miss", 0.7), rec("mace", 0.8)
    for clip in ("latin/civ_female_attack_1", "latin/civ_female_go_out_against_1", "greek/civ_female_attack_1", "greek/civ_female_attack_2",
                 "greek/civ_female_go_out_against_1", "greek/civ_female_go_out_against_2"):
        save("attack", mix((rec(clip, 1.4), 1.0, 0.0), (swing, 0.35, 0.05), (mace, 0.45, 0.16)), 0.19)
    for i in range(3):
        save("swing", mix((rec(f"human-female-hit-{i + 1}", 0.35), 0.35, 0.0), (swing, 0.6, 0.02), (mace, 0.9, 0.13)), 0.17)
        save("hurt", mix((rec(f"human-female-hit-{i + 1}"), 1.0, 0.02), (clank(10 + i), 0.45, 0.0)), 0.17)
        save("death", mix((rec(f"human-female-die-{i + 1}", 2.2), 1.0, 0.0), (clank(20 + i, 0.4, 600, 12), 0.35, 0.55), (boot(20 + i), 0.5, 0.6)), 0.17)
        save("damage", mix((clank(30 + i, 0.45, 500, 11), 1.0, 0.0), (mace, 0.5, 0.0)), 0.15)
    for clip in ("latin/civ_female_my_lord_1", "greek/civ_female_my_lord_1", "greek/civ_female_my_lord_2"):
        save("thanks", mix((clank(40 + len(clip), 0.35, 1100, 14), 0.4, 0.0), (rec(clip), 1.0, 0.22)), 0.15)
    for i in range(6):
        save("step", mix((boot(50 + i), 1.0, 0.0), (clank(60 + i, 0.16, 1300, 42), 0.30, 0.015)), 0.13)

    def entries(kind, **more):
        return [{"name": f"bandits:girl/{kind}{i + 1}", **more} for i in range(made[kind])]

    events = {"attack": entries("attack", weight=1) + entries("swing", weight=3), "hurt": entries("hurt") + entries("hurt", pitch=0.94), "death": entries("death"),
              "damage": entries("damage"), "repair": entries("thanks"), "step": entries("step", volume=0.45)}
    for space, name, subtitle in (("minecraft", "iron_golem", "subtitles.entity.iron_golem"), ("takesapillage", "clay_golem", "subtitle.takesapillage.entity.clay_golem")):
        path = ROOT / "assets" / space / "sounds.json"
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps({f"entity.{name}.{event}": {"replace": True, "subtitle": "subtitles.block.generic.footsteps" if event == "step" else f"{subtitle}.{event}", "sounds": sounds}
                                    for event, sounds in events.items()}, indent=1))


if __name__ == "__main__":
    main(sys.argv[1])
