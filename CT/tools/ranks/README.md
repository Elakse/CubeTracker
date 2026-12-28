# Rank pictures

Renders the twelve QBo corner pieces and their banners with Blender's Cycles engine, from code: there is no .blend file. The app never runs this; it only shows the pictures in `assets/ranks/`.

```
pip install bpy numpy scipy scikit-image opencv-python-headless pillow     (bpy 5.3 needs Python 3.13)
python render.py preview gold gold:rusty
python render.py still gold
python render.py banner gold
python render.py empty gold       the banner before the piece arrives
python render.py sway gold        the front: how a card moves
python render.py turn gold        the way round behind it: with sway, the full turn of an unlock
python render.py rusty gold       the few stiff frames of a rusty piece
python mould.py ids full empty    the card before the first title
```

On two CPU cores a piece takes about a minute, a banner two or three, a sway or a turn five to ten, the rusty frames two or three.

| File | Job |
| --- | --- |
| `sdf.py` | The shape: a cube with one domed corner, plus the foot. Change it here and every rank changes. |
| `corner.py`, `foot.npz` | The foot and stalk, taken from Alejo's `Corner.stl` without its magnet holes, scoops and steps. `corner.py path/to/Corner.stl` rebuilds `foot.npz` (needs `trimesh`). |
| `looks.py` | Pieces: clay, stone, bronze, clean gold |
| `looks_light.py` | Pieces: ember, sapphire, prism, aurora, eclipse |
| `looks_fine.py` | Pieces that needed closer study: obsidian (struck like a real core), steel (brushed like a watch dial), old gold, nebula; and the banners of steel and nebula |
| `banners.py` | The banner behind each piece. The piece is in the scene too, unseen, so its shadow or light on the banner is real. |
| `mould.py` | The card before the first title: a plaster mould and its 500 clay pellets, plus the map that says which pixel belongs to which pellet. |
| `scene.py` | Camera, resting pose and lights. The metals are lit with the studio photographs in `assets/*.hdr`. |
| `nodes.py` | A short way to write Blender materials. |
| `post.py` | Glow, and the corona of the eclipse. |
| `logo.py` | Writes the flat mark into `assets/logo/`, from the same outline. |
| `render.py` | Commands, sizes, and packing into WebP. |

Every look and every banner is a function; its last argument is true for the rusty version.

**Three numbers must agree** or the shadow slides away from its piece: `ASPECT` and `TALL` and the camera shift in `banners.py`, and `.rk.stage` / `.rk.piece` in `assets/rank-cards.css` (3.5, 125 %, 82.857 %, 52 %).

If you change a look, render its still, sway, turn and rusty frames again, or the card jumps when it starts to move.
