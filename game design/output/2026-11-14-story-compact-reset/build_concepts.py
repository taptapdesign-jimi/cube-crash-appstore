from pathlib import Path
from PIL import Image
import json, html
root=Path(__file__).resolve().parents[3]
out=Path(__file__).parent
used={}
def url(p): return (root/p).as_uri()
def art(p,width=None,cls=''):
 f=root/p
 # Crop only transparent canvas through CSS; source bytes are never changed.
 im=Image.open(f).convert('RGBA'); bbox=im.getchannel('A').point(lambda a:255 if a>12 else 0).getbbox() or (0,0,*im.size)
 x,y,r,b=bbox;bw=r-x;bh=b-y;w,h=im.size
 used[p]={'size':im.size,'visibleBounds':bbox}
 return f'<div class="art {cls}" style="aspect-ratio:{bw}/{bh};'+(f'width:{width}px;' if width else '')+f'"><img alt="Jimi and Nala" src="{url(p)}" style="width:{w/bw*100}%;left:{-x/bw*100}%;top:{-y/bh*100}%"></div>'
def title(t):return '<h1>'+t+'</h1>'
def p(t):return '<p>'+t+'</p>'
def fact(t='Star came first.<br>Then I got a little carried away.'):
 return '<div class="fact"><img src="'+url('assets/ui/creator-story/star-inline-v1.png')+'" alt="Star"><p>'+t+'</p></div>'
close='<button class="close" aria-label="Close"><img src="'+url('assets/close-icon@3x.png')+'" alt=""></button>'
sign='<div class="signature"><b>Tap Tap Design</b><span>Made with love in Croatia</span></div>'
a='assets/tutorial/'
g='game design/output/'
css='''
@font-face{font-family:Baloo;src:url(FONTMED);font-weight:500}@font-face{font-family:Baloo;src:url(FONTBOLD);font-weight:700}@font-face{font-family:Baloo;src:url(FONTEXTRA);font-weight:800}
*{box-sizing:border-box}html,body{margin:0;width:390px;height:844px;overflow:hidden}body{font-family:Baloo;font-weight:500;color:#CF9373;background:#f8ecdf;font-size:18px;line-height:23.4px}.screen{position:absolute;inset:0;background:url(SCREEN) center/100% 100% no-repeat}.veil{position:absolute;inset:0;background:rgba(230,199,177,.57)}.stage{position:absolute;inset:95px 0 25px;display:flex;align-items:center;justify-content:center}.unit{width:338px;position:relative}.paper{position:relative;border-radius:26px;background:#fffaf4 url(PAPER) center/100% 100% no-repeat;box-shadow:0 14px 23px #995b3829}.pad{padding:26px 25px}.close{position:absolute;right:-7px;top:-9px;z-index:5;width:38px;height:38px;border:0;border-radius:12px;background:#fffaf1 url(PAPER) center/100% 100%;box-shadow:0 4px 7px #965d3822;padding:10px}.close img{width:100%;height:100%;object-fit:contain;opacity:.8}h1,h2,p{margin:0}h1{font-size:32px;line-height:35px;font-weight:800;margin-bottom:18px;text-align:center;color:#CF9373}h1 em{font-style:normal;color:#e77449}h2{font-size:21px;line-height:24px;font-weight:800;margin-bottom:5px}p+p{margin-top:16px}.center{text-align:center}.art{position:relative;overflow:hidden;flex:none;margin-left:auto;margin-right:auto}.art img{position:absolute;height:auto;max-width:none}.fact{display:flex;align-items:center;justify-content:center;gap:10px;margin:18px 0 0}.fact>img{width:23px;height:23px;object-fit:contain;flex:none}.fact p{font-size:17px;line-height:21px;margin:0}.signature{font-size:13px;line-height:17px;text-align:center;margin-top:20px}.signature b{display:block;font-weight:700;font-size:16px;line-height:21px}.signature span{display:block}.footnote{margin-top:13px;text-align:center}.footnote .paper{border-radius:12px;padding:12px 16px;transform:rotate(1.5deg);box-shadow:0 5px 10px #995b3824}.footnote .fact{margin:0}.rule{height:1px;background:#cf937331;margin:21px 0}.small{font-size:15px;line-height:19.5px}.sub{font-size:18px;line-height:23.4px}.hero{margin:20px auto 0}.one .pad{padding-bottom:0}.one .hero{width:338px;margin-left:-25px;border-radius:0 0 26px 26px}.one .footnote .fact p{font-size:18px;line-height:23.4px}.two .peeker{width:260px;margin-bottom:-2px;z-index:2}.two h1{font-size:30px;line-height:33px}.two .pad{padding-top:27px}.two .signature{margin-top:15px}.three .paper{padding-bottom:25px}.three .lead{padding:26px 25px 0}.three .row{display:flex;align-items:center;gap:10px;margin:14px 20px 0}.three .row .art{width:108px;margin:0}.three .row .words{flex:1}.three .row p{font-size:17px;line-height:21px}.three .row.reverse{flex-direction:row-reverse;margin-top:22px}.three .fact{margin:24px 25px 0}.three .rule{margin:21px 25px 0}.four .pad{padding-bottom:23px}.four h1{font-size:29px;line-height:32px}.four .art{width:244px;margin:15px auto}.four .fact{margin-top:17px}.five .pad{padding:26px 20px}.five h1{margin-bottom:23px}.five .chapter{display:flex;align-items:center;gap:15px;margin-top:22px}.five .chapter .art{width:112px;margin:0}.five .chapter .words{flex:1}.five .chapter p{font-size:17px;line-height:21px}.five h2{font-size:19px;line-height:22px}.five .fact{margin-top:23px;padding-top:18px;border-top:1px solid #cf93732c}.six h1{font-size:31px;line-height:34px}.six .art{width:286px;margin:0 auto 18px}.six .kicker{font-size:21px;line-height:25px;font-weight:700;margin-bottom:10px}.six .closing{font-size:19px;line-height:24px;font-weight:700;margin-top:18px;color:#e77449}
'''
for token,path in [('FONTMED','assets/fonts/Baloo2-Medium.ttf'),('FONTBOLD','assets/fonts/Baloo2-Bold.ttf'),('FONTEXTRA','assets/fonts/Baloo2-ExtraBold.ttf'),('SCREEN',g+'2026-11-14-settings-live-three/settings-source.png'),('PAPER','assets/modals/paper.png')]:css=css.replace(token,url(path))
css += '.screen::after{content:"";position:absolute;inset:640px 0 0;background:linear-gradient(#faf0e4,#fff4e6)}'
concepts=[]
def add(i,name,kind,body,note):
 text='<!doctype html><html><meta charset="utf-8"><title>'+name+'</title><style>'+css+'</style><div class="screen"></div><div class="veil"></div><main class="stage"><div class="unit '+kind+'">'+body+'</div></main></html>'
 file=out/f'{i:02d}-{name}.html';file.write_text(text)
 concepts.append({'id':i,'name':name,'file':file.name,'note':note})
