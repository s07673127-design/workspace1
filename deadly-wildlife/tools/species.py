"""The 50 animals: names, shape, skin, numbers, behaviour, habitat and voice. Everything else is generated from this list."""

SPECIES = []


def add(id, en, ru, shape, args, skin, scale, box, hp, dmg, speed, move, attitude, traits, venom, where, group, weight, voice, drops, armor=0, attack_every=20):
    SPECIES.append(dict(id=id, en=en, ru=ru, shape=shape, args=args, skin=skin, scale=scale, box=box, hp=hp, dmg=dmg, speed=speed, move=move,
                        attitude=attitude, traits=traits, venom=venom, where=where, group=group, weight=weight, voice=voice, drops=drops,
                        armor=armor, attack_every=attack_every))


def skin(base, belly, alt, leg=None, eye='15100c', **more):
    d = dict(base=base, belly=belly, alt=alt, leg=leg or base, eye=eye)
    d.update(more)
    return d


# attitude: (kind, radius, warning in seconds). hunter = attacks on sight, territorial = threatens first, ambush = waits hidden,
# shy = flees, calm = only when hurt.
SN = 'snake'
add('king_cobra', 'King Cobra', 'Королевская кобра', SN, dict(front=5, back=8, hood=8, head=(4, 3, 5)),
    skin('5d5a35', 'd8c98a', '3b3a22', eye='c08a2c', hood='6d683f', pattern='bands', colors=['c9bd7e'], period=8, width=1.4),
    .8, (1.0, .5), 24, 5, .27, 'walk', ('territorial', 6, 3), ['raise', 'hunts_snakes'], [('neuro', 20, 1)], ['jungle', 'swamp', 'forest_warm'], (1, 1), 8, ('hiss_deep', 1.0), 'reptile')
add('black_mamba', 'Black Mamba', 'Чёрная мамба', SN, dict(front=5, back=8, w=2, h=2, head=(3, 3, 5)),
    skin('4a4c4a', 'b9bab2', '2c2e2e', eye='0b0b0b', mouth='101014', pattern='plain'),
    .8, (.9, .4), 18, 4, .40, 'walk', ('territorial', 7, 1), ['raise', 'multi_strike'], [('neuro', 25, 2)], ['savanna', 'plains_warm'], (1, 1), 7, ('hiss', 1.05), 'reptile', 0, 9)
add('inland_taipan', 'Inland Taipan', 'Тайпан Маккоя', SN, dict(front=4, back=7),
    skin('9a7a45', 'e2cf90', '33281c', eye='1a120a', headcol='2d2620', pattern='chevrons', colors=['6e5530'], period=4, width=1.2),
    .7, (.8, .4), 16, 5, .33, 'walk', ('shy', 6, 0), ['raise', 'multi_strike'], [('neuro', 25, 2), ('hemo', 20, 1)], ['desert', 'badlands'], (1, 1), 6, ('hiss', .95), 'reptile', 0, 9)
add('gaboon_viper', 'Gaboon Viper', 'Габонская гадюка', SN, dict(front=3, back=5, w=6, h=4, head=(7, 4, 6)),
    skin('a98a66', 'd9c6a4', '5b4230', eye='c9b48c', pattern='diamonds', colors=['4a3428', 'd8c39c', '7d5a48'], period=10),
    .75, (.9, .45), 26, 9, .16, 'walk', ('ambush', 2.6, 0), ['hides'], [('hemo', 25, 2), ('cyto', 25, 1)], ['jungle', 'forest_warm'], (1, 1), 7, ('hiss_deep', .8), 'reptile')
add('coral_snake', 'Coral Snake', 'Коралловый аспид', SN, dict(front=4, back=6, w=2, h=2, head=(3, 2, 3)),
    skin('b3201c', 'c0392b', '111111', eye='000000', headcol='111111', pattern='rings', colors=['b3201c', 'e6c229', '111111', 'e6c229'], widths=[4, 1.4, 3, 1.4]),
    .6, (.7, .3), 12, 3, .26, 'walk', ('shy', 5, 0), ['hides'], [('neuro', 30, 1)], ['forest_warm', 'jungle', 'swamp'], (1, 1), 7, ('hiss', 1.35), 'reptile')
