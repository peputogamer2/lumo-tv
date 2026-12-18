"""Genera SVG de vista previa y vectores Android desde art.py.

Uso: python3 -I gen.py <carpeta_salida> [carpeta_res]
"""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from art import LONCO  # noqa: E402


def svg_layers(layers, scale=1.0, dx=0.0, dy=0.0):
    out = []
    tr = f' transform="translate({dx},{dy}) scale({scale})"' if (scale != 1 or dx or dy) else ""
    out.append(f"<g{tr}>")
    for L in layers:
        a = L.get("alpha", 1.0)
        if "fill" in L:
            out.append(f'<path d="{L["d"]}" fill="{L["fill"]}" fill-opacity="{a}"/>')
        else:
            out.append(f'<path d="{L["d"]}" fill="none" stroke="{L["stroke"]}" stroke-width="{L["w"]}" '
                       f'stroke-linecap="round" stroke-linejoin="round" stroke-opacity="{a}"/>')
    out.append("</g>")
    return "\n".join(out)


def vec_layers(layers, indent="    "):
    out = []
    for L in layers:
        a = L.get("alpha", 1.0)
        if "fill" in L:
            alpha = f'\n{indent}    android:fillAlpha="{a}"' if a != 1.0 else ""
            out.append(f'{indent}<path\n{indent}    android:fillColor="{L["fill"]}"{alpha}\n'
                       f'{indent}    android:pathData="{L["d"]}" />')
        else:
            alpha = f'\n{indent}    android:strokeAlpha="{a}"' if a != 1.0 else ""
            out.append(f'{indent}<path\n{indent}    android:strokeColor="{L["stroke"]}"\n'
                       f'{indent}    android:strokeWidth="{L["w"]}"{alpha}\n'
                       f'{indent}    android:strokeLineCap="round"\n{indent}    android:strokeLineJoin="round"\n'
                       f'{indent}    android:fillColor="#00000000"\n{indent}    android:pathData="{L["d"]}" />')
    return "\n".join(out)


# Fondo circular del ícono (detrás del lonco)
ICON_BG = [
    dict(fill="#0A0C13", d="M0,0h108v108h-108z"),
    dict(fill="#13283A", d="M54,54m-50,0a50,50 0 1,0 100,0a50,50 0 1,0 -100,0"),
    dict(fill="#26E6C3", d="M54,54m-50,0a50,50 0 1,0 100,0a50,50 0 1,0 -100,0", alpha=0.10),
]
# Recorte circular simulado: el poncho sale del círculo, así que se tapa abajo con el fondo.
ICON_CLIP_RING = [
    dict(fill="#0A0C13", d="M0,0h108v108h-108zM54,4a50,50 0 1,0 0.01,0z"),
]


def main():
    out = Path(sys.argv[1])
    out.mkdir(parents=True, exist_ok=True)
    res = Path(sys.argv[2]) if len(sys.argv) > 2 else None

    icon_svg = ('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="432" height="432">'
                + svg_layers(ICON_BG) + svg_layers(LONCO) + svg_layers(ICON_CLIP_RING) + "</svg>")
    (out / "icon.svg").write_text(icon_svg)
    mark_svg = ('<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 108 108" width="432" height="432">'
                + svg_layers(LONCO) + "</svg>")
    (out / "mark.svg").write_text(mark_svg)

    if res:
        head = ('<?xml version="1.0" encoding="utf-8"?>\n{comment}\n'
                '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
                '    android:width="{w}dp"\n    android:height="{h}dp"\n'
                '    android:viewportWidth="108"\n    android:viewportHeight="108">\n')
        icon = (head.format(comment="<!-- Logo de Chanta IPTV: lonco mapuche con trarilonko y makuñ. Generado desde scripts/logo/art.py -->", w=108, h=108)
                + vec_layers(ICON_BG) + "\n" + vec_layers(LONCO) + "\n" + vec_layers(ICON_CLIP_RING) + "\n</vector>\n")
        (res / "drawable" / "ic_launcher.xml").write_text(icon)
        mark = (head.format(comment="<!-- Lonco sin fondo, para mostrar junto al nombre. Generado desde scripts/logo/art.py -->", w=108, h=108)
                + vec_layers(LONCO) + "\n</vector>\n")
        (res / "drawable" / "ic_lonco.xml").write_text(mark)


if __name__ == "__main__":
    main()
