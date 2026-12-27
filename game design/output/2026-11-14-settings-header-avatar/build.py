from pathlib import Path
import base64,re,json

out=Path(__file__).resolve().parent
root=out.parents[2]
source=root/'game design/output/2026-11-14-settings-live-three'
html=(source/'concept-1.html').read_text()
portrait='data:image/png;base64,'+base64.b64encode((root/'game design/output/2026-11-13-settings-croatia-story/jimi-nala-left-ear.png').read_bytes()).decode()
avatar=f'<button class="creator-avatar" aria-label="Meet Jimi and Nala"><img src="{portrait}" alt="Jimi and Nala"></button>'
heart=f'<div class="footer-heart"><img src="{portrait}" alt="Coral heart"></div>'
footer=heart+'<div class="footer-brand">Tap Tap Design</div><div class="footer-made">Made with love in Croatia</div><div class="footer-legal"><span>Version 1.0</span><i>·</i><span>Privacy Policy</span></div>'
html,n=re.subn(r'<div class="invitation">.*?<div class="shade ',lambda m:footer+'</div>'+avatar+'<div class="shade ',html,flags=re.S)
assert n==2,n
css='''
.creator-avatar{position:absolute;z-index:5;left:320px;top:39px;width:50px;height:50px;border:0;border-radius:50%;padding:0;overflow:hidden;background:#fff4e5;box-shadow:0 2px 4px #aa754926;cursor:pointer}
.creator-avatar img{position:absolute;width:70px;height:auto;left:-11px;top:2px;pointer-events:none}
.creator-avatar:focus-visible{outline:3px solid #be7c59;outline-offset:3px}.creator-avatar:active{transform:scale(.95)}
.footer-heart{position:absolute;top:66px;left:170px;width:50px;height:46px;overflow:hidden;pointer-events:none}
.footer-heart img{position:absolute;width:341.74px;height:auto;left:-184.78px;top:-17.4px;max-width:none}
.footer-brand{position:absolute;top:118px;width:100%;text-align:center;font:800 18px/26px Baloo;color:#be7c59}
.footer-made{position:absolute;top:145px;width:100%;text-align:center;font:500 15px/21px Baloo;color:#cf9373}
.footer-legal{position:absolute;top:240px;width:100%;display:flex;justify-content:center;align-items:center;gap:17px;font:500 14px/20px Baloo;color:#e77449}
.footer-legal i{font-style:normal;color:#b5886f}.footer-legal span:last-child{color:#996754}
'''
html=html.replace('</style>',css+'</style>').replace('document.querySelectorAll(".cta")','document.querySelectorAll(".creator-avatar")')
html=html.replace('1 · Behind the game','Settings · Creator avatar')
html=html.replace('Actual Settings capture + proposed creator card','Top-right avatar opens the story')
html=html.replace('Original game paper, Baloo 2 and CTA artwork','Centered story modal with original game paper')
(out/'concept.html').write_text(html)
renderer=(source/'render.swift').read_text().replace("querySelector('.cta')","querySelector('.creator-avatar')")
(out/'render.swift').write_text(renderer)
(out/'provenance.json').write_text(json.dumps({'scope':'Design prototype only. Original upper Settings cards retained in actual screenshot. Creator avatar covers DEV gear and opens story modal. Footer now only centered heart, studio, origin and one-line version/privacy.','avatarAndHeart':'CSS viewports on existing jimi-nala-left-ear.png; no changes to original image bytes.','copy':['Tap Tap Design','Made with love in Croatia','Version 1.0 · Privacy Policy']},indent=2))
print(out/'concept.html')
