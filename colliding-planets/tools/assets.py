"""Writes sounds.json, both languages, the particle and the logo. Needs numpy and Pillow; run from the project folder."""
import json, os
import numpy as np
from PIL import Image
R = 'src/main/resources/assets/collidingplanets/'
EV = dict(passing_comets=('Passing Comets', 'Пролетающие кометы'), shooting_stars=('Shooting Stars', 'Падающие звёзды'), meteor_shower=('Meteor Shower', 'Метеорный дождь'),
 solar_wind=('Solar Wind', 'Солнечный ветер'), aurora_storm=('Aurora Storm', 'Буря сияний'), planetary_glare=('Planetary Glare', 'Сияние планет'), cosmic_dust=('Cosmic Dust', 'Космическая пыль'),
 lunar_eclipse=('Lunar Eclipse', 'Лунное затмение'), solar_eclipse=('Solar Eclipse', 'Солнечное затмение'), planetary_alignment=('Planetary Alignment', 'Парад планет'), massive_comet=('Massive Comet', 'Гигантская комета'),
 meteor_fireball=('Meteor Fireball', 'Болид'), radiation_waves=('Cosmic Radiation Waves', 'Волны космической радиации'), atmospheric_distortion=('Atmospheric Distortion', 'Искажение атмосферы'),
 double_meteor_shower=('Double Meteor Shower', 'Двойной метеорный дождь'), blood_sky=('Blood Sky', 'Кровавое небо'), gravitational_lens=('Gravitational Lens', 'Гравитационная линза'), giant_solar_flare=('Giant Solar Flare', 'Гигантская вспышка'),
 planetary_fragmentation=('Planetary Fragmentation', 'Распад планеты'), cosmic_superstorm=('Cosmic Superstorm', 'Космическая супербуря'), close_moon=('Close Moon', 'Близкая луна'),
 supernova=('Supernova', 'Сверхновая'), galaxy_collision=('Galaxy Collision', 'Столкновение галактик'), moon_impact=('Moon Impact', 'Удар по луне'),
 star_collision=('Star Collision', 'Столкновение звёзд'), rogue_giant=('Rogue Giant', 'Блуждающий гигант'), asteroid_storm=('Asteroid Storm', 'Астероидная буря'))
OTHER = {'ambient.cosmos': ('ambient/cosmos', 'The cosmos hums', 'Гудит космос'), 'finale.approach': ('finale/approach', 'The planets rumble', 'Гул планет'), 'finale.contact': ('finale/contact', 'Two worlds touch', 'Два мира соприкасаются'),
 'finale.blast': ('finale/blast', 'Two worlds collide', 'Два мира сталкиваются'), 'finale.afterglow': ('finale/afterglow', 'The remnant sings', 'Поёт остаток планет'), 'supernova_burst': ('supernova_burst', 'A star explodes', 'Взрывается звезда'), 'galaxies_pass': ('galaxies_pass', 'Two galaxies meet', 'Встречаются две галактики'), 'moon_hit': ('moon_hit', 'An asteroid hits the moon', 'Астероид врезается в луну'),
 'stars_crash': ('stars_crash', 'Two stars collide', 'Две звезды сталкиваются'), 'giant_passes': ('giant_passes', 'A giant passes by', 'Гигант пролетает мимо'), 'asteroids_crash': ('asteroids_crash', 'Asteroids collide', 'Астероиды сталкиваются'),
 'fireball_boom': ('fireball_boom', 'Distant boom', 'Далёкий грохот')}
snd, en, ru = {}, {}, {}
def add(key, file, e, r):
    snd[key] = {'subtitle': 'subtitles.collidingplanets.' + key, 'sounds': [{'name': 'collidingplanets:' + file, 'stream': True}]}
    en['subtitles.collidingplanets.' + key] = e; ru['subtitles.collidingplanets.' + key] = r
for k, (f, e, r) in OTHER.items(): add(k, f, e, r)
for k, (e, r) in EV.items(): add('event.' + k, 'event/' + k, e, r); en['event.collidingplanets.' + k] = e; ru['event.collidingplanets.' + k] = r
C = 'commands.collidingplanets.'
for k, e, r in (('status.day', 'Day %s of 100. %s days until the collision.', 'День %s из 100. До столкновения дней: %s.'), ('status.paused', 'Day %s of 100. The countdown is paused, %s days are left.', 'День %s из 100. Отсчёт остановлен, осталось дней: %s.'),
 ('status.finale', 'Day %s: the planets are colliding right now!', 'День %s: планеты сталкиваются прямо сейчас!'), ('status.over', 'The planets have collided. Only the remnant is left in the sky.', 'Планеты столкнулись. В небе остался только их след.'),
 ('status.events', 'In the sky now: %s', 'Сейчас в небе: %s'), ('day', 'It is now day %s of the countdown', 'Сейчас день отсчёта: %s'), ('finale', 'The collision begins', 'Столкновение начинается'), ('paused', 'The countdown is paused', 'Отсчёт остановлен'),
 ('resumed', 'The countdown runs again', 'Отсчёт продолжается'), ('event.start', 'Event started: %s', 'Событие началось: %s'), ('event.stop', 'Events ending: %s', 'Завершается событий: %s'), ('unknown_event', 'There is no such event', 'Такого события нет')): en[C + k] = e; ru[C + k] = r
os.makedirs(R + 'lang', exist_ok=True); os.makedirs(R + 'particles', exist_ok=True); os.makedirs(R + 'textures/particle', exist_ok=True)
for n, d in (('sounds', snd), ('lang/en_us', en), ('lang/ru_ru', ru), ('particles/cosmic_mote', {'textures': ['collidingplanets:cosmic_mote']})):
    json.dump(d, open(R + n + '.json', 'w', encoding='utf-8'), ensure_ascii=False, indent=2)
y, x = np.mgrid[0:16, 0:16] - 7.5; d = np.hypot(x, y) / 7.5; a = np.clip(np.exp(-(d / .42) ** 2) + .5 * np.exp(-(d / .16) ** 2) - .003, 0, 1)
Image.fromarray(np.dstack([np.full((16, 16, 3), 255), a * 255]).astype(np.uint8), 'RGBA').save(R + 'textures/particle/cosmic_mote.png')
