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
.stage{inset:62px 0 30px}.unit{width:326px}.paper{border-radius:24px;background:#fffaf4 url(PAPERFILE) center/100% 100% no-repeat;box-shadow:0 12px 22px #995b3829}.pad{padding:27px 28px 0}h1{font-size:29px;line-height:33px;text-align:left;margin:0 0 20px}h1 em{color:#e77449}.note{font-size:18px;line-height:23.4px;text-align:left}.note+p{margin-top:17px}.signoff{font-size:18px;line-height:23.4px;font-weight:700;text-align:left;margin-top:19px}.signoff span{display:block;font-size:15px;line-height:20px;font-weight:500;margin-top:3px}.hero{width:326px;margin:22px 0 0 -28px;border-radius:0 0 24px 24px;overflow:hidden}.close{width:36px;height:36px;right:-5px;top:-7px;padding:10px}.credit{font-size:13px;line-height:18px;text-align:center;margin-top:16px;color:#CF9373}.credit strong{font-weight:700}.small-heart{color:#e77449}.paper .hero img{filter:none}
'''.replace('PAPERFILE',url('assets/modals/paper.png'))
css += '.pad{padding:26px 27px 25px}.hello{display:flex;align-items:center;gap:12px;margin-bottom:23px}.hello h1{flex:1;margin:0;font-size:31px;line-height:33px}.hello .art{width:137px;margin:0}.signoff{margin-top:22px}.credit{margin-top:16px}'
add(1,'a-note-from-jimi','personal','<article class="paper pad">'+close+'<div class="hello">'+title('Hi, I’m<br><em>Jimi.</em>')+art(g+'2026-11-13-goofy-nala/jimi-nala-goofy.png')+'</div><p class="note">I made Stack to Six.<br>Nala kept me company.<br>And kept the naps on schedule.</p><p class="note">Here’s to little breaks<br>and “just one more round.”</p><div class="signoff">Thanks for playing.<span>Jimi & Nala</span></div></article><p class="credit"><strong>Tap Tap Design</strong> · Made in Croatia</p>','A short personal hello with a small original goofy portrait alongside the title. No numbers, timeline, fact blocks or large bottom illustration.')
(out/'concepts.json').write_text(json.dumps({'scope':'One new PNG concept only; no runtime change','font':'Original Baloo2 Medium, Bold, ExtraBold','bodyColor':'#CF9373','accent':'#E77449','concepts':concepts,'assets':used},indent=2))
