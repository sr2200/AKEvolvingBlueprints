"""段階12g の種類のデータ（kind/<id>.json）と言語ファイルのキーを、手順の遺伝子の一覧から書き出す。

使い方（Source/EvolvingBlueprints で）：
  1. gradlew test --tests '*KindSpecDump'  … build/specs.txt に手順の遺伝子の一覧を書く
  2. python tools/kindgen/kindgen.py        … KINDS に書いた種類の JSON と、言語ファイルのキーを書く
種類のデータの遺伝子は、手順の既定の一覧（defaultSpec）と同じにする（BundledDataTest）。fit_site は元の種類の JSON から写す。
"""
import json, os, re, sys

ROOT = os.path.join(os.path.dirname(__file__), '..', '..')
RES = os.path.join(ROOT, 'src', 'main', 'resources')
KIND_DIR = os.path.join(RES, 'data', 'ak_blueprints', 'ak_blueprints', 'kind')
LANG = os.path.join(RES, 'assets', 'ak_blueprints', 'lang')

sys.path.insert(0, os.path.dirname(__file__))
from kinds import KINDS, BASE_NAMES, DESCRIBE  # noqa: E402


def read_specs():
    genes, maps = {}, {}
    for line in open(os.path.join(ROOT, 'build', 'specs.txt'), encoding='utf-8'):
        line = line.rstrip('\n')
        if not line:
            continue
        p = line.split('|')
        if p[0] == '#map':
            maps[(p[1], p[2])] = (p[3], None if p[4] == 'same' else [int(x) for x in p[4].strip('[]').split(',')])
            continue
        kid, name, group, mn, mx, de, swap, weights, active = p
        w = [int(x) for x in weights.strip('[]').split(',')] if weights != '[]' else []
        genes.setdefault(kid, []).append(dict(name=name, group=group, min=int(mn), max=int(mx), default=int(de), swap=swap == 'true',
                                              weights=w, active=active))
    return genes, maps


COLOR = ('main_color', 'accent_color')


def gene_json(g, fit):
    if g['group'] == 'materials' and g['name'] not in COLOR:
        return {'group': 'materials'}
    o = {'group': g['group'], 'min': g['min'], 'max': g['max'], 'default': g['default']}
    if g['swap']:
        o['swap'] = True
    if g['weights']:
        o['weights'] = g['weights']
    if fit is not None:
        o['fit_site'] = fit
    if g['active']:
        a, m = g['active'].split(':')
        o['active_if'] = {'gene': a, 'min': int(m)}
    return o


def base_fits(base):
    path = os.path.join(KIND_DIR, base + '.json')
    if not os.path.exists(path):
        return {}
    k = json.load(open(path, encoding='utf-8'))
    return {n: g['fit_site'] for n, g in k['genes'].items() if 'fit_site' in g}


def site(s):
    return {'width': s[0], 'depth': s[1], 'height': s[2]}


def main():
    genes, maps = read_specs()
    lang = {'ja_jp': {}, 'en_us': {}}
    for kid, meta in KINDS.items():
        base = meta.get('base')
        fits = base_fits(base) if base else {}
        fits.update(meta.get('fit_site', {}))
        out = {'layout': kid, 'order': meta['order'], 'category': meta['category'], 'tab': meta['tab']}
        if meta.get('default_palette'):
            out['default_palette'] = 'ak_blueprints:' + meta['default_palette']
        out['default_site'] = site(meta['default_site'])
        out['max_site'] = site(meta['max_site'])
        if meta.get('min_site'):
            out['min_site'] = site(meta['min_site'])
        out['genes'] = {g['name']: gene_json(g, fits.get(g['name'])) for g in genes[kid]}
        with open(os.path.join(KIND_DIR, kid + '.json'), 'w', encoding='utf-8', newline='') as f:
            f.write(json.dumps(out, indent='\t', ensure_ascii=False) + '\n')
        for code, i in (('ja_jp', 0), ('en_us', 1)):
            lang[code]['kind.ak_blueprints.' + kid] = meta['name'][i]
        # 値の名前：元の種類の名前を写す（入れ替えの遺伝子は選べる値だけ）。元の種類に無ければ BASE_NAMES、それも無ければ小屋の名前。
        # 入れ替えの遺伝子は全部の値に名前が要る。数の遺伝子は、名前がそろう時だけ写す（扉の位置・壁の混ぜ方など）
        for g in genes[kid]:
            if g['group'] == 'materials':
                continue
            src, values = maps.get((kid, g['name']), (base or kid, None))
            names = {}
            for v in range(g['min'], g['max'] + 1):
                bv = values[v] if values else v
                for code in ('ja_jp', 'en_us'):
                    name = BASE_NAMES.get((src, g['name'], bv), [None, None])[0 if code == 'ja_jp' else 1]
                    for k in (src, 'cottage'):
                        if name is None:
                            name = load_lang(code).get('gene.ak_blueprints.%s.%s.%d' % (k, g['name'], bv))
                    names[(code, v)] = name
            if any(n is None for n in names.values()):
                if g['swap']:
                    raise SystemExit('no value name: %s %s %s' % (kid, src, g['name']))
                continue
            for (code, v), name in names.items():
                lang[code]['gene.ak_blueprints.%s.%s.%d' % (kid, g['name'], v)] = name
    for key, (ja, en) in DESCRIBE.items():
        lang['ja_jp']['describe.ak_blueprints.' + key] = ja
        lang['en_us']['describe.ak_blueprints.' + key] = en
    for code, add in lang.items():
        write_lang(code, add)
    print('kinds:', len(KINDS), 'keys:', len(lang['ja_jp']))


_cache = {}


def load_lang(code):
    if code not in _cache:
        _cache[code] = json.load(open(os.path.join(LANG, code + '.json'), encoding='utf-8'))
    return _cache[code]


def write_lang(code, add):
    """足すキー：あれば値を置きかえ、無ければ前置き（先頭の2つ）が同じキーの後ろ（無ければ最後）に足す。"""
    path = os.path.join(LANG, code + '.json')
    data = json.load(open(path, encoding='utf-8'))
    items = list(data.items())
    for key, value in add.items():
        if key in data:
            items = [(k, value if k == key else v) for k, v in items]
            data[key] = value
            continue
        prefix = '.'.join(key.split('.')[:2]) + '.'
        at = len(items)
        for n, (k, _) in enumerate(items):
            if k.startswith(prefix):
                at = n + 1
        items.insert(at, (key, value))
        data[key] = value
    with open(path, 'w', encoding='utf-8', newline='') as f:
        f.write(json.dumps(dict(items), indent='\t', ensure_ascii=False) + '\n')


if __name__ == '__main__':
    main()
