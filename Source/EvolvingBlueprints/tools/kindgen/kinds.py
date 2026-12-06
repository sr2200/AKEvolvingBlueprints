"""段階12g の種類の、データ（並び・タブ・敷地・おすすめの様式）と名前。遺伝子は手順（Java）から書き出す。"""

# id: name (ja, en), base（fit_site と値の名前を写す元の種類）, order, category, tab, default_palette, sites (幅, 奥行き, 高さ)
KINDS = {
    # ---- 和風（R59） ----
    'storehouse': dict(name=('蔵', 'Storehouse'), base='cottage', order=300, category='main', tab='japanese', default_palette='japanese',
                       default_site=(11, 11, 14), max_site=(15, 15, 20)),
    'machiya': dict(name=('町家', 'Townhouse'), base='cottage', order=310, category='main', tab='japanese', default_palette='japanese',
                    default_site=(11, 17, 14), max_site=(13, 25, 20)),
    'farmhouse_thatched': dict(name=('茅葺きの農家', 'Thatched Farmhouse'), base='cottage', order=320, category='main', tab='japanese',
                               default_palette='japanese', default_site=(15, 13, 14), max_site=(21, 17, 20)),
    'inn': dict(name=('宿', 'Inn'), base='cottage', order=330, category='large', tab='japanese', default_palette='japanese',
                default_site=(17, 15, 18), max_site=(25, 21, 24)),
    'temple': dict(name=('寺', 'Temple'), base='cottage', order=340, category='large', tab='japanese', default_palette='japanese',
                   default_site=(21, 19, 16), max_site=(31, 31, 24)),
    'shrine': dict(name=('神社', 'Shrine'), base='cottage', order=350, category='large', tab='japanese', default_palette='japanese',
                   default_site=(13, 13, 14), max_site=(19, 19, 18)),
    'pagoda': dict(name=('五重塔', 'Pagoda'), base='tiered', order=360, category='large', tab='japanese', default_palette='japanese',
                   default_site=(15, 15, 30), max_site=(21, 21, 64), min_site=(7, 7, 8)),
    'japanese_castle': dict(name=('和風の城', 'Japanese Castle'), base='tiered', order=370, category='large', tab='japanese',
                            default_palette='japanese', default_site=(25, 25, 36), max_site=(31, 31, 64), min_site=(7, 7, 8)),
    'tea_house': dict(name=('茶室', 'Tea House'), base='cottage', order=380, category='small', tab='japanese', default_palette='japanese',
                      default_site=(9, 9, 9), max_site=(11, 11, 12), min_site=(5, 5, 6)),
    'torii': dict(name=('鳥居', 'Torii Gate'), base=None, order=390, category='small', tab='japanese', default_palette='japanese',
                  default_site=(11, 3, 9), max_site=(15, 5, 14), min_site=(7, 1, 6)),
    'stone_lantern': dict(name=('石灯籠', 'Stone Lantern'), base=None, order=400, category='small', tab='japanese', default_palette='japanese',
                          default_site=(3, 3, 6), max_site=(5, 5, 9), min_site=(3, 3, 5)),
    'bell_tower_jp': dict(name=('鐘つき堂', 'Bell Pavilion'), base='gazebo', order=410, category='small', tab='japanese',
                          default_palette='japanese', default_site=(9, 9, 9), max_site=(13, 13, 12), min_site=(5, 5, 5)),
}

# (元の種類, 遺伝子, 値) → (ja, en)。元の種類に名前が無い値
BASE_NAMES = {
    ('tiered', 'tier_count', 3): ('3つの層', '3 tiers'),
    ('tiered', 'tier_count', 5): ('5つの層', '5 tiers'),
    ('tiered', 'tier_roof', 0): ('寄棟', 'Hip'),
    ('tiered', 'tier_roof', 1): ('入母屋', 'Hip-and-gable'),
    ('tiered', 'tier_roof', 2): ('とんがり', 'Spire'),
    ('torii', 'kasagi', 0): ('まっすぐ', 'Straight'),
    ('torii', 'kasagi', 1): ('はしが反る', 'Upturned ends'),
    ('stone_lantern', 'cap_shape', 0): ('石', 'Stone'),
    ('stone_lantern', 'cap_shape', 1): ('屋根の材料', 'Roofing'),
}

# 案の説明の文（describe.ak_blueprints.<キー>）
DESCRIBE = {
    'finial.on': ('てっぺんの飾りを付けた', 'Added a finial'),
    'finial.off': ('てっぺんの飾りを外した', 'Removed the finial'),
    'kasagi.changed': ('笠木が%sから%sになった', 'Top beam: %s → %s'),
    'nuki.on': ('2本目の横木を付けた', 'Added the lower crossbeam'),
    'nuki.off': ('2本目の横木を外した', 'Removed the lower crossbeam'),
    'pillar_base.on': ('柱の台を付けた', 'Added pillar bases'),
    'pillar_base.off': ('柱の台を外した', 'Removed the pillar bases'),
    'pillar_height.up': ('柱が高くなった', 'Taller pillars'),
    'pillar_height.down': ('柱が低くなった', 'Shorter pillars'),
    'span.up': ('柱の間が広くなった', 'Wider gap between the pillars'),
    'span.down': ('柱の間が狭くなった', 'Narrower gap between the pillars'),
    'stone_base.up': ('石垣が高くなった', 'Higher stone base'),
    'stone_base.down': ('石垣が低くなった', 'Lower stone base'),
    'tier_count.up': ('層が増えた', 'More tiers'),
    'tier_count.down': ('層が減った', 'Fewer tiers'),
    'tier_count.changed': ('層が%sから%sになった', 'Tiers: %s → %s'),
    'tier_height.up': ('層が高くなった', 'Taller tiers'),
    'tier_height.down': ('層が低くなった', 'Shorter tiers'),
    'tier_roof.changed': ('いちばん上の屋根が%sから%sになった', 'Top roof: %s → %s'),
    'tier_shrink.up': ('上の層ほど細くなった', 'Upper tiers narrow more'),
    'tier_shrink.down': ('上の層の細り方がゆるくなった', 'Upper tiers narrow less'),
    'cap_shape.changed': ('笠が%sから%sになった', 'Cap: %s → %s'),
}