add('boomslang', 'Boomslang', 'Бумсланг', SN, dict(front=5, back=7, w=2, h=2, head=(3, 3, 4)),
    skin('3f9a35', 'b8d86a', '1f5c22', eye='d8b13a', pattern='net', colors=['1f5c22']),
    .7, (.8, .4), 14, 3, .30, 'climb', ('calm', 4, 0), ['raise'], [('hemo', 40, 1)], ['savanna', 'forest_warm'], (1, 1), 6, ('hiss', 1.15), 'reptile')
add('bushmaster', 'Bushmaster', 'Бушмейстер', SN, dict(front=4, back=7, w=4, h=4, head=(5, 3, 6)),
    skin('b98a55', 'e3cfa3', '2f241b', eye='2a1b10', pattern='diamonds', colors=['2f241b', 'b98a55', '4a3827'], period=9),
    .85, (1.0, .45), 28, 7, .24, 'walk', ('territorial', 5, 2), ['raise', 'night'], [('hemo', 25, 2)], ['jungle'], (1, 1), 6, ('rattle_hiss', .8), 'reptile')
add('reticulated_python', 'Reticulated Python', 'Сетчатый питон', SN, dict(front=6, back=9, w=6, h=5, head=(6, 4, 8)),
    skin('a8894f', 'e0d3a0', '3a2c1c', eye='c7692c', pattern='diamonds', colors=['2e2418', 'd6b766', '7d6a45'], period=11),
    1.05, (1.5, .7), 60, 7, .22, 'amphibious', ('ambush', 5, 0), ['constrict', 'raise', 'hunts'], [], ['jungle', 'swamp'], (1, 1), 6, ('hiss_deep', .6), 'reptile', 2)
add('death_adder', 'Death Adder', 'Смертельная змея', SN, dict(front=3, back=5, w=5, h=3, head=(5, 3, 4)),
    skin('8d5a3a', 'd4b48a', '4e3020', eye='d79a3e', pattern='bands', colors=['59402c'], period=5, width=2),
    .65, (.7, .35), 18, 7, .15, 'walk', ('ambush', 2.4, 0), ['hides', 'buries'], [('neuro', 25, 2)], ['desert', 'badlands', 'savanna'], (1, 1), 6, ('hiss', .85), 'reptile')
add('saw_scaled_viper', 'Saw-scaled Viper', 'Песчаная эфа', SN, dict(front=3, back=6, w=3, h=3, head=(4, 3, 4)),
    skin('b0915f', 'eadcb8', '6b4b30', eye='c98a3a', pattern='zigzag', colors=['f0e2be', '6b4b30'], period=7),
    .55, (.7, .3), 14, 4, .29, 'walk', ('territorial', 5, 2), ['raise', 'multi_strike', 'night'], [('hemo', 35, 1)], ['desert', 'badlands'], (1, 2), 8, ('saw', 1.1), 'reptile', 0, 12)
add('banded_sea_krait', 'Banded Sea Krait', 'Плоскохвостая морская змея', SN, dict(front=4, back=7, w=3, h=3, head=(3, 3, 4), sail=True),
    skin('8fa8b8', 'd9e2df', '1b1f2a', eye='000000', headcol='1b1f2a', pattern='bands', colors=['1b1f2a'], period=6, width=3),
    .7, (.8, .4), 16, 3, .30, 'swim', ('calm', 3, 0), ['airbreather'], [('neuro', 40, 2)], ['ocean_warm', 'beach'], (1, 2), 8, ('hiss_wet', 1.1), 'reptile')

AR = 'arachnid'
add('funnel_web_spider', 'Sydney Funnel-web Spider', 'Сиднейский воронковый паук', AR, dict(body=(6, 4, 6), abd=(6, 6, 7), leg=(7, 9), t=1.6, fangs=4),
    skin('17151b', '241a1c', '3a2f35', leg='141218', eye='5a5a66', gloss=True, pattern='plain'),
    .45, (.7, .4), 14, 4, .32, 'climb', ('hunter', 6, 0), ['raise', 'multi_strike', 'hides'], [('neuro', 20, 2), ('agony', 15, 1)], ['forest', 'forest_warm'], (1, 1), 7, ('spider', 1.2), 'spider', 0, 12)