css+='''
.stage{inset:60px 0 30px}.unit{width:326px}.pad{padding:25px 24px 0}.paper{border-radius:24px;background:#fffaf4 url(PAPERFILE) center/100% 100% no-repeat;box-shadow:0 12px 22px #995b3829;overflow:visible}h1{font-size:30px;line-height:34px;margin-bottom:20px}.numbers{display:flex;justify-content:center;gap:32px;margin-bottom:22px}.stat{text-align:center;width:117px}.number{font-weight:800;font-size:46px;line-height:48px;color:#e77449}.stat p{font-size:17px;line-height:21px;margin:4px 0 0}.stat .qual{font-size:14px;line-height:17px;margin:0}.intro{font-size:18px;line-height:23.4px;margin:0;text-align:center}.hero{width:206px;margin:20px auto 0}.closing{font-size:16px;line-height:21px;text-align:center;margin:15px 0 0;padding-bottom:23px}.close{right:-5px;top:-7px;width:36px;height:36px;padding:10px}.signature{font-size:13px;line-height:18px;margin-top:17px}.signature b{font-size:14px;line-height:18px}
'''.replace('PAPERFILE',url('assets/modals/paper.png'))
add(1,'compact-story-modal','compact','<article class="paper pad">'+close+title('The story')+'<div class="numbers"><section class="stat"><p class="qual">Nearly</p><div class="number">10</div><p>years since<br>the first idea</p></section><section class="stat"><p class="qual">Then</p><div class="number">1</div><p>year of<br>late nights</p></section></div><p class="intro">I’m Jimi. This is Nala.<br>I made the game.<br>She supervised the naps.</p>'+art(g+'jimbo-nala-four-more-poses-20261110/08-high-five.png',cls='hero')+'<p class="closing">Thanks for playing!</p></article>','Compact reset: plain paper modal, two numbers, one brief introduction and one small original illustration. No timeline, extra cards or footer.')
(out/'concepts.json').write_text(json.dumps({'scope':'Compact PNG concept only; no runtime change','font':'Original Baloo2 Medium and ExtraBold','concepts':concepts,'assets':used},indent=2))
