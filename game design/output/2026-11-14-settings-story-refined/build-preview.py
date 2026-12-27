from pathlib import Path
import base64
import json

root = Path(__file__).resolve().parents[3]
out = Path(__file__).parent
def uri(path, mime='image/png'):
    return 'data:' + mime + ';base64,' + base64.b64encode((root / path).read_bytes()).decode()

assets = {
    'font': uri('assets/fonts/Baloo2-Medium.ttf', 'font/ttf'),
    'bold': uri('assets/fonts/Baloo2-ExtraBold.ttf', 'font/ttf'),
    'screen': uri('game design/output/2026-11-14-settings-five-copy-concepts/02-behind-the-game.png'),
    'duo': uri('game design/output/2026-11-13-trampoline-nala-match/jimi-nala-trampoline-matched.png'),
    'paper': uri('assets/modals/arcade-paper/paper-01-worn@3x.png'),
    'background': uri('assets/paper-bg@3x.png'),
    'cta': uri('assets/ui/native-end-run-cta-shallow-v4/primary/restart-240-4x.png'),
    'close': uri('assets/close-icon@3x.png'),
}
paragraphs = [
    'Tap Tap Design is my one-person studio in Croatia.',
    'For a year and a half, Stack to Six filled my days and quite a few nights. I dreamed it up, designed it, built it and crafted every animation.',
    'A thousand games later, I still fall for “just one more round.” Apparently, that applies to making games, too.',
    'Nala is my dog and constant sidekick. I made the game. She made sure I never worked alone.',
]
copy = {'card': {'title': 'Behind the game', 'body': 'I’m Jimi, the creator. This is Nala, my everyday sidekick.', 'cta': 'Meet us'}, 'modal': {'title': 'Hi, I’m Jimi.', 'paragraphs': paragraphs, 'closing': 'Thanks for playing.', 'signature': 'Jimi & Nala'}, 'note': 'Design prototype only. Embedded original Baloo 2 fonts and original primary sculpted CTA raster from the application. Original illustration displayed with a CSS viewport hiding its trampoline; no raster edits. Upper Settings cards retained as reference screenshot. Production code unchanged.'}
(out / 'copy.json').write_text(json.dumps(copy, ensure_ascii=False, indent=2))
css = '''
*{box-sizing:border-box} @font-face{font-family:Baloo;src:url(__FONT__);font-weight:500}@font-face{font-family:Baloo;src:url(__BOLD__);font-weight:800}
body{margin:0;background:#f2ede7;color:#98634d;font-family:Baloo,sans-serif;font-weight:500}main{width:920px;margin:auto;padding:25px 55px 22px;display:flex;gap:50px}section{width:360px;flex:none}h1{font-weight:800;font-size:20px;margin:0 0 10px;text-align:center;color:#82593f}.phone{position:relative;width:360px;height:730px;isolation:isolate}.reference{position:absolute;inset:0;width:360px;height:730px}.footer{position:absolute;top:472px;left:24px;right:24px;bottom:24px;background:#f8eddf url(__BG__) center/cover no-repeat;border-radius:0 0 44px 44px}.invitation{position:absolute;top:25px;left:10px;width:292px;height:168px;border-radius:20px;isolation:isolate}.paper{position:absolute;inset:0;border-radius:20px;box-shadow:0 7px 12px #ac78582b;background:#fff8ed url(__PAPER__) center/cover no-repeat;opacity:.9;z-index:-1}.intro{position:absolute;top:9px;left:13px;width:139px}.intro h2{font-weight:800;font-size:25px;line-height:25px;letter-spacing:-.3px;margin:0 0 8px;color:#995e43}.intro p{font-size:14px;line-height:17px;margin:0 0 5px}.cta{position:relative;display:flex;align-items:center;justify-content:center;border:0;width:142px;height:47.333px;background:transparent url(__CTA__) center/100% 100% no-repeat;color:#fff6e1;font:800 22px Baloo;cursor:pointer;padding:0 2px 5px;filter:drop-shadow(0 3px 2px #985b3520)}.cta:focus-visible,.close:focus-visible{outline:3px solid #ad704d;outline-offset:3px}.cta:active{transform:translateY(2px)}.duo{position:absolute;overflow:hidden;pointer-events:none}.duo img{position:absolute;left:0;top:0;width:100%;height:auto}.footer .duo{width:205px;height:167px;left:112px;top:-7px;z-index:2}.studio{position:absolute;top:199px;width:100%;text-align:center;font-size:13px;color:#b17e65}.legal{position:absolute;top:225px;width:100%;display:flex;justify-content:center;gap:13px;font-size:12px;line-height:18px;color:#b17e65}.legal span:last-child{color:#926047}.shade{z-index:10;position:absolute;inset:18px 22px 24px;border-radius:46px;background:#4c392f80;display:flex;align-items:center;justify-content:center}.modal{position:relative;width:284px;padding:130px 23px 24px;background:#fff8ec url(__PAPER__) center/cover no-repeat;border-radius:24px 24px 30px 30px;box-shadow:0 12px 25px #442c4438;text-align:center}.modal .duo{width:148px;height:120px;left:67px;top:10px}.modal h2{font-size:28px;line-height:35px;font-weight:800;margin:0 0 13px;color:#99634b}.modal p{font-size:14.25px;line-height:18.3px;margin:0 0 12px;color:#ad8675}.modal strong{font-weight:800;color:#99634b}.sign{font-size:16px;line-height:22px;color:#99634b}.close{position:absolute;right:-6px;top:-8px;width:40px;height:40px;border:0;border-radius:14px;background:#fff6e9 url(__PAPER__) center/150px;box-shadow:0 3px 6px #82593725;cursor:pointer;z-index:3}.close img{width:18px;height:18px;object-fit:contain}.overlay{display:none}.overlay.open{display:flex}.caption{text-align:center;font-size:12px;color:#957c6c;margin:7px 0 0}.hint{max-width:760px;margin:0 auto;text-align:center;font-size:13px;line-height:19px;color:#a58b77}
'''
for token,key in [('FONT','font'),('BOLD','bold'),('BG','background'),('PAPER','paper'),('CTA','cta')]: css=css.replace("__"+token+"__",assets[key])
duo=f'<div class="duo"><img src="{assets["duo"]}" alt="Jimi holding Nala as they jump together"></div>'
modal=f'''<article class="modal" role="dialog" aria-modal="true" aria-label="Hi, I’m Jimi."><button class="close" aria-label="Close story"><img src="{assets['close']}" alt=""></button>{duo}<h2>Hi, I’m Jimi.</h2>{''.join('<p>'+p+'</p>' for p in paragraphs)}<div class="sign"><strong>Thanks for playing.</strong><br>Jimi &amp; Nala</div></article>'''
footer=f'''<div class="footer"><div class="invitation"><div class="paper"></div><div class="intro"><h2>Behind<br>the game</h2><p>I’m Jimi, the creator.<br>This is Nala, my<br>everyday sidekick.</p><button class="cta" aria-label="Meet Jimi and Nala">Meet us</button></div></div>{duo}<div class="studio">Tap Tap Design · Croatia</div><div class="legal"><span>Version 1.0</span><span>·</span><span>Privacy Policy</span></div></div>'''
phone=f'<div class="phone"><img class="reference" src="{assets["screen"]}" alt="Settings with Sounds, Music and Vibration cards">{footer}'
html='<!doctype html><html lang="en"><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Stack to Six · Behind the game</title><style>'+css+'</style><main><section><h1>Settings</h1>'+phone+'<div class="shade overlay">'+modal+'</div></div><p class="caption">Click Meet us to open the story.</p></section><section><h1>Our story</h1>'+phone+'<div class="shade">'+modal+'</div></div><p class="caption">Original Baloo 2 type and sculpted CTA artwork.</p></section></main><p class="hint">Design prototype · Upper cards retained from your reference · No changes to the Native app</p><script>document.querySelectorAll(".cta").forEach(b=>b.addEventListener("click",()=>document.querySelector(".overlay").classList.add("open")));document.querySelectorAll(".close").forEach(b=>b.addEventListener("click",()=>{const shade=b.closest(".shade");if(shade.classList.contains("overlay"))shade.classList.remove("open");else shade.style.display="none"}));document.addEventListener("keydown",e=>{if(e.key==="Escape")document.querySelector(".overlay").classList.remove("open")});</script></html>'
(out / 'concept.html').write_text(html)
print(out / 'concept.html')