add('wandering_spider', 'Brazilian Wandering Spider', 'Бразильский странствующий паук', AR, dict(body=(5, 3, 6), abd=(5, 5, 7), leg=(10, 11), t=1.4, fangs=3, hairy=.1),
    skin('6d5138', '7f2a20', '43301f', leg='6a4f36', eye='0a0a0a', pattern='chevrons', colors=['3a291b'], period=3, width=1.2, band='8a6a48'),
    .5, (.9, .4), 14, 4, .38, 'climb', ('territorial', 5, 2), ['raise', 'leaps', 'night'], [('neuro', 20, 1), ('agony', 20, 1)], ['jungle'], (1, 2), 8, ('spider', 1.0), 'spider')
add('black_widow', 'Black Widow', 'Чёрная вдова', AR, dict(body=(4, 3, 4), abd=(7, 7, 7), leg=(8, 9), t=1, fangs=2, hourglass=True),
    skin('0e0d10', '0e0d10', '1c1a20', leg='121014', eye='777777', mark='d3181c', gloss=True, pattern='plain'),
    .38, (.55, .35), 10, 2, .24, 'climb', ('calm', 2, 0), ['hides', 'web'], [('agony', 40, 2), ('neuro', 15, 0)], ['desert', 'plains', 'forest', 'savanna'], (1, 2), 8, ('spider', 1.5), 'spider')
add('goliath_birdeater', 'Goliath Birdeater', 'Птицеед-голиаф', AR, dict(body=(7, 5, 8), abd=(9, 8, 10), leg=(9, 10), t=2, fangs=4, hairy=.25),
    skin('5a3d2a', '3f2a1d', '7b5a40', leg='56392a', eye='0a0a0a', pattern='speckle', colors=['7d5b41', '3a261a']),
    .62, (1.1, .6), 26, 6, .22, 'climb', ('territorial', 4, 2), ['raise', 'hairs', 'hunts_small'], [('agony', 8, 0)], ['jungle', 'swamp'], (1, 1), 7, ('spider', .7), 'spider')
add('six_eyed_sand_spider', 'Six-eyed Sand Spider', 'Шестиглазый песчаный паук', AR, dict(body=(6, 2, 6), abd=(7, 4, 7), leg=(9, 9), t=1.3, fangs=2, rise=.4),
    skin('b08a5c', '9c7a50', 'c9a877', leg='a98457', eye='1a1008', pattern='speckle', colors=['cdae80', '8a6842']),
    .48, (.8, .3), 12, 5, .30, 'climb', ('ambush', 3, 0), ['hides', 'buries'], [('cyto', 40, 2), ('hemo', 25, 1)], ['desert'], (1, 1), 6, ('spider', 1.3), 'spider')
add('deathstalker', 'Deathstalker', 'Жёлтый скорпион «охотник за смертью»', AR, dict(body=(6, 3, 8), claws=(2, 7), tail=5, fangs=0, leg=(6, 6), t=1.1, eyes=2),
    skin('d2a548', 'e6cc84', '9c7430', leg='e0c06a', eye='120c06', claw='7a5522', pattern='segments', colors=['a87c34']),
    .5, (.8, .45), 14, 4, .30, 'walk', ('territorial', 4, 2), ['raise', 'night'], [('neuro', 25, 2), ('agony', 20, 1)], ['desert'], (1, 2), 8, ('scorpion', 1.2), 'spider', 2)
add('fat_tailed_scorpion', 'Fat-tailed Scorpion', 'Толстохвостый скорпион', AR, dict(body=(7, 3, 8), claws=(3, 6), tail=6, fangs=0, leg=(6, 6), t=1.2, eyes=2),
    skin('4a3323', '7a5a3c', '2c1e15', leg='7a5738', eye='0a0603', claw='160e09', pattern='segments', colors=['2f2017']),
    .55, (.9, .5), 20, 5, .26, 'walk', ('territorial', 4, 1), ['raise', 'night'], [('neuro', 30, 2)], ['desert', 'badlands', 'savanna'], (1, 1), 7, ('scorpion', .9), 'spider', 4)
