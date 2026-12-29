"""Modelleri oyunsuz çizer: python3 onizle.py çıktı.png [silah...]"""
import sys, numpy as np
sys.path.insert(0, '/home/claude/render')
import r
from PIL import Image, ImageDraw, ImageFont
from silahlar import GUNS, OPTIC, attachments
ft = ImageFont.truetype('/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf', 22)
def lines(m, tex, M, off, parts=None, sc=1., shift=(0, 0, 0)):
    out = []
    for q, f, P, n, uv in m.quads(parts):
        P = (P + np.array(shift)) * sc @ M.T + off; n = M @ n; u0, v0, u1, v1 = uv
        for p, (u, v) in zip(P, ((u0, v1), (u0, v0), (u1, v0), (u1, v1))):
            out.append(f"{tex} {p[0]} {p[1]} {p[2]} {u} {v} 255 255 255 255 {n[0]} {n[1]} {n[2]} {99 if q['glow'] else 0}")
    return out
def rot(yaw, pit):
    y, p = np.radians(yaw), np.radians(pit)
    return np.array([[1, 0, 0], [0, np.cos(p), -np.sin(p)], [0, np.sin(p), np.cos(p)]]) @ np.array([[np.cos(y), 0, np.sin(y)], [0, 1, 0], [-np.sin(y), 0, np.cos(y)]])
if __name__ == '__main__':
    names = sys.argv[2:] or list(GUNS)
    att = attachments(); r.C['ATT'] = np.asarray(att.bake(), float)
    W, H = r.W, r.H; CH = 330; S = Image.new('RGB', (W * 2, CH * len(names)))
    for i, g in enumerate(names):
        m = GUNS[g](); im = m.bake(); r.C['T'] = np.asarray(im, float)
        lo, hi = m.bounds(); L = (hi - lo).max(); c = (lo + hi) / 2
        opt = OPTIC[g]; parts = {q['part'] for q in m.boxes} - {'shell'}
        if opt: parts -= {'iron'}
        for j, (yaw, pit) in enumerate(((-90, 0), (-52, 16)) if g != 'x' else ()):
            M = rot(yaw, pit); s = 2.15 / L
            ls = lines(m, 'T', M, np.array([0, 0, -1.25]), parts, s, -c)
            if opt: ls += lines(att, 'ATT', M, np.array([0, 0, -1.25]), {opt}, s, np.array(m.anchor['optic']) - c)
            pic = r.render(ls, im=np.full((H, W, 3), 196.))
            S.paste(Image.fromarray(pic.clip(0, 255).astype('uint8')).crop((0, (H - CH) // 2, W, (H + CH) // 2)), (j * W, i * CH))
        ImageDraw.Draw(S).text((10, i * CH + 8), f'{g}  {len(m.boxes)} kutu  atlas {m.size}', font=ft, fill=(0, 0, 0))
        print(g, len(m.boxes), m.size, 'boy', round(L, 1))
    S.save(sys.argv[1])
