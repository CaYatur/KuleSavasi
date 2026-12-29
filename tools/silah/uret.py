"""Silah modellerini, dokularını ve eşya modellerini üretir: python3 tools/silah/uret.py"""
import glob, os
from silahlar import GUNS, OPTIC, attachments
from kit import Model
import esyalar

R = os.path.join(os.path.dirname(os.path.abspath(__file__)), '../../src/main/resources/assets/kulesavasi')
GRIPS = {}


def merge(m, att, name):
    """Eşya modeline varsayılan optiği ekler."""
    ox, oy, oz = m.anchor['optic']
    for q in att.boxes:
        if q['part'] != name: continue
        q = dict(q); q['a'] = (q['a'][0] + ox, q['a'][1] + oy, q['a'][2] + oz); q['b'] = (q['b'][0] + ox, q['b'][1] + oy, q['b'][2] + oz)
        if q['rot']:
            ax, d, o = q['rot']; q['rot'] = (ax, d, (o[0] + ox, o[1] + oy, o[2] + oz))
        m.boxes.append(q)


def main():
    tex = os.path.join(R, 'textures/block/gun'); mod = os.path.join(R, 'gunmodel')
    os.makedirs(tex, exist_ok=True); os.makedirs(mod, exist_ok=True)
    for f in glob.glob(tex + '/*.png') + glob.glob(mod + '/*.txt'): os.remove(f)
    att = attachments(); att.bake().save(f'{tex}/eklenti.png', optimize=True); att.write_txt(f'{mod}/eklenti.txt')
    for key, fn in GUNS.items():
        m = fn(); m.bake().save(f'{tex}/{key}.png', optimize=True); m.write_txt(f'{mod}/{key}.txt')
        # eşya modeli: aynı kutular + varsayılan optik, ayrı atlasta
        e = fn(); hide = ['shell']
        if OPTIC[key]: merge(e, attachments(), OPTIC[key]); hide.append('iron')
        e.bake().save(f'{tex}/{key}_esya.png', optimize=True)
        third = .9 if key in ('pistol', 'deagle') else .56
        rh = m.anchor['rhand']
        n = e.write_item(os.path.join(R, f'models/item/gun_{key}.json'), f'kulesavasi:block/gun/{key}_esya', third=third, grip=rh, hide=hide,
                         gui=11.5 if key in ('pistol', 'deagle') else 15.5)
        if key == 'rpg7':
            # Roket eşyası da namludaki roketin aynısıdır
            w = Model('roket'); w.boxes = [q for q in fn().boxes if q['part'] == 'rocket']
            w.bake().save(f'{tex}/roket_esya.png', optimize=True)
            lo, hi = w.bounds()
            w.write_item(os.path.join(R, 'models/item/rpg_rocket.json'), 'kulesavasi:block/gun/roket_esya', third=.6, grip=tuple((lo + hi) / 2), gui=14.5)
        print(key, len(m.boxes), 'kutu,', n, 'eşya parçası')
    esyalar.yaz(R)


if __name__ == '__main__':
    main()