add('giant_centipede', 'Amazonian Giant Centipede', 'Гигантская сколопендра', 'centipede', dict(n=12),
    skin('6e1f16', 'c2873a', '4a130f', leg='d9a02c', eye='0a0a0a', headcol='a3351d', pattern='plain', gloss=True),
    .6, (1.0, .35), 18, 5, .33, 'climb', ('hunter', 5, 0), ['raise', 'night', 'hunts_small'], [('agony', 25, 2)], ['jungle', 'swamp'], (1, 1), 7, ('centipede', 1.0), 'spider', 2)

IN = 'insect'
add('giant_hornet', 'Asian Giant Hornet', 'Азиатский гигантский шершень', IN, dict(head=(6, 5, 4), thorax=(6, 6, 6), abd=(6, 6, 11), wings=2, sting=3, jaws=2, lift=4),
    skin('d98a1e', 'c9791a', '2b190e', leg='3b2415', eye='1d120b', headcol='e8941f', thorax='2f1c10', pattern='bands', colors=['3b2110'], period=4, width=1.8),
    .42, (.6, .5), 12, 4, .5, 'fly', ('territorial', 7, 2), ['pack', 'multi_strike'], [('agony', 12, 1), ('hemo', 12, 0)], ['forest', 'mountain'], (2, 4), 7, ('buzz_low', .85), 'insect', 0, 14)
add('killer_bee', 'Africanized Bee', 'Африканизированная пчела', IN, dict(head=(5, 4, 3), thorax=(5, 5, 5), abd=(5, 5, 8), wings=2, sting=2, lift=4),
    skin('b5782a', 'c9913e', '2a1a0e', leg='2a1a0e', eye='120b06', headcol='2f1f12', thorax='8a5c26', pattern='bands', colors=['2a1a0e'], period=3, width=1.4),
    .28, (.4, .35), 5, 2, .6, 'fly', ('territorial', 9, 1), ['pack', 'swarm', 'stings_once'], [('agony', 6, 0)], ['savanna', 'jungle', 'plains_warm'], (5, 8), 6, ('buzz', 1.25), 'insect', 0, 12)
add('bullet_ant', 'Bullet Ant', 'Муравей-пуля', IN, dict(head=(5, 4, 5), thorax=(3, 4, 7), abd=(5, 5, 7), sting=2, jaws=3, waist=2, legs=(6, 7)),
    skin('3a1712', '3a1712', '20100d', leg='2c130f', eye='0a0505', headcol='3a1712', thorax='331510', gloss=True, pattern='plain'),
    .36, (.5, .3), 8, 3, .28, 'climb', ('territorial', 3, 1), ['pack'], [('agony', 45, 3)], ['jungle'], (2, 4), 7, ('ant', 1.0), 'insect')
add('driver_ant', 'Driver Ant', 'Муравей-кочевник', IN, dict(head=(7, 6, 7), thorax=(3, 3, 6), abd=(4, 4, 6), sting=0, jaws=5, waist=1, legs=(6, 7)),
    skin('4a1f12', '4a1f12', '2a120b', leg='3c190f', eye='4a1f12', headcol='5c2614', thorax='451c10', gloss=True, pattern='plain'),
    .3, (.45, .3), 6, 3, .26, 'climb', ('hunter', 7, 0), ['pack', 'swarm', 'hunts_small'], [], ['jungle', 'savanna'], (6, 9), 5, ('ant', 1.3), 'insect', 0, 12)
add('assassin_bug', 'Assassin Bug', 'Клоп-хищнец', IN, dict(head=(3, 3, 6), thorax=(6, 4, 6), abd=(8, 4, 10), sting=0, beak=5, waist=0, legs=(6, 7), wide=True),
    skin('1f1714', '7a2015', '8c1f14', leg='1f1714', eye='a02a1c', headcol='1f1714', thorax='2a1d18', cape='a3281a', pattern='edge', colors=['c23a22']),
    .4, (.6, .35), 9, 3, .26, 'climb', ('hunter', 6, 0), ['night', 'hides'], [('cyto', 90, 0)], ['forest_warm', 'savanna', 'swamp'], (1, 2), 7, ('ant', .8), 'insect')

add('golden_poison_frog', 'Golden Poison Frog', 'Ужасный листолаз', 'frog', dict(),
    skin('f0b81c', 'e8a818', 'd89a10', eye='0a0a0a', gloss=True, pattern='plain'),
    .38, (.45, .35), 6, 0, .22, 'hop', ('shy', 3, 0), ['toxic'], [('neuro', 40, 3)], ['jungle'], (1, 3), 8, ('frog_high', 1.3), 'none')
