"""The QBo logo, as flat SVG files. The piece seen square on is the Q: FOOT is the outline of sdf.foot(), projected, fitted with curves
and cut where the gap runs. LETTERS were drawn for it, with its strokes and corners. The Android app has the same shapes in intro/Logo.kt."""
import os
HERE=os.path.join(os.path.dirname(os.path.abspath(__file__)),"..","..","assets","logo")
FOOT="M122.0 25.0C135.4 19.9 147.7 17.0 155.2 19.2C159.1 20.4 163.3 22.9 165 26.8C169.2 36.2 175.5 133.8 173.6 146.4C172.5 153.5 169.6 159.2 164.4 164.4C159.2 169.6 153.5 172.5 146.4 173.6C133.8 175.5 36.2 169.2 26.8 165C22.9 163.3 20.4 159.1 19.2 155.2C17.0 147.7 19.9 135.4 25.0 122.0H80A42 42 0 0 0 122 80Z"
LETTERS="M212.4 -100H325.4Q335.3 -100 343.9 -95Q352.5 -90.1 357.4 -81.5Q362.4 -72.9 362.4 -63V-28Q362.4 -22.5 360.8 -17.2Q359.2 -12 356.1 -7.4Q355.6 -6.5 355.5 -5.5Q355.4 -4.5 355.8 -3.5Q356.3 -2.6 357.1 -2Q364.3 3.3 368.4 11.2Q372.4 19.1 372.4 28V63Q372.4 72.9 367.4 81.5Q362.5 90.1 353.9 95Q345.3 100 335.4 100H212.4Q208.7 100 205.4 98.1Q202.2 96.2 200.3 93Q198.4 89.8 198.4 86V-86Q198.4 -89.8 200.3 -93Q202.2 -96.2 205.4 -98.1Q208.7 -100 212.4 -100ZM262.4 -60H300.4Q304.1 -60 307.4 -58.1Q310.6 -56.2 312.5 -53Q314.4 -49.8 314.4 -46V-34Q314.4 -30.2 312.5 -27Q310.6 -23.8 307.4 -21.9Q304.1 -20 300.4 -20H262.4Q258.6 -20 255.4 -21.9Q252.2 -23.8 250.3 -27Q248.4 -30.2 248.4 -34V-46Q248.4 -49.8 250.3 -53Q252.2 -56.2 255.4 -58.1Q258.6 -60 262.4 -60ZM262.4 20H308.4Q312.1 20 315.4 21.9Q318.6 23.8 320.5 27Q322.4 30.2 322.4 34V46Q322.4 49.8 320.5 53Q318.6 56.2 315.4 58.1Q312.1 60 308.4 60H262.4Q258.6 60 255.4 58.1Q252.2 56.2 250.3 53Q248.4 49.8 248.4 46V34Q248.4 30.2 250.3 27Q252.2 23.8 255.4 21.9Q258.6 20 262.4 20ZM434.4 -54H530.4Q539.8 -54 547.9 -49.3Q556 -44.6 560.7 -36.5Q565.4 -28.4 565.4 -19V65Q565.4 74.4 560.7 82.5Q556 90.6 547.9 95.3Q539.8 100 530.4 100H434.4Q425 100 416.9 95.3Q408.8 90.6 404.1 82.5Q399.4 74.4 399.4 65V-19Q399.4 -28.4 404.1 -36.5Q408.8 -44.6 416.9 -49.3Q425 -54 434.4 -54ZM465.4 -11H499.4Q503.7 -11 507.4 -8.9Q511.1 -6.7 513.3 -3Q515.4 0.7 515.4 5V41Q515.4 45.3 513.3 49Q511.1 52.7 507.4 54.9Q503.7 57 499.4 57H465.4Q461.1 57 457.4 54.9Q453.7 52.7 451.5 49Q449.4 45.3 449.4 41V5Q449.4 0.7 451.5 -3Q453.7 -6.7 457.4 -8.9Q461.1 -11 465.4 -11Z"
PIECE=f'<path d="{FOOT}"/><rect x="-100" y="-100" width="200" height="200" rx="20"/>'
PINK,INK='#ff0059','#121212'      # Alejo's pick, 2026-12-29: ink on pink; pink alone on dark grounds, ink alone on light ones
def svg(box,body,fill): return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{box}" fill="{fill}">{body}</svg>\n'
def tile(pad,ground=PINK):        # the piece on a rounded square, as an app icon
    lo=-100-pad; n=274+2*pad; return svg(f'{lo} {lo} {n} {n}',f'<rect x="{lo}" y="{lo}" width="{n}" height="{n}" rx="{n*.235:.0f}" fill="{ground}"/>'+PIECE,INK)
def write(name,text):
    with open(os.path.join(HERE,name),'w',newline='\n') as f: f.write(text)
if __name__=='__main__':
    MARK='-100 -100 274 274'; WORD='-100 -100 666 274'; letters=f'<path fill-rule="evenodd" d="{LETTERS}"/>'
    write('qbo-mark.svg',svg(MARK,PIECE,'currentColor')); write('qbo-mark-colour.svg',svg(MARK,PIECE,PINK))
    write('qbo-logo.svg',svg(WORD,PIECE+letters,'currentColor')); write('qbo-logo-colour.svg',svg(WORD,PIECE+letters,PINK))
    write('qbo-favicon.svg',tile(40)); write('qbo-icon.svg',tile(66))
