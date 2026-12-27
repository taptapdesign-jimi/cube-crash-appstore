from pathlib import Path
import base64, json

out=Path(__file__).resolve().parent
root=out.parents[2]
def data(path,mime='image/png'):
    return f'data:{mime};base64,'+base64.b64encode((root/path).read_bytes()).decode()
a={
 'font':data('assets/fonts/Baloo2-Medium.ttf','font/ttf'),
 'bold':data('assets/fonts/Baloo2-ExtraBold.ttf','font/ttf'),
 'source':data(out.relative_to(root)/'settings-source.png'),
 'paper':data('assets/modals/paper.png'),
 'bg':data('assets/paper-bg.png'),
 'cta':data('assets/ui/native-end-run-cta-shallow-v4/primary/restart-240-4x.png'),
 'duo':data('game design/output/2026-11-13-trampoline-nala-match/jimi-nala-trampoline-matched.png'),
 'close':data('assets/close-icon@3x.png'),
}
paragraphs=[
 'Tap Tap Design is my one-person studio in Croatia.',
 'For a year and a half, Stack to Six filled my days and quite a few nights. I dreamed it up, designed it, built it and crafted every animation.',
 'A thousand games later, I still fall for “just one more round.” Apparently, that applies to making games, too.',
 'Nala is my dog and constant sidekick. I made the game. She made sure I never worked alone.',
]
def paper(w,h,classes=''):
    # NativeModalPaperView.fitTexture: same opaque inset and UNIFORM cover.
    scale=max(w/318,h/457)
    return f'<div class="paper {classes}"><img src="{a["paper"]}" style="width:{390*scale}px;height:{525*scale}px;left:{(w-390*scale)/2}px;top:{-40*scale}px" alt=""></div>'
def duo(cls=''):
    return f'<div class="duo {cls}"><img src="{a["duo"]}" alt="Jimi and Nala jumping together"></div>'
def cta(label):return f'<button class="cta">{label}</button>'
def legal():return '<div class="studio">Tap Tap Design · Croatia</div><div class="legal">Version 1.0 <i>·</i> <span>Privacy Policy</span></div>'
def background():return f'<div class="nativebg"><img src="{a["bg"]}" alt=""><div></div></div>'
def footer(v):
    if v==1:
        content=paper(326,182)+'<div class="invitecopy"><h2>Behind<br>the game</h2><p>I’m Jimi, the creator.<br>Nala’s my sidekick.</p>'+cta('Meet us')+'</div>'
    elif v==2:
        content=paper(326,182)+'<div class="invitecopy"><h2>Made by Jimi.<br>With Nala.</h2><p>One creator.<br>One loyal sidekick.</p>'+cta('Our story')+'</div>'
    else:
        content=paper(326,151)+'<div class="invitecopy"><h2>Thanks for playing.</h2><p>From Jimi, with Nala by his side.</p>'+cta('Meet us')+'</div>'
    return '<div class="footer">'+background()+'<div class="invitation">'+content+'</div>'+duo()+legal()+'</div>'
def modal(v):
    art=duo('modalduo')
    title='<h2>Hi, I’m Jimi.</h2>'
    copy='<div class="storycopy">'+''.join('<p>'+p+'</p>' for p in paragraphs)+'</div><div class="signature"><strong>Thanks for playing.</strong><br>Jimi &amp; Nala</div>'
    contents=(title+art if v==2 else art+title)+copy
    return '<article class="storymodal" role="dialog" aria-label="Hi, I’m Jimi."><div class="modalpaper"></div><button class="close" aria-label="Close story"><img src="'+a['close']+'" alt=""></button>'+contents+'</article>'
