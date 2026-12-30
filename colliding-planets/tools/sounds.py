"""Synthesises every sound of the mod. Needs numpy and soundfile: python sounds.py <output folder> [name ...]"""
import sys, os, zlib
import numpy as np, soundfile as sf
SR = 44100
class Loop:
    """A stereo buffer whose end runs into its beginning, so that it repeats without a click."""
    def __init__(s, name, seconds=12):
        s.n = SR * seconds; s.t = np.arange(s.n) / SR; s.T = seconds; s.r = np.random.default_rng(zlib.crc32(name.encode())); s.b = np.zeros((s.n, 2))
    def lfo(s, cycles, low=0., high=1., phase=None):
        ph = s.r.random() * 6.283 if phase is None else phase
        return low + (high - low) * (.5 + .5 * np.sin(2 * np.pi * cycles * s.t / s.T + ph))
    def tone(s, f, amp, wob=0, cycles=2, pan=0., vib=0.):
        k = round(f * s.T); e = s.lfo(cycles, 1 - wob, 1) if wob else 1
        ph = 2 * np.pi * k * s.t / s.T + vib * np.sin(2 * np.pi * round(5 * s.T) * s.t / s.T)
        v = np.sin(ph + s.r.random() * 6.283) * amp * e; s.b[:, 0] += v * (1 - pan) ; s.b[:, 1] += v * (1 + pan); return s
    def pad(s, fs, amp, wob=.7):
        for f in fs:
            for d in (-.4, 0, .5): s.tone(f + d, amp / len(fs) / 2, wob, s.r.integers(1, 5), s.r.uniform(-.6, .6))
        return s
    def noise(s, lo, hi, amp, env=None, tilt=1.):
        f = np.fft.rfftfreq(s.n, 1 / SR); g = np.exp(-(np.log(np.maximum(f, 1) / np.sqrt(lo * hi)) / (np.log(hi / lo) / 2)) ** 2 * 1.2) / np.maximum(f, 20) ** (tilt / 2)
        for c in (0, 1):
            v = np.fft.irfft(g * np.exp(2j * np.pi * s.r.random(len(f))), s.n); s.b[:, c] += v / np.std(v) * amp * (1 if env is None else env)
        return s
    def put(s, at, v, pan=0.):
        i = (int(at * SR) + np.arange(len(v))) % s.n; np.add.at(s.b[:, 0], i, v * (1 - pan)); np.add.at(s.b[:, 1], i, v * (1 + pan)); return s
    def bells(s, count, lo, hi, amp, decay=1.6, inharm=2.76):
        for _ in range(count):
            f = np.exp(s.r.uniform(np.log(lo), np.log(hi))); t = np.arange(int(SR * decay * 3)) / SR
            v = (np.sin(6.283 * f * t) + .4 * np.sin(6.283 * f * inharm * t) * np.exp(-t * 3)) * np.exp(-t / decay * 2) * np.minimum(1, t * 200)
            s.put(s.r.uniform(0, s.T), v * amp * s.r.uniform(.4, 1), s.r.uniform(-.8, .8))
        return s
    def whoosh(s, count, f0, f1, amp, length=1.5):
        for _ in range(count):
            n = int(SR * length * s.r.uniform(.6, 1.5)); t = np.linspace(0, 1, n); f = f0 * (f1 / f0) ** t; ph = np.cumsum(f) / SR * 6.283
            w = s.r.normal(size=n); w = np.convolve(w, np.ones(12) / 12, 'same')
            p = s.r.uniform(-.7, .7); s.put(s.r.uniform(0, s.T), (np.sin(ph) * .22 + w * np.sin(ph * .5) * 1.4) * np.sin(np.pi * t ** .6) ** 2 * amp * s.r.uniform(.5, 1), p)
        return s
    def out(s, peak=.6): return s.b / np.abs(s.b).max() * peak
