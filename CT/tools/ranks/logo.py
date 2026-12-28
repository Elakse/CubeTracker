"""The QBo mark: the piece seen square on. FOOT is the outline of sdf.foot(), projected and fitted with curves."""
import os
HERE=os.path.join(os.path.dirname(os.path.abspath(__file__)),"..","..","assets","logo")
FOOT="M96 37C118 25.500 143 15.600 155.200 19.200C159.100 20.400 163.300 22.900 165 26.800C169.200 36.200 175.500 133.800 173.600 146.400C172.500 153.500 169.600 159.200 164.400 164.400C159.200 169.600 153.500 172.500 146.400 173.600C133.800 175.500 36.200 169.200 26.800 165C22.900 163.300 20.400 159.100 19.200 155.200C15.600 143 25.500 118 37 96Z".replace("00 "," ").replace("00C","C")
AMBER,INK='#f6ab2b','#15100a'      # Alejo's pick, 2026-12-28: black on amber; amber alone on dark grounds
def mark(face,foot,gap=12,pad=14,bg=None,r=16):
    lo=-100-pad; n=274+2*pad; g=100+gap
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{lo} {lo} {n} {n}">'+(f'<rect x="{lo}" y="{lo}" width="{n}" height="{n}" rx="{n*.235:.0f}" fill="{bg}"/>' if bg else '')+f'<mask id="g" maskUnits="userSpaceOnUse" x="{lo}" y="{lo}" width="{n}" height="{n}"><rect x="{lo}" y="{lo}" width="{n}" height="{n}" fill="#fff"/><rect x="{-g}" y="{-g}" width="{2*g}" height="{2*g}" rx="{r+gap}"/></mask><path mask="url(#g)" fill="{foot}" d="{FOOT}"/><rect x="-100" y="-100" width="200" height="200" rx="{r}" fill="{face}"/></svg>'
W=lambda n,s:open(os.path.join(HERE,n),'w').write(s)
W('qbo-mark.svg',mark('currentColor','currentColor',pad=0)); W('qbo-mark-colour.svg',mark(AMBER,AMBER,pad=0)); W('qbo-favicon.svg',mark(INK,INK,gap=22,pad=40,bg=AMBER,r=20)); W('qbo-icon.svg',mark(INK,INK,gap=13,pad=66,bg=AMBER))