add('blue_poison_frog', 'Blue Poison Dart Frog', 'Голубой древолаз', 'frog', dict(w=7, h=5, l=8),
    skin('1f63d6', '2a7be8', '0a1020', leg='173f9e', eye='050505', gloss=True, pattern='spots', colors=['0a1020'], size=2.6),
    .34, (.4, .32), 5, 0, .22, 'hop', ('shy', 3, 0), ['toxic'], [('neuro', 20, 1)], ['jungle', 'swamp'], (1, 3), 8, ('frog_high', 1.6), 'none')
add('cane_toad', 'Cane Toad', 'Жаба ага', 'frog', dict(w=10, h=6, l=10, warts=True),
    skin('8a6f45', 'c9b689', '6b5333', eye='b8862f', pattern='speckle', colors=['5e482c', 'a3875a']),
    .5, (.6, .5), 12, 0, .18, 'hop', ('calm', 2, 0), ['toxic'], [('cardio', 20, 1)], ['swamp', 'savanna', 'plains_warm', 'jungle'], (1, 3), 8, ('frog_low', .8), 'none')
add('rough_skinned_newt', 'Rough-skinned Newt', 'Желтобрюхий тритон', 'lizard', dict(body=(5, 4, 9), leg=2, head=(5, 3, 4), snout=(4, 2, 1), tail=(4, 4), tw=3, lt=1.6),
    skin('4f3522', 'e07a1e', '3a2618', eye='d9b23a', pattern='speckle', colors=['3d2819']),
    .4, (.5, .3), 8, 0, .18, 'amphibious', ('calm', 2, 0), ['toxic'], [('neuro', 45, 3)], ['taiga', 'forest', 'river'], (1, 2), 7, ('frog_low', 1.5), 'none')

add('gila_monster', 'Gila Monster', 'Ядозуб', 'lizard', dict(body=(8, 5, 14), leg=4, head=(7, 5, 5), snout=(5, 4, 2), tail=(3, 5), tw=6),
    skin('d9774a', 'c96a42', '17120f', leg='1c1613', eye='0a0705', headcol='1c1613', pattern='blotch', colors=['17120f'], size=3.2),
    .6, (.9, .45), 24, 5, .17, 'walk', ('calm', 3, 1), ['raise', 'latch', 'hides'], [('agony', 30, 2), ('hemo', 15, 0)], ['desert', 'badlands'], (1, 1), 7, ('hiss_deep', 1.0), 'reptile', 3)
add('crocodile_monitor', 'Crocodile Monitor', 'Крокодиловый варан', 'lizard', dict(body=(7, 6, 18), leg=6, head=(4, 4, 6), snout=(3, 3, 5), tail=(6, 8), tw=4, neck=6),
    skin('2f3a24', 'c9c78a', '1b2114', eye='c98f2a', pattern='speckle', colors=['c4c464', '1c2416']),
    .85, (1.2, .8), 36, 7, .30, 'climb', ('territorial', 6, 2), ['raise', 'tail_whip'], [('hemo', 15, 1)], ['jungle', 'swamp'], (1, 1), 6, ('hiss_deep', .75), 'reptile', 2)
add('saltwater_crocodile', 'Saltwater Crocodile', 'Гребнистый крокодил', 'lizard', dict(body=(14, 8, 26), leg=6, head=(10, 7, 8), snout=(7, 5, 12), tail=(5, 9), tw=9, scutes=5, teeth=True, lt=4),
    skin('55583a', 'c9c08e', '3a3c27', eye='c9a53a', pattern='blotch', colors=['34361f'], size=5),
    1.15, (2.0, 1.0), 90, 14, .26, 'amphibious', ('ambush', 9, 0), ['death_roll', 'hunts', 'leaps'], [], ['swamp', 'river_warm', 'beach_warm'], (1, 1), 5, ('growl_huge', .6), 'reptile_big', 8, 30)

