from pathlib import Path
import base64,re,json

out=Path(__file__).resolve().parent
root=out.parents[2]
source=root/'game design/output/2026-11-14-settings-live-three/concept-1.html'
html=source.read_text()
chevron='data:image/png;base64,'+base64.b64encode((root/'assets/chevron-back@3x.png').read_bytes()).decode()
duo='data:image/png;base64,'+base64.b64encode((root/'game design/output/2026-11-13-trampoline-nala-match/jimi-nala-trampoline-matched.png').read_bytes()).decode()
paper='data:image/png;base64,'+base64.b64encode((root/'assets/modals/paper.png').read_bytes()).decode()
row=f'''<button class="creator-row" aria-label="Behind the game. Learn more"><span class="row-paper"><img src="{paper}" alt=""></span><span class="row-illustration"><img src="{duo}" alt="Jimi and Nala"></span><span class="row-copy"><strong>Behind the game</strong><span>Learn more</span></span><img class="row-chevron" src="{chevron}" alt=""></button>'''
start='<div class="invitation">'
# Replace both footer invitations and their separate large illustration, retaining
# the actual screenshot, full background composition and existing story modal.
pattern=r'<div class="invitation">.*?<div class="studio">'
html,n=re.subn(pattern,lambda _:row+'<div class="studio">',html,flags=re.S)
assert n==2,n
css='''
.creator-row{position:absolute;top:23px;left:38px;width:316px;height:110px;border:0;padding:0;background:none;cursor:pointer;isolation:isolate;transform:rotate(.6deg);font-family:Baloo;text-align:left;filter:drop-shadow(0 4px 6px #ad66332e)}
.row-paper{position:absolute;inset:0;overflow:hidden;border-radius:22px;opacity:.8;z-index:-1;clip-path:path("M22 0 L56 0 L57 1 L58 0 L126 0 L127 0.8 L128 0 L210 0 L211 1 L212 0 L294 0 Q316 0 316 22 L316 49 L315 50 L316 51 L316 88 Q316 110 294 110 L252 110 L251 109 L250 110 L177 110 L176 109.2 L175 110 L97 110 L96 109 L95 110 L22 110 Q0 110 0 88 L0 57 L1 56 L0 55 L0 22 Q0 0 22 0 Z")}
.row-paper img{position:absolute;width:316px;height:425.385px;left:0;top:-157.692px}
.row-illustration{position:absolute;left:11px;top:17px;width:94px;height:76px;overflow:hidden;pointer-events:none}
.row-illustration img{position:absolute;width:94px;height:auto;left:0;top:0}
.row-copy{position:absolute;left:94px;top:28px;width:157px;display:flex;flex-direction:column;gap:1px}
.row-copy strong{font:800 20px/27px Baloo;color:#e8744a;white-space:nowrap}
.row-copy>span{font:500 18px/23.4px Baloo;color:#cf9373}
.row-chevron{position:absolute;left:260px;top:41px;width:28px;height:28px;object-fit:contain;transform:scaleX(-1);pointer-events:none}
.creator-row:focus-visible{outline:3px solid #be7c59;outline-offset:4px;border-radius:22px}
.creator-row:active{transform:rotate(.6deg) scale(.985)}
'''
html=html.replace('</style>',css+'</style>').replace('document.querySelectorAll(".cta")','document.querySelectorAll(".creator-row")')
html=html.replace('1 · Behind the game','Behind the game · Matching Settings row')
html=html.replace('Actual Settings capture + proposed creator card','Same paper, card height and alignment as Settings rows')
html=html.replace('Original game paper, Baloo 2 and CTA artwork','Click the new row to open the centered story modal')
(out/'concept.html').write_text(html)
(out/'provenance.json').write_text(json.dumps({'scope':'Design prototype only. Fourth Settings row, all artwork contained inside paper. Existing upper cards unchanged in actual screenshot.','paper':'assets/modals/paper.png, same 316x110 original Settings surface; uniform width crop at 0.5, opacity 0.8','fonts':'Original Baloo2 ExtraBold / Medium','chevron':'assets/chevron-back@3x.png, the exact Journey Hub back image, rendered with horizontal mirror','copy':['Behind the game','Learn more']},indent=2))
print(out/'concept.html')
