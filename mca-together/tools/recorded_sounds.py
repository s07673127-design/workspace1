"""Cuts the toilet sounds out of real recordings. Usage: recorded_sounds.py <folder with the sources> <out>
Where each recording comes from, and its licence: CREDITS.txt next to the sounds."""
import sys, subprocess, numpy as np
from scipy.signal import butter, sosfilt
R = 44100
SRC, OUT = sys.argv[1:3]
FARTS = 'mr/farts/x/assets/farts/sounds/fartsound%d.ogg'
MORE = 'mr/farting-and-pooping/x/assets/farting_and_pooping/sounds/%s.ogg'
GAME = 'deb/x/minetest-data/usr/share/games/minetest/games/minetest_game/mods/'
CAVE = 'deb/x/caveexpress-data/usr/share/games/caveexpress/sounds/'
DOGS = 'deb/x/cdogs-sdl-data/usr/share/games/cdogs-sdl/sounds/chars/'
TAP = 'deb/x/minetest-mod-homedecor/usr/share/games/minetest/mods/homedecor/homedecor_common/sounds/homedecor_faucet.ogg'
BROOK = GAME + 'env_sounds/sounds/env_sounds_water.%d.ogg'

def load(path, start=0, end=None, speed=1):
    """speed above 1 is shorter and higher."""
    raw = subprocess.run(['ffmpeg', '-v', 'error', '-i', f'{SRC}/{path}', '-ac', '1', '-ar', str(R), '-f', 'f32le', '-'], capture_output=True, check=True).stdout
    x = np.frombuffer(raw, np.float32).astype(float)[int(start * R):int(end * R) if end else None]
    return np.interp(np.arange(0, len(x) - 1, speed), np.arange(len(x)), x)

def band(x, low, high):
    return sosfilt(butter(2, [low, high], 'band', fs=R, output='sos'), x)

def trim(x, below=.03):
    loud = np.flatnonzero(np.abs(x) > below * np.abs(x).max())
    return x[max(0, loud[0] - 200):loud[-1] + 2000]

def even(x, rms):
    """The same loudness for all of them, without clipping."""
    x = x - x.mean()
    return np.tanh(x * rms / np.sqrt((x ** 2).mean()) * 1.1) / 1.1

def save(name, x, fade_in=.004, fade_out=.03):
    a, b = int(fade_in * R), int(fade_out * R)
    x = x.copy(); x[:a] *= np.linspace(0, 1, a); x[-b:] *= np.linspace(1, 0, b)
    subprocess.run(['ffmpeg', '-v', 'error', '-y', '-f', 'f32le', '-ar', str(R), '-ac', '1', '-i', '-', '-c:a', 'libvorbis', '-q:a', '4', '-map_metadata', '-1',
                    f'{OUT}/{name}.ogg'], input=x.astype(np.float32).tobytes(), check=True)

def several(name, pieces, rms, **fades):
    for i, x in enumerate(pieces, 1):
        save(f'{name}{i}', even(x, rms), **fades)

farts = [load(FARTS % 2, .7, 1.7), load(FARTS % 3), load(FARTS % 10), load(FARTS % 12, .12), load(FARTS % 22), load(FARTS % 31), load(FARTS % 35), load(FARTS % 36),
         load(MORE % 'fart1'), load(MORE % 'fart2'), load(MORE % 'fart3'), load(MORE % 'fart6'), load(MORE % 'fart7'),
         load('deb/x/minetest-mod-lucky-block/usr/share/games/minetest/mods/lucky-block/sounds/fart1.ogg')]
several('fart', [trim(x) for x in farts], .2)
several('squelch', [trim(load(MORE % 'poop-sound-effect')), load(FARTS % 15, .45, 1.3), load(FARTS % 16, .7, 1.25), load(FARTS % 6, .05, .65)], .14)

# The stream: a thin jet from a tap, with the splashing of a brook under it. Pieces of a second and a half that overlap.
def stream(i, hiss, low, high):
    jet = np.tile(load(TAP), 2)[int(i * .31 * R):][:int(1.5 * R)]
    brook = load(BROOK % (i % 4 + 1), 1.2 + i * .5, 1.2 + i * .5 + 2.2, 1.3)[:int(1.5 * R)]
    n = min(len(jet), len(brook))
    return band(hiss * even(jet[:n], .1) + even(brook[:n], .12), low, high)
several('stream_ground', [stream(i, .7, 500, 5500) for i in range(4)], .11, fade_in=.25, fade_out=.25)
several('stream_bowl', [stream(i, .35, 220, 4200) for i in range(4)], .14, fade_in=.25, fade_out=.25)
several('drops', [load(CAVE + 'water-leave.ogg', .75 + i * .12, 1.35 + i * .05, 1.2) for i in range(3)], .05, fade_in=.02, fade_out=.1)
several('plop', [load(CAVE + 'water-impact.ogg', 0, .62, s) for s in (1, 1.15, 1.3)], .13, fade_out=.15)
several('thud', [load(GAME + f'default/sounds/default_{n}.ogg') for n in ('dirt_footstep.1', 'dirt_footstep.2', 'dig_crumbly')], .12)

# Voices of people. Short and plain: a grunt, and a long breath out.
several('strain_male', [trim(load(DOGS + f'alert/man/{i}.ogg', speed=s)) for i, s in ((0, .9), (1, .9), (0, 1), (1, .82))], .1)
several('strain_female', [trim(load(DOGS + 'alert/woman/0.ogg', speed=s)) for s in (.86, .93, 1, 1.07)], .1)
SIGH = 'deb/x/tkabber/usr/share/tkabber/sounds/default/sigh.wav'
several('relief_male', [load(SIGH, 1.22, 2.45, s) for s in (.86, .92, .98, 1.03)], .1, fade_in=.03, fade_out=.3)
several('relief_female', [load(SIGH, 1.22, 2.45, s) for s in (1.2, 1.27, 1.34, 1.41)], .1, fade_in=.03, fade_out=.3)
several('ease_male', [load(SIGH, 1.22, 1.95, s) for s in (.9, .97, 1.04)], .08, fade_in=.05, fade_out=.3)
several('ease_female', [load(SIGH, 1.22, 1.95, s) for s in (1.22, 1.3, 1.38)], .08, fade_in=.05, fade_out=.3)