B = 'beast'
CAT = dict(L=17, H=9, W=7, D=7, hips=.92, neck=3, nang=.25, nt=5, head=(6, 5, 5), muzzle=(4, 3, 2), ear='round', tail=(4, 4, 1.4), lt=2.6, claws=.6)
add('jaguar', 'Jaguar', 'Ягуар', B, dict(CAT, W=8, D=8, head=(7, 6, 5), muzzle=(5, 3, 2), nt=6, tail=(3, 4, 1.6), lt=3, H=8),
    skin('d39a48', 'f0e2c4', '20160f', eye='c9b03a', pattern='rosettes', colors=['20160f', 'b57a34'], size=4.2),
    1.0, (1.1, 1.0), 45, 9, .33, 'amphibious_land', ('hunter', 16, 0), ['stalks', 'leaps', 'hunts', 'skull_bite'], [], ['jungle', 'swamp'], (1, 1), 6, ('cat_big', .8), 'fur_meat', 2)
add('leopard', 'Leopard', 'Леопард', B, dict(CAT, L=17, tail=(5, 4, 1.4)),
    skin('dcae62', 'f3e8cf', '1f1711', eye='b9c45a', pattern='rosettes', colors=['1f1711', 'c08f48'], size=3),
    .92, (1.0, 1.0), 36, 8, .36, 'climb', ('hunter', 16, 0), ['stalks', 'leaps', 'hunts', 'night'], [], ['savanna', 'forest_warm', 'mountain'], (1, 1), 6, ('cat_big', 1.05), 'fur_meat')
add('cougar', 'Cougar', 'Пума', B, dict(CAT, L=18, H=10, head=(5, 5, 5), muzzle=(4, 3, 2), tail=(5, 4, 1.5)),
    skin('b98a5c', 'efe2cd', '4a3324', eye='c9b05a', tailtip='3a281c', pattern='plain'),
    .95, (1.0, 1.05), 38, 8, .37, 'walk', ('hunter', 18, 0), ['stalks', 'leaps', 'hunts'], [], ['mountain', 'taiga', 'badlands'], (1, 1), 6, ('cat_scream', .7), 'fur_meat')
DOG = dict(L=15, H=11, W=6, D=7, neck=5, nang=.6, nt=5, head=(5, 5, 4), muzzle=(3, 3, 4), ear='big', tail=(2, 4, 1.4), lt=2.2)
add('spotted_hyena', 'Spotted Hyena', 'Пятнистая гиена', B, dict(DOG, L=16, W=8, D=8, hips=.78, slope=.16, head=(6, 6, 5), muzzle=(4, 4, 4), ear='round', mane=1, tuft=True, tail=(2, 4, 1.2), lt=2.6),
    skin('b59a6c', 'c9b488', '2c2119', eye='a8662a', sock='4a382a', muzzle='3a2c22', mane='8f744c', tuft='201711', pattern='spots', colors=['3d2e22'], size=2.4),
    1.0, (1.1, 1.15), 40, 8, .33, 'walk', ('hunter', 14, 0), ['pack', 'bone_crush', 'night', 'hunts'], [], ['savanna', 'plains_warm'], (2, 4), 6, ('hyena', 1.0), 'fur_meat')
add('african_wild_dog', 'African Wild Dog', 'Гиеновидная собака', B, dict(DOG, tuft=True),
    skin('2b2420', '8a6a42', '17120f', eye='c07a30', ear='241c18', muzzle='1c1613', tuft='e8e0d0', pattern='patches', colors=['c08f4a', 'e6dcc6'], size=4.5),
    .85, (.8, 1.0), 24, 6, .40, 'walk', ('hunter', 20, 0), ['pack', 'endless', 'hunts'], [], ['savanna'], (3, 6), 5, ('dog_yap', 1.3), 'fur_meat')
add('honey_badger', 'Honey Badger', 'Медоед', B, dict(L=14, H=5, W=8, D=6, neck=2, nang=.1, nt=5, head=(5, 5, 5), muzzle=(4, 3, 2), ear='tiny', tail=(2, 3, 1.6), lt=2.6, claws=1.6, hips=.96),
    skin('17130f', '0f0c0a', 'c9c4b6', eye='b0702a', sock='0f0c0a', pattern='saddle', colors=['cfcabb'], level=2.6),
    .75, (.8, .6), 34, 6, .33, 'walk', ('territorial', 7, 1), ['fearless', 'immune', 'hunts_snakes'], [], ['savanna', 'desert', 'forest_warm'], (1, 2), 7, ('badger', 1.1), 'fur', 6, 12)