css='''
@font-face{font-family:Baloo;src:url(__font__);font-weight:500}@font-face{font-family:Baloo;src:url(__bold__);font-weight:800}
*{box-sizing:border-box}body{margin:0;background:#f3efea;color:#be7c59;font:500 16px Baloo}main{display:flex;gap:42px;padding:21px 40px 12px;width:950px}section{width:414px;flex:none}h1{font:800 19px Baloo;text-align:center;margin:0 0 11px;color:#95684e}.phone{width:414px;height:868px;border:12px solid #171615;border-radius:63px;background:#171615;box-shadow:0 2px 0 2px #787570;position:relative}.screen{position:relative;width:390px;height:844px;border-radius:49px;overflow:hidden;isolation:isolate}.reference{position:absolute;inset:0;width:390px;height:844px}.notch{position:absolute;z-index:30;width:164px;height:34px;left:113px;top:0;background:#171615;border-radius:0 0 25px 25px;pointer-events:none}.footer{position:absolute;top:555px;left:0;right:0;bottom:0;isolation:isolate}.nativebg{clip-path:inset(580px 0 0);position:absolute;top:-555px;left:0;width:390px;height:844px;z-index:-2;background:linear-gradient(#f3eee8,#fcecdf 60%);pointer-events:none}.nativebg img{position:absolute;width:622.18px;height:868px;left:-116.09px;top:0}.nativebg>div{position:absolute;inset:0;background:#f3eee866}.footer{overflow:hidden}.invitation{position:absolute;left:32px;top:34px;width:326px;height:182px;isolation:isolate}.paper{position:absolute;inset:0;overflow:hidden;border-radius:25px;z-index:-1;box-shadow:0 9px 14px #b9917738;background:#fff9f3}.paper img{position:absolute;max-width:none}.invitecopy{position:absolute;top:10px;left:17px;width:162px}.invitecopy h2{font:800 26px/27px Baloo;margin:0 0 7px;color:#be7c59}.invitecopy p{font:500 15px/19px Baloo;margin:0 0 7px;color:#cf9373}.cta{position:relative;width:144px;height:48px;background:transparent url(__cta__) center/100% 100% no-repeat;border:0;color:#fff6e1;font:800 23px Baloo;padding:0 2px 5px;cursor:pointer}.cta:active{transform:translateY(2px)}.cta:focus-visible,.close:focus-visible{outline:3px solid #be7c59;outline-offset:3px}.duo{position:absolute;overflow:hidden;pointer-events:none}.duo img{position:absolute;left:0;top:0;width:100%;height:auto}.footer>.duo{width:204px;height:164px;top:7px;left:166px;z-index:2}.studio{position:absolute;top:234px;width:100%;text-align:center;color:#b68b77;font-size:13px}.legal{position:absolute;top:259px;width:100%;text-align:center;color:#b68b77;font-size:12.5px}.legal i{font-style:normal;margin:0 12px}.legal span{color:#996754}.shade{position:absolute;inset:0;background:#513b2d70;z-index:15;display:flex;align-items:center;justify-content:center}.storymodal{position:relative;width:334px;border-radius:40px;padding:25px 26px 24px;text-align:center;color:#ad8675;isolation:isolate;box-shadow:0 13px 18px #734d3b45}.modalpaper{position:absolute;inset:0;overflow:hidden;border-radius:40px;z-index:-1;background:#fff9f3}.modalpaper img{position:absolute;max-width:none}.modalduo{position:relative!important;width:154px;height:123px;margin:0 auto 8px}.storymodal h2{font:800 32px/40px Baloo;color:#be7c59;margin:0 0 13px}.storycopy p{font:500 15.5px/20.15px Baloo;margin:0 0 12px}.signature{font:500 16px/22px Baloo;color:#be7c59;margin-top:3px}.signature strong{font-weight:800}.close{position:absolute;right:-7px;top:-9px;width:48px;height:48px;border:0;border-radius:16px;background:#fff9f3;box-shadow:0 3px 5px #a77c4c22;cursor:pointer}.close img{width:22px;height:22px;object-fit:contain;opacity:.8}.overlay{display:none}.overlay.open{display:flex}.caption{font-size:12px;color:#a58b77;text-align:center;margin:8px 0 0}.v2 .invitecopy{left:162px;width:155px;top:11px}.v2 .invitecopy h2{font-size:24px;line-height:26px}.v2 .invitecopy p{font-size:14.5px;line-height:19px}.v2 .footer>.duo{left:16px;top:5px;width:190px;height:153px}.v2 .modalduo{width:146px;height:117px;margin:0 auto 12px}.v2 .storymodal{padding-top:24px}.v3 .invitation{top:74px;height:151px}.v3 .invitecopy{left:10px;right:10px;width:auto;top:49px;text-align:center}.v3 .invitecopy h2{font-size:23px;line-height:28px;margin-bottom:1px}.v3 .invitecopy p{font-size:14px;line-height:18px;margin-bottom:4px}.v3 .cta{width:132px;height:44px;font-size:22px}.v3 .footer>.duo{left:119px;top:3px;width:152px;height:123px}.v3 .modalduo{width:165px;height:132px;margin:-53px auto 10px}.v3 .storymodal{padding-top:22px}.v3 .storymodal h2{margin-bottom:14px}
'''
for k in ['font','bold','cta']:css=css.replace('__'+k+'__',a[k])
names=['Behind the game','Made by Jimi. With Nala.','Thanks for playing.']
for v,name in enumerate(names,1):
    def phone(opened):
        return '<div class="phone"><div class="screen"><img class="reference" src="'+a['source']+'" alt="Actual Native Settings screenshot">'+footer(v)+'<div class="shade '+('' if opened else 'overlay')+'">'+modal(v)+'</div><div class="notch"></div></div></div>'
    html='<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>'+name+'</title><style>'+css+'</style><body class="v'+str(v)+'"><main><section><h1>'+str(v)+' · '+name+'</h1>'+phone(False)+'<p class="caption">Actual Settings capture + proposed creator card</p></section><section><h1>Opened story modal</h1>'+phone(True)+'<p class="caption">Original game paper, Baloo 2 and CTA artwork</p></section></main><script>function fitPaper(){document.querySelectorAll(".modalpaper").forEach(p=>{const w=p.offsetWidth,h=p.offsetHeight;if(!w||!h)return;const s=Math.max(w/318,h/457);p.innerHTML=`<img src="'+a['paper']+'" style="width:${390*s}px;height:${525*s}px;left:${(w-390*s)/2}px;top:${-40*s}px" alt="">`})}document.fonts.ready.then(fitPaper);document.querySelectorAll(".cta").forEach(b=>b.onclick=()=>{document.querySelector(".overlay").classList.add("open");fitPaper()});document.querySelectorAll(".close").forEach(b=>b.onclick=()=>{const s=b.closest(".shade");if(s.classList.contains("overlay"))s.classList.remove("open");else s.style.display="none"});document.addEventListener("keydown",e=>{if(e.key==="Escape")document.querySelector(".overlay").classList.remove("open")});</script></body></html>'
    (out/f'concept-{v}.html').write_text(html)
(out/'provenance.json').write_text(json.dumps({'source':'settings-source.png, simctl capture of retained Native QA iPhone 13 on 2026-11-14','scope':'Three design prototypes, no Native code/build/install changes. Upper Settings cards are the untouched actual capture. Current DEV gear remains in screenshot.','fonts':['Baloo2-Medium.ttf','Baloo2-ExtraBold.ttf'],'paper':'assets/modals/paper.png with NativeModalPaperView uniform opaque-inset cover recipe','cta':'assets/ui/native-end-run-cta-shallow-v4/primary/restart-240-4x.png','copy':paragraphs},ensure_ascii=False,indent=2))
print('Created 3 self-contained HTML concepts from the live Native screenshot.')