def shot(name, seconds, f):
    r = np.random.default_rng(zlib.crc32(name.encode())); n = int(SR * seconds); t = np.arange(n) / SR; o = np.zeros((n, 2))
    def low(c):
        fr = np.fft.rfftfreq(n, 1 / SR); v = np.fft.irfft(np.exp(2j * np.pi * r.random(len(fr))) / (1 + (fr / c) ** 2), n); return v / np.std(v)
    for ch in (0, 1): o[:, ch] = f(t, low, r)
    o *= np.minimum(1, t * 150)[:, None]; o *= np.minimum(1, (seconds - t) / min(1.5, seconds / 4))[:, None]; o = np.tanh(o * 1.3); return o / np.abs(o).max() * .9
L = Loop
E = {
'passing_comets': lambda n: L(n).noise(600, 5000, .10, None).whoosh(5, 1400, 420, .35, 3).pad([293.7, 440, 587.3], .16).bells(8, 1500, 3500, .05).out(),
'shooting_stars': lambda n: L(n).pad([392, 587.3, 784], .10).whoosh(9, 3200, 900, .30, .7).bells(16, 1800, 5200, .10, .9).out(),
'meteor_shower': lambda n: L(n).noise(80, 500, .14).whoosh(20, 2000, 240, .36, 1.1).pad([196, 233.1, 293.7], .12).out(),
'solar_wind': lambda n: (lambda s: s.noise(250, 1800, .30, s.lfo(3, .25)).noise(2000, 7000, .10, s.lfo(5, 0)).pad([220, 277.2, 329.6, 415.3], .22))(L(n)).out(),
'aurora_storm': lambda n: (lambda s: s.pad([164.8, 246.9, 329.6, 493.9, 740], .34, .95).noise(3000, 9000, .06, s.lfo(9, 0) ** 3).bells(10, 900, 2600, .07, 2.6))(L(n)).out(),
'planetary_glare': lambda n: L(n).pad([110, 164.8, 220, 277.2, 440], .40, .5).tone(880, .02, .9, 3).noise(100, 400, .06).out(),
'cosmic_dust': lambda n: L(n).bells(46, 2400, 7600, .10, .6, 1.9).noise(4000, 11000, .035).pad([523.3, 784], .035).out(.4),
'lunar_eclipse': lambda n: L(n).pad([98, 116.5, 146.8, 185], .34, .8).noise(60, 260, .10).bells(3, 300, 620, .16, 4).out(),
'solar_eclipse': lambda n: L(n).pad([65.4, 98, 103.8, 155.6], .40, .8).noise(200, 900, .12).tone(1244.5, .012, 1, 2).out(),
'planetary_alignment': lambda n: L(n).pad([130.8, 196, 261.6, 329.6, 392, 493.9], .46, .8).bells(17, 523, 2100, .10, 3).out(),
'massive_comet': lambda n: (lambda s: s.noise(60, 420, .34, s.lfo(1, .6)).noise(1500, 6000, .08, s.lfo(4, .2)).pad([146.8, 220, 349.2], .20))(L(n)).out(),
'meteor_fireball': lambda n: (lambda s: s.noise(120, 900, .30, s.lfo(16, .4)).noise(1800, 6000, .10, s.lfo(40, 0) ** 2))(L(n, 6)).out(),
'radiation_waves': lambda n: (lambda s: s.noise(300, 1400, .26, s.lfo(8, 0, 1, 0) ** 2).tone(55, .22, .6, 8).tone(311.1, .06, 1, 8).tone(466.2, .05, 1, 4))(L(n)).out(),
'atmospheric_distortion': lambda n: L(n).tone(233.1, .10, .8, 3, -.5, 5).tone(247, .10, .8, 4, .5, 7).tone(369, .06, .9, 5, 0, 9).noise(500, 2400, .10).out(),
'double_meteor_shower': lambda n: L(n).noise(70, 420, .16).whoosh(17, 2600, 300, .34, 1).whoosh(17, 260, 1900, .28, 1.4).pad([174.6, 261.6, 349.2], .12).out(),
'blood_sky': lambda n: (lambda s: s.pad([55, 82.4, 87.3, 116.5], .50, .7).noise(50, 240, .20, s.lfo(12, .2, 1, 0) ** 2).noise(600, 2000, .05))(L(n)).out(),
'gravitational_lens': lambda n: L(n).tone(73.4, .28, .5, 2, 0, 2).tone(110, .16, .7, 3, -.3, 3).bells(9, 420, 1500, .12, 4, 1.5).pad([587.3, 622.3], .06).out(),
'giant_solar_flare': lambda n: (lambda s: s.noise(40, 300, .42, s.lfo(2, .4)).noise(700, 4200, .16, s.lfo(7, .1) ** 2).pad([92.5, 138.6, 185], .20))(L(n)).out(),
'planetary_fragmentation': lambda n: (lambda s: [s.put(s.r.uniform(0, 12), np.exp(-np.arange(SR) / SR * 9) * np.convolve(s.r.normal(size=SR), np.ones(60) / 60, 'same') * 3.2, s.r.uniform(-.7, .7)) for _ in range(13)] and s.noise(35, 160, .30).pad([77.8, 116.5, 155.6], .20))(L(n)).out(),
'cosmic_superstorm': lambda n: (lambda s: s.noise(40, 260, .34, s.lfo(3, .4)).noise(900, 6000, .13, s.lfo(5, .1)).whoosh(16, 2400, 260, .30, 1.2).pad([110, 164.8, 207.7, 329.6, 493.9], .34))(L(n)).out(),
'close_moon': lambda n: L(n).pad([174.6, 261.6, 349.2, 523.3], .28, .6).tone(43.7, .22, .8, 2).bells(5, 700, 1400, .06, 4).out(.45),
'supernova': lambda n: (lambda s: s.pad([82.4, 123.5, 164.8, 207.7, 311.1], .46, .8).noise(45, 260, .22, s.lfo(6, .3)).noise(2500, 8000, .05, s.lfo(4, 0)).bells(7, 1200, 2800, .06, 3))(L(n)).out(),
'star_collision': lambda n: (lambda s: s.pad([110, 130.8, 220, 261.6, 392], .42, .9).noise(300, 2600, .15, s.lfo(12, .1) ** 2).noise(40, 200, .20, s.lfo(6, .3)))(L(n)).out(),
'rogue_giant': lambda n: (lambda s: s.pad([49, 73.4, 98, 116.5, 146.8], .55, .7).noise(25, 130, .42, s.lfo(3, .5)).noise(1200, 5000, .035, s.lfo(5, 0)).bells(4, 220, 520, .12, 5))(L(n, 16)).out(),
'asteroid_storm': lambda n: (lambda s: s.noise(50, 320, .34, s.lfo(4, .5)).whoosh(13, 420, 110, .26, 2.6).pad([87.3, 130.8, 174.6], .16))(L(n)).out(),
'galaxy_collision': lambda n: L(n, 16).pad([98, 146.8, 196, 293.7, 370, 440], .50, .9).noise(120, 700, .07).bells(22, 880, 3500, .07, 3.5, 2).out(),
'moon_impact': lambda n: (lambda s: s.noise(30, 190, .38, s.lfo(4, .4)).pad([69.3, 103.8, 138.6, 164.8], .34, .7).bells(8, 260, 700, .13, 2.5, 1.7).whoosh(4, 900, 160, .16, 2))(L(n)).out(),
}
A = {
'ambient/cosmos': lambda n: L(n, 16).pad([55, 82.4, 110, 164.8], .34, .8).noise(60, 320, .12).tone(659.3, .010, 1, 3).out(.5),
'finale/approach': lambda n: (lambda s: s.noise(28, 160, .55, s.lfo(5, .5)).noise(200, 900, .12, s.lfo(3, .1)).pad([36.7, 55, 58.3, 87.3, 110], .55, .8))(L(n)).out(.8),
'finale/afterglow': lambda n: L(n, 16).pad([130.8, 164.8, 196, 246.9, 293.7, 392], .50, .8).bells(12, 800, 3000, .07, 4).noise(2000, 6000, .02).out(.5),
'finale/contact': lambda n: shot(n, 9, lambda t, low, r: low(70) * (np.minimum(1, t / 1.8) * np.exp(-np.maximum(t - 3.5, 0) / 2.4)) * .9 + low(500) * np.exp(-((t - 2.6) / 1.2) ** 2) * .5 + np.sin(6.283 * (52 * t - 2.2 * t * t)) * np.exp(-t / 5) * .5),
'finale/blast': lambda n: shot(n, 16, lambda t, low, r: low(90) * np.exp(-t / 4.6) * 1.5 * np.minimum(1, t * 14) + low(2600) * np.exp(-t / .8) * .8 * np.minimum(1, t * 40) + np.sin(6.283 * (30 * t + 34 * (1 - np.exp(-t * 1.6)))) * np.exp(-t / 4) * 1.1 + low(300) * np.exp(-((t - 5) / 2.4) ** 2) * .35 + low(200) * np.exp(-((t - 9) / 2.4) ** 2) * .22),
'supernova_burst': lambda n: shot(n, 18, lambda t, low, r: low(75) * np.exp(-t / 5.5) * 1.5 * np.minimum(1, t * 9) + low(5000) * np.exp(-t / 1.6) * .5 * np.minimum(1, t * 30) + np.sin(6.283 * (26 * t + 60 * (1 - np.exp(-t * .9)))) * np.exp(-t / 5) + sum(np.sin(6.283 * f * t) for f in (220, 330, 495, 660)) * .13 * np.minimum(1, t / 3) * np.exp(-np.maximum(t - 3, 0) / 5)),
'stars_crash': lambda n: shot(n, 17, lambda t, low, r: low(95) * np.exp(-t / 5) * 1.5 * np.minimum(1, t * 25) + low(7000) * np.exp(-t / 1.1) * .55 * np.minimum(1, t * 50) + np.sin(6.283 * (40 * t + 90 * (1 - np.exp(-t * 1.3)))) * np.exp(-t / 3.5) + low(260) * np.exp(-((t - 6) / 2) ** 2) * .4),
'giant_passes': lambda n: shot(n, 20, lambda t, low, r: low(55) * np.exp(-((t - 9) / 5) ** 2) * 1.3 + low(330) * np.exp(-((t - 9.5) / 3) ** 2) * .35 + np.sin(6.283 * (31 * t + 1.5 * np.sin(t * .7))) * np.exp(-((t - 9) / 5) ** 2) * .8),
'asteroids_crash': lambda n: shot(n, 6, lambda t, low, r: low(130) * np.exp(-t / 1.1) * 1.4 * np.minimum(1, t * 50) + low(1100) * np.exp(-t / .3) * .7 + low(700) * np.exp(-t / 1.5) * (r.random(len(t)) > .9985) * 9),
'galaxies_pass': lambda n: shot(n, 14, lambda t, low, r: low(240) * np.exp(-((t - 5) / 3) ** 2) * .8 + low(1800) * np.exp(-((t - 5.6) / 2) ** 2) * .25 + sum(np.sin(6.283 * f * (t - .01 * np.cos(t))) for f in (110, 165, 247.5, 371)) * .3 * np.exp(-((t - 6) / 4) ** 2)),
'moon_hit': lambda n: shot(n, 11, lambda t, low, r: low(120) * np.exp(-t / 2.2) * 1.6 * np.minimum(1, t * 40) + low(1500) * np.exp(-t / .4) * np.minimum(1, t * 60) + np.sin(6.283 * (34 * t + 12 * (1 - np.exp(-t * 3)))) * np.exp(-t / 3) + low(400) * np.exp(-((t - 3.4) / 1.5) ** 2) * .35),
'fireball_boom': lambda n: shot(n, 6, lambda t, low, r: low(85) * np.exp(-t / 1.4) * np.minimum(1, t * 25) * 1.2 + low(60) * np.exp(-((t - 1.3) / .7) ** 2) * .6 + low(900) * np.exp(-t / .25) * .4),
}
A.update({'event/' + k: v for k, v in E.items()})
for name, f in A.items():
    if len(sys.argv) > 2 and name.split('/')[-1] not in sys.argv[2:]: continue
    p = os.path.join(sys.argv[1], name + '.ogg'); os.makedirs(os.path.dirname(p), exist_ok=True)
    data = f(name.split('/')[-1]).astype(np.float32)
    with sf.SoundFile(p, 'w', SR, 2, format='OGG', subtype='VORBIS') as o:   # in blocks: libsndfile overflows its stack on long vorbis writes
        for i in range(0, len(data), 4096): o.write(data[i:i + 4096])