add('wolverine', 'Wolverine', 'Росомаха', B, dict(L=15, H=6, W=8, D=7, neck=2, nang=.2, nt=6, head=(6, 5, 5), muzzle=(4, 3, 3), ear='round', tail=(2, 4, 3), lt=3, claws=1.4, ruff=.5),
    skin('3a271b', '2a1c13', '8c6c48', eye='b06a2a', muzzle='1f140e', mane='4a3324', sock='1c120c', pattern='sideband', colors=['9c7b52'], level=.4),
    .85, (.95, .75), 38, 8, .32, 'walk', ('hunter', 9, 0), ['fearless', 'shield_breaker', 'hunts'], [], ['snow', 'taiga'], (1, 1), 6, ('badger', .75), 'fur', 4, 14)
add('cape_buffalo', 'Cape Buffalo', 'Африканский буйвол', B, dict(L=24, H=11, W=13, D=13, hips=.88, neck=4, nang=.15, nt=9, head=(8, 9, 8), muzzle=(7, 6, 4), ear='side', tail=(2, 6, 1.2), tuft=True, lt=4.4, horns=1, fangs=False, tang=1.2),
    skin('2c2521', '241e1a', '3d342e', eye='9a642c', horn='6b6053', ear='332a25', muzzle='1c1714', tuft='100c0a', hoof='17120f', pattern='speckle', colors=['383028', '241e1a']),
    1.2, (1.7, 1.75), 80, 12, .28, 'walk', ('territorial', 8, 2), ['charges', 'pack', 'herd'], [], ['savanna', 'plains_warm'], (3, 5), 5, ('bull', .75), 'beef', 6, 30)
add('sloth_bear', 'Sloth Bear', 'Медведь-губач', B, dict(L=19, H=8, W=11, D=11, neck=3, nang=.15, nt=8, head=(8, 7, 6), muzzle=(5, 4, 5), ear='big', tail=(1, 2, 1.6), lt=4, claws=2.6, ruff=1.4),
    skin('1a1613', '12100e', '2a2420', eye='a8682c', muzzle='b8ab94', mane='1f1a17', sock='17130f', chest='e8dfc4', pattern='plain', shaggy=True),
    1.0, (1.35, 1.3), 60, 11, .30, 'walk', ('territorial', 8, 2), ['stands', 'fearless', 'rends'], [('hemo', 6, 1)], ['forest_warm', 'jungle'], (1, 1), 6, ('growl_big', .8), 'fur', 4, 26)
add('chacma_baboon', 'Chacma Baboon', 'Медвежий павиан', B, dict(L=13, H=9, W=7, D=7, hips=.8, slope=.12, neck=2, nang=.35, nt=5, head=(6, 5, 5), muzzle=(4, 3, 5), ear='tiny', tail=(3, 5, 1.2), lt=2.2, ruff=.6, tang=.2),
    skin('6b5a43', '8a7a62', '4a3d2e', eye='7a4a1e', muzzle='3a302a', mane='5a4a36', sock='3a3026', pattern='speckle', colors=['7d6b51', '55462f']),
    .85, (.85, 1.0), 28, 7, .34, 'climb', ('territorial', 7, 2), ['pack', 'steals'], [], ['savanna', 'mountain_warm', 'badlands'], (3, 5), 6, ('baboon', 1.0), 'none')
add('slow_loris', 'Slow Loris', 'Толстый лори', B, dict(L=8, H=5, W=5, D=5, neck=1, nang=.1, nt=4, head=(6, 5, 4), muzzle=(2, 2, 1), ear='round', tail=(1, 1, 1), lt=1.6, bigeye=True, fangs=False),
    skin('9c7a54', 'e6d6b8', '5a3f28', eye='e09030', mask='4a3020', pattern='dorsal', colors=['4a3020']),
    .55, (.45, .5), 12, 3, .12, 'climb', ('calm', 2.5, 2), ['raise', 'night'], [('cyto', 40, 2), ('agony', 20, 1)], ['jungle'], (1, 1), 6, ('loris', 1.4), 'none')
add('harpy_eagle', 'Harpy Eagle', 'Гарпия', 'eagle', dict(),
    skin('3a3b42', 'eceae4', '26272d', eye='d8a02a', headcol='a9abb2', collar='26272d', beak='2a2c30', beak2='d9b02c', crest='4a4c54', pattern='wingbars', colors=['b9bbbf']),
    .9, (.9, 1.1), 26, 8, .45, 'fly', ('hunter', 12, 0), ['swoops', 'hunts_small'], [], ['jungle'], (1, 1), 5, ('eagle', .9), 'feather')

add('blue_ringed_octopus', 'Blue-ringed Octopus', 'Синекольчатый осьминог', 'octopus', dict(),
    skin('c9a35a', 'e0c78c', 'b38a45', eye='1a120a', gloss=True, pattern='rings2', colors=['1668ff', '3a2a18'], size=4.6),
    .38, (.45, .4), 8, 2, .20, 'swim', ('calm', 2.5, 2), ['raise', 'benthic', 'ink'], [('neuro', 60, 3)], ['ocean_warm', 'beach_warm'], (1, 2), 8, ('wet', 1.3), 'ink')
add('cone_snail', 'Geography Cone Snail', 'Конус географический', 'cone_snail', dict(),
    skin('e8d5bf', 'd9b9a0', 'a35a38', eye='0a0a0a', siphon='d97a4a', gloss=True, pattern='net', colors=['9c4f30']),
    .4, (.45, .35), 10, 3, .06, 'swim', ('ambush', 1.8, 0), ['benthic'], [('neuro', 60, 3)], ['ocean_warm'], (1, 2), 7, ('wet', .9), 'shell', 10, 60)
add('man_o_war', "Portuguese Man o' War", 'Португальский кораблик', 'man_o_war', dict(),
    skin('8fa8ea', 'b58fe0', 'd48fd0', eye='000000', polyp='3f4fc4', tentacle='3a55d8', pattern='plain', clear=True),
    .75, (.8, .9), 12, 3, .06, 'drift', ('calm', 0, 0), ['toxic', 'surface'], [('agony', 30, 2), ('cardio', 10, 0)], ['ocean_warm', 'ocean'], (2, 5), 8, ('wet', .7), 'none')
add('electric_eel', 'Electric Eel', 'Электрический угорь', SN, dict(front=3, back=8, w=5, h=5, head=(6, 5, 6), fin=True),
    skin('4a4a38', 'c9772c', '35352a', eye='1a1a14', fin='5a5a44', pattern='speckle', colors=['55553f', '3c3c2e']),
    .85, (1.1, .6), 34, 4, .28, 'swim', ('territorial', 6, 1), ['shock'], [], ['swamp', 'river_warm'], (1, 1), 8, ('wet', .6), 'fish')
add('leopard_seal', 'Leopard Seal', 'Морской леопард', 'seal', dict(),
    skin('6b7680', 'cfd6da', '4a545e', eye='0a0a0a', muzzle='7a858f', gloss=True, pattern='spots', colors=['3a444e'], size=2.2),
    1.1, (1.4, 1.0), 55, 10, .34, 'swim', ('hunter', 14, 0), ['hunts_sea', 'airbreather', 'drags'], [], ['ocean_cold'], (1, 1), 8, ('seal', .8), 'fish', 2)
add('humboldt_squid', 'Humboldt Squid', 'Кальмар Гумбольдта', 'squid', dict(),
    skin('a3382c', 'd98a78', '7a241c', eye='e8d8a0', gloss=True, pattern='speckle', colors=['c2503f', '7d2a20']),
    1.0, (1.0, .9), 28, 6, .36, 'swim', ('hunter', 12, 0), ['pack', 'ink', 'night', 'drags'], [], ['ocean'], (3, 5), 6, ('wet', .5), 'ink', 0, 16)
add('tiger_shark', 'Tiger Shark', 'Тигровая акула', 'shark', dict(),
    skin('5f7078', 'e2e4de', '4a585f', eye='0a0a0a', pattern='sidestripes', colors=['3f4c54'], period=4),
    1.2, (1.9, 1.2), 70, 13, .38, 'swim', ('hunter', 12, 0), ['blood', 'circles', 'hunts_sea'], [], ['ocean_warm', 'ocean'], (1, 1), 6, ('wet', .4), 'fish', 4, 24)

assert len(SPECIES) == 50, len(SPECIES)
assert len({s['id'] for s in SPECIES}) == 50
