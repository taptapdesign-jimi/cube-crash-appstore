## 2026-12-30 · Journey board scenery depth

Across all Native Forest, Beach and Area 55 levels, on iPhone and iPad, original
bottom scenery sits in front of the board's live dice, locked cells and empty
placeholders. Preserve the artwork silhouette and its transparent pixels.
The footer passes touches through to the existing board renderer. Fishy's
live UIKit die artwork shares the board plane. Scenery placement, entry,
exit and shake retain their existing owners and timings.

Backpack/Box exit onset follow-up(user2026-11-08): mini-title/count initial
upward bounce starts100ms after other exiting content. Both captions share
this exit delay;retain accepted enter+100ms and title/count entry gap. Same
finite route clock owns the leading hold and full exit completion;no timer.
Small lift/neutral layout/top navigation pending-review boundary unchanged.

Backpack/Box small initial lift(user2026-11-08): with the proven caption
layout fix retained,mini titles/counts now need a small upward anticipation
before downward exit. Existing backIn1.8 replaces monotone powerIn2 for this
caption exit only;duration/endpose/enter+100ms unchanged. Resulting lift stays
under4pt and peak scale under1.05. Top navigation remains unchanged pending
user visual approval of this mini-caption preview;then apply same accepted
bounce there only after that confirmation. No recurrence of frame-under-transform.

Stage return speed/onset update(user2026-11-08): Close shake onset is15percent
later relative to previous90percent:flight*0.90*1.15=103.5percent(~549.184ms).
Both Close and Play return shake playback is30percent faster:650/1.30=500ms.
Retain all spatial offsets/amplitudes/keyTimes and opening shake unchanged.
Play still starts on actual landing;existing finite retirement/no-replay rules.

Backpack/Box caption layout correction(user video title.mp4,2026-11-08):
section layout must never assign UILabel.frame under active route model scale/
translation. Use neutral bounds and layer.position derived from layout rect and
current anchor,with implicit actions disabled. Keep actual text-centered pivot,
existing target rectangles and current enter/exit curves. Regression must force
section relayout after exit installs its terminal model transform and verify
bounds/position,not only CA keyframe values. This fixes immediate up/outward jump.

Stage shake stronger/narrower(user2026-11-08): both existing shakes use
strength*1.40 and horizontal offsets*0.60;opening base6.6 and return base3.96.
Retain opening60percent/700ms and Close return90percent/650ms. Play return uses
identical return recipe,admitted by actual flight completion after source-card
restoration;no guessed timer. Preserve its finite tail through gameplay World
exit;ordinary navigation,background,park and cleanup retire it. ReducedMotion
skips. This supersedes older Stage amplitudes and no-Play-shake restriction.

Backpack/Box no-bounce exit correction(user2026-11-08): independent review
found no duplicate owner;reversed navigation enter itself adds unwanted initial
rise/enlargement. Latest explicit no-bounce requirement supersedes that recipe
for section captions only. Exit uses existing powerIn2,scale1->0.65,Y0->+30,
opacity1->0,shared elementDuration;all samples monotonic. Keep accepted HUD
enter+100ms,title/count gap,top navigation/cells and ReducedMotion unchanged.

Journey Stage shake update(user2026-11-08): opening amplitude is halved
13.2->6.6pt; retain60percent onset and700ms duration. Interactive Close back
to Unit adds a gentler mirrored3.96pt shake at90percent of the actual return
flight,650ms with keyTimes0/0.16/0.32/0.50/0.70/1. Same finite additive World
scroll/header owner;no timer,layout mutation or gameplay-launch shake.
Background,route exit,park,cleanup and opening another card retire it;
foreground doesnot replay. ReducedMotion skips both. Supersedes older Stage
strength rules;New Card Unlocked remains unchanged.

Backpack/Box captions latest correction(user2026-11-08): exit must be
identical to upper navigation title:reuse navigationCaption(entering:false)
with its sampled reversed curve,20percent overshoot amplification,downward30pt
translation,scale to0.65,opacity0 and shared1.56 speed. No fade-only exception.
Keep accepted HUD enter plus100ms and text-centered pivots;exit captions together.

Backpack/Box captions follow-up(user2026-11-08): accepted upward HUD enter
starts100ms later globally;retain title/count83.333ms gap. Exit only fades
captions in place together using existing reduced navigation fade duration;
no reverse bounce,scale or translation. Supersedes reverse exit below.

Backpack/Box section captions (user2026-11-08): Forest, Area55, Beach and
section counts reuse the HUD spring at shared navigation speed: opacity0,
30pt below final UIKit position, gentle upward backOut1.8 arrival, reversed
backIn1.8 exit. Title precedes count by shared83.333ms stagger. Pivot each
caption around its actual text center, not the empty label width; no lateral
text-center travel or section-parent scaling. Keep cell/header recipes,
geometry, route cancellation/pause/ReducedMotion and original assets unchanged.

Journey Stage shake strength/speed override(user2026-11-08):retain60percent
flip onset;reduce Stage contact offsets40percent(strength13.2) and playback
speed40percent(duration700ms rather than420ms). Shared path/keyTimes stay;
New Card Unlocked itself remains22/420ms. Existing lifecycle/no-replay rules stay.

Journey Stage latest shake onset override(user2026-11-08):60percent of the
initial info flip/flight(~318.367ms into530.612ms),superseding75percent.
Same shared New Card Unlocked strength22/duration420ms and lifecycle rules.

Journey Stage latest shake onset override(user2026-11-08):75percent of the
initial info flip/flight(~397.959ms into530.612ms),superseding20percent.
Same shared New Card Unlocked strength22/duration420ms and lifecycle rules.

Journey Stage shake onset override(user2026-11-08): start the same shared
New Card Unlocked shake at20percent of initial info flip/flight duration
(~106.122ms into530.612ms opening),instead of waiting for full placement.
Existing finite background CA tracks own leading delay;no new timer/callback.
Keep strength22,duration420ms,ReducedMotion skip and retirement/no replay rules.

Journey Stage first-opening contact(user2026-11-08): when the existing card
flight reaches full placement, apply the exact shared New Card Unlocked SVG
screen-shake recipe(strength22,duration420ms) to World scroll/header together.
NativeRewardMotion owns offsets/times for both routes;the reward appearance
remains unchanged. Keep card independent;no manual-flip/history-return replay,
newtimer,audio or layout mutation. Existing flight completion admits it;
inactive/close/history/park/disposal retires it,foreground doesnot replay.
ReducedMotion skips. Supersedes the earlier proposed slower single recoil.

Journey history whole-card return correction(user2026-11-08): High Score/
Best Combo Close restores original gentle shared modal enter on the retained
card shells. Inner title/dividers/CTA stay settled and silent;existing stars
resume idle phase. Manual face-flip quiet return remains. Existing compositor
completion owns input admission and pause/disposal;no extra timer or resource.

Journey CTA-before-title override(user2026-11-08): initial CTA/boing starts
100ms before visible Stage title onset(max0,titleDelay-0.100s),superseding
divider70percent dependence. Divider Stage-midpoint timing,initial stars and
quiet manual/history returns stay. Existing late face-readiness safety remains.

Journey final info-return override(user2026-11-08): initial CTA/boing starts
at70percent of divider motion(divider onset+0.70duration),superseding completion
wait. High Score/Combo return restores the retained card statically,without
modal flip,bounce,title/divider/CTA enter or cue. Both manual and history info
returns resume only existing star idle/swap phase;non-star info idles stay quiet
through foreground resume. Keep initial four-reference reveal and history exit.

Journey manual face-flip override(user2026-11-08): info contents enter only
on first opening. Manual flip to art/back settles and retires any remaining
outer star-slot/title/divider/CTA reveal and pending CTA cue;on return everything
is already in place. Preserve and resume exact existing inner star idle/swap
clock,no repeated enter or boing. Initial CTA-after-divider sequence stays.

Journey info CTA dependency(user2026-11-08): supersedes earlier150ms CTA
advance. CTA/boing starts exactly after divider entry settles:divider onset plus
its existing motion duration(0.34s normal/0.12s ReducedMotion). Both share the
paused compositor clock;no independent guessed offset or new timer. Divider
onset remains50percent of visible Stage motion;other tracks/exit stay.

Journey info numeric follow-up(user2026-11-08): CTA/boing begins150ms earlier
than fourth-reference beat(max0,1.40flipduration-0.150s). Dividers begin halfway
through the visible Stage centre-scale/fade:Stage onset+0.5titleMotionDuration,
not halfway through its leading delay. Other reference tracks/exit stay.

Journey info-card four-reference sequence(user2026-11-08): supersedes shared
90percent Stage/CTA onset. On the existing opening/return-to-info flip clock,
start gray/earned star slots from above with downward bounce and55ms stagger,
then divider pair(left from left/right from right,opacity+bounce),then Stage NN
scale+fade from its own centre with Home enter ease and zero travel,then CTA
with its original boing. Chosen relative beats are0.58/0.78/0.98/1.40 of the
existing flip duration;stats,flight,earned-gray/gold swap,idle,art and saves stay.
Use finite inherited CA tracks only;pause/close/history/dispose own retirement.

Journey info-face caption/CTA onset(user2026-11-08): start Stage title and
Play/Continue bounce at90percent of the initial modal opening and manual flip
toward info. Keep both hidden until that local CA boundary;existing CTA entry
marker emits its original boing once at the same reveal. Keep stats/stars,flip/
flight,input,exit,history return and Backpack/Box section-caption route timing.
Reuse paused compositor tracks and pending-face readiness;no new timer/voice.

Restart / Arcade Exit New Game override(user2026-11-08): complete the actual
old board/ghost/footer exit before successor construction. Resource preparation
may overlap that exit, but fast HUD completion no longer admits replacement.
Keep only X, Backpack and divider fixed through the existing successor first-two-
paint handoff. Incoming Restart divider is visible from its first paint without
the former3pt wobble; its ribbon/score/combo and board enter through their
existing ordered owners. The incoming Source wave must not age invisibly under
old-host coverage: retain its existing dormant entry/input state until that cover
is removed, then admit its actual wave once after the existing Source root
updates its epoch. A finite receipt retires before creating entry and its child
callbacks; suspension/exit/disposal cancel it and global pause defers it. This
prevents an awake ticker from assigning stale birth time. No fixed wait/new timer/renderer,
asset or gameplay rule. Automatic Arcade next-round keeps its separate full-HUD
retention policy; ordinary entry spring and other restart origins remain owned
by their existing contracts. Supersedes historical fast-chrome admission below.

Shared upper navigation background standard(user2026-11-06): all upper headers use the same existing Journey fade/scale profile in both directions, including Backpack/Box opening, Close, World Back, Settings and Arcade. Incoming settled1.025 scale pulses12percent with zero vertical travel and fades0->1 over120ms at the first title epoch. Outgoing reverse backOut1.7 leaves downward10.08pt(30percent less than prior14.4pt) and fades1->0 over0.56/1.56s halfway BETWEEN first and second exit beats at0.5*0.13/1.56=41.667ms,left0/right83.333ms;title remains166.667ms. Preparation bridge stays clear; finite outgoing continuation keeps the real remaining track. Existing title handoff gap, content/input/readiness,66pt geometry,scroll opacity,Reduced Motion,pause/cancel/dispose and Home bottom navigation remain. Supersedes route-specific continuous/no-fade exceptions below. No new clock/resources.

Paper-modal Close bounce(user2026-11-06): holder and X reveal together at333.333ms of650ms paper entry,395.833ms cartoon scale0->1 with32percent wide squash,16percent tall rebound and7percent settling bounce,22pt rise from below and208.333ms fade-in. Preserve counter-tilt,52pt touch bounds and parent entry/idle/drag/exit. One captured epoch aligns paper and Close;paper end is exactly80percent Close progress with79.167ms settling tail. Close track sits outside paper completion transaction,so admission timing remains unchanged;existing ancestor pause/disposal owns it. Reduced Motion skips. Applies to ordinary shared paper sheets,including collection/detail and Privacy;Journey Stage info/table remains unchanged.

Home lower navigation exit placement(user2026-11-06): only the shared paper/divider shell starts at the upper header backgroundExitDelay (250ms rather than300ms). Paper and divider remain one retained surface/clock. Home icon/die order,1.3playback,curves,durations,entry,geometry and ReducedMotion remain unchanged. This is an onset-only exception to the Home bottom independent timing below.

Navigation title handoff gap(user2026-11-06): identical1.56 playback alone didnot equalize visual rhythm. All top->top routes now schedule incoming header noearlierthan actual outgoing header exit epoch+670.8ms (Forest mainexit reference234+436.8ms). At current curves this leaves209.262ms minimum between outgoingtitle end525.641ms and incomingtitle start734.903ms. Shorter Backpack content still reveals at400ms;incoming navigation waits on its existing CA group clock,not a timer/content gate. Late resource readiness mayextend butnever shorten gap. Pending global deadline shifts by background pause and installed World headers pause/resume same compositorclock;next route/dispose retire state. Shared speed/bounce/geometry,background continuity and ReducedMotion policy retained. Supersedes unconditional add-time onset only for incoming top->top handoffs.

Top navigation unified speed(user2026-11-06): Journey reference top-navigation motion is20percent faster than prior1.3,now shared1.56. Every actual upper header (Journey/Arcade Hub,Forest/Beach/Area55 Units,Backpack/Box,Settings;forward/Back/Close) uses the same add-time onset and direction-specific title/icon/background rhythm. Removes World header-only80ms lead;screen content/readiness remain unchanged. Enter element358.974ms,title lead64.103ms,element stagger83.333ms,total589.744ms;exit total608.974ms with existing reversed order. ReducedMotion top entry166.667ms/exit133.333ms use stable monotone fade,no bounce. Populated explicit painted-layer copy preserves original finite exit tail across early content hide;same clock/pause/retire owner as before. Full-vs-continuous background appearance,20percent internal incoming pulse,locked66pt geometry/divider and original assets retained. Home bottom navigation retains prior1.3 timing. This supersedes prior top-navigation1.3 speed and route-specific top lead/fallback timing.

Backpack navigation continuity correction(user2026-11-06): static readiness bridge explicitly copies painted geometry and original image/shape/mask references; CALayer(layer:) alone produced empty0x0 copies. Existing incoming20percent pulse and real content/readiness handoff unchanged. Visible Backpack/Box Close may interrupt entry through existing route cancellation/painted-pose exit; collection input remains gated until real content completion. No added delay/clock or geometry change.

Internal navigation background bounce(user2026-11-06):Hub<->World and Backpack
entry/return retain their existing continuous background profile and timing,but
replace near-static0.004pulse with20percent growth relative to captured settled
scale(1.025->1.23->1.025 on ordinary entry). Incoming-only symmetric sin-squared pulse;outgoing background stays settled to
avoid a truncated pulse at content handoff. Zero translation,no broad fade;full
Home departure/entry remains unchanged. Existing
route compositor clock,ReducedMotion,pause/cancel and continuation own it;no new
route gate or timer. Divider horizontal10percent insets remain preserved.

Latest Settings Back exit(user2026-11-06): use actual Arcade/Hub0.18s contact-
free anticipation+0.336s collapse for non-header Settings content,retaining40ms
content stagger. Replaces abrupt0.34s single backIn,so Home follows naturally
completed content exit. No artificial wait/nav gate;navspeed1.3 retained. Entry/
ReducedMotion unchanged. Other screen-transition benchmark retained.

Navigation final shared background rest(user2026-11-06): full and soft profiles
both finish at scale1.025/y0. Soft pulse starts from same1.025 baseline,removing
full->soft as well as Backpack-return pose discontinuity;strength/speed unchanged.

Navigation clean handoff(user2026-11-06): Backpack Close cancellation and
incoming hide/prime/reveal are atomic disabled-actions transactions(including
async World entry). Soft backgrounds stay at identical settled1.015scale/y0
with tiny0.004scale pulse,no4pt reset. Play/Continue/interim gameplay exit always
retires bg immediately with full reverse/fade0.431s;no soft persistent bg there.
Actual destination readiness and original content-exit receipt remain parallel
join owners;no new wait/timer. Navigation speed1.3 and screen benchmark retained.

Latest background profiles(user2026-11-06): Home slider->Journey/Arcade full
24pt spring/drop+fade;Hub<->World and Backpack entry/return minimal4pt/no broad
fade. Backgrounds only small scaleUP1->1.025full/1.015soft,never below1,including
reverse exit. Model rests at zoomed endpoint to avoid snap. All content remains
1.3speed;seamless route waits retained. Soft background omitted from outgoing
continuation,matching accepted fast nav-bg handoff without hiding content tails.

Navigation completion parity(user2026-11-06): preserve30percent speed and all
screen waits. Outgoing content/nav lifetimes may differ;existing app host keeps
one finite painted-layer navigation tail when screen hides,without delaying next
screen. Shared layer contents/remaining tracks only,no raster/assets/timer or
copied delegates. Exact pause/resume and completion/replacement/dispose cleanup.
Header root model stays rest;World header epochs are layer-local. Hub->World bg
stays in place(no full exit/enter);World->Hub fast bg remains current reference.
The Journey pair excludes background from outgoing tail,retaining content only.

Latest navigation speed(user2026-11-06): all explicit navigation recipe enter/
exit durations AND offsets divide by1.3(30percent faster),including bg/title/
left/right. Same reversed curves,order,title+20percent overshoot. Screen admission
benchmark unchanged. Normal nav totals~708ms enter/~731ms exit.

Navigation explicit rhythm benchmark(user2026-11-06): screen wait/admission
unchanged from independent-route benchmark. Root carrier stays still;bg+divider
own-24pt spring drop0.56s. Title rises from y30 at100ms,then left230/right360ms;
title settling scale overshoot+20percent. Exit uses time-reversed entry samples:
left0/right130/title260/bg390ms. Background reverses drop/scale before opacity
falls. Same existing finite route clock,pause,cancel and ReducedMotion ownership.

Latest navigation route ownership(user2026-11-06): header visual entry/exit
is independent decorative continuation and NEVER part of screen admission gate.
Shared route owners install headers outside content completion transactions,
without screen holdUntil;World entry/exit use sibling header transactions.
Same constant header/content curves/stagger/decoration and cancellation/pause
ownership remain. Canonical content completion controls transition speed.

Latest navigation decoration exit(user2026-11-06): nav-bg and divider retain
original early fade(~200ms start/160ms duration),without delayed parent offset.
Independent title/left/right130ms sequence and shared-parent hold retained.
Decoration shares same finite group/clock and cancellation/background ownership.

Latest navigation exit correction(user2026-11-06): exit stagger now130ms,
matching enter. Hold header/decoration at first pose until title,left icon,right
icon all finish their independent bounce exits(+20ms),then run original parent
exit. Earlier end-aligned hold allowed common scale to obscure stagger. Same
route transaction/completion and interruption/ReducedMotion ownership retained.

Latest navigation rhythm(user2026-11-06): content starts40ms after route epoch
on entry/exit. Title then left Back/Close then right Backpack/Crate use130ms
entry and85ms exit gaps. Existing Hub spring curves/durations retained;parent
exit tail derives same shared constants so all three finish visibly.

Latest top navigation icon tilt(user2026-11-06): orient toward inner arc next
to each icon toward title,not terminal screen corner. Sample tangent half icon
width inward from centre,with1.8visual emphasis. Header/title/Home curve and
existing position/hit bounds/motion stay.

Latest modal paper corners(user2026-11-06): final on-screen40pt on phone/tablet,
local40/1.4 under tablet projection. Supersedes32pt;Settings remains22/24pt.

Latest curve and modal corners(user2026-11-06): additional20percent navigation/
Home arch depth11.76->14.112pt(shared49*0.288). Navigation title glyph baselines/
rotations and icon offsets/tangents follow same curve. Header66pt row retained.
Paper modal surfaces/inner history strips now final32pt corners on both devices,
compensating tablet1.4projection. Settings cards retain22phone/24tablet;modal
bottoms stay flat. Existing motion/Close shapes remain.

Latest navigation arch(user2026-11-06): user explicitly requests20percent
stronger Home divider plus top navigation divider/background arch. Shared depth
49*0.20->49*0.24(9.8->11.76pt);all surfaces and tangents share same owner.
Locked66pt row/safe-area/tablet rules retained. Modal paper bottoms remain flat.

Latest paper-modal geometry(user2026-11-06): lower paper edge is straight,
shared bottomArchDepth0 supersedes prior30percent-deeper arch. Device-specific
rounded corners and shared mask/shadow ownership retained. Inner score-history
paper cards capture distinct random rests within±1degree;existing finite scale
entry/exit and parent modal clocks unchanged. Navigation arch remains locked.

Latest gentle navigation(user2026-11-06): shared actual Journey Hub recipes
replace rapid nav poses:0.56s backOut1.8 scale0.65->1 with90ms stagger;exit0.18s
anticipation+0.336s backIn1.7 collapse with45ms stagger. Header exit holds long
enough for child tail;start immediately with bar and-24pt parent spring retained.
Per-device modal paper corners match Settings final radius22ptphone/24pttablet,
compensating existing1.4projection. Arch,content and locked66pt nav stay.

Navigation latest enter(user2026-11-06): title/left/right content sequence starts
with actual bar entry,no percentage wait. Whole shared bar enters from-24pt with
backOut1.7 spring settling to its unchanged rest;background,divider,title/icons
inherit that parent motion. Existing scale/fade retained,actual duration excludes
route hold,ReducedMotion skips drop. Locked66pt layout remains unchanged.

Modal paper bottom arch(user2026-11-06): shared modal depth is1.3times prior
navigation-reference depth,scaled to paper width,with same centre and safety cap.
Navigation divider geometry remains locked and unchanged. Original Journey stone
rolled outline remains authored;shared paper mask and explicit shadows agree.

Navigation latest motion(user2026-11-06): another50percent faster arrival uses
full time scale1/1.95,actual header milestone35.897percent and51/103ms icon gaps.
Explicit entry scale0->1.16->0.95->1.035->1;fast147ms reveal/fade plus100ms visible
settle makes final scale-down readable. Exit title,left,right from painted pose
through1.10anticipation to0,with fade,147ms per element. Finite held exit samples
retire on route cancellation/reentry;model layout and locked header remain.

Navigation latest arrival(user2026-11-06): user reports late elements and
requests another30percent faster appearance. Divide complete content timing by
1.3,including header milestone(70/1.3percent),left/right gaps(100/200ms divided
by1.3) and existing bounce/fade duration. Keep order,curve,geometry and clocks.

Navigation latest timing(user2026-11-06): each whole-element bounce/fade is
50percent faster,duration0.43/1.5seconds. Title first,left X/back at+100ms,right
icon at+200ms. Keep start at70percent of background/divider entry and same curve.

Home latest correction(user2026-11-06): remove CTA-button parallax/lag entirely.
Only illustration parallax remains;CTA follows ordinary slider and retains its
original idle/contact. This supersedes paired illustration/CTA depth below.

Home swipe depth(user2026-11-06): illustration and CTA use small opposite local
parallax offsets during finger travel and distinct finite release settling,
meeting at selected centre. Existing Home slider/cloud/route/input owners remain;
use painted position/velocity on regrab,no extra frame clock.

Navigation entry latest user2026-11-06: whole title bounce/fade starts at70percent
of parent navigation background/divider entry;explicit clarification of700typo.
Left icon follows55ms later,right110ms later. All use0->100percent opacity plus
existing0.43s backOut1.7 scale from zero,sharing paused parent clock. No per-letter
animation. Existing locked navigation height,curvature and geometry remain.

Latest navigation entry(user2026-11-06): remove PRESENTS per-letter animation.
Whole title bounces from zero,then left X/back at55ms,then right Backpack/Box at
110ms,using shared backOut1.7/0.43s enter. Static glyph curvature and locked header
geometry remain;finite route-owned tracks,ReducedMotion/cancellation unchanged.
This supersedes all earlier per-letter speed/bounce rules below.

Latest navigation title speed(user2026-11-06): another50percent over1.8x
sets2.7x original PRESENTS rate. Letter duration0.74/2.7 and stagger0.12/2.7;
keep the same pose curve,arc,layout,lifecycle and intro PRESENTS timing.

Latest navigation speed override(user2026-11-06): another50percent faster
than prior1.2x means1.8x original PRESENTS rate;divide both letter duration
and stagger by1.8. Intro PRESENTS timing stays.

Latest Close right-rim join override(user2026-11-06): rounded right contour
uses continuously tapered thickness and static opacity fade at both ends.
No rectangular clipping or hard end caps;lower end melts into stone at join,
upper highlight narrows/fades. Reference3palette,texture and right-only depth stay.

Native navigation letter-entry override(user2026-11-06): all shared arched
navigation titles use PRESENTS-style per-glyph entry at1.2x speed. Shared header
entry group starts finite child tracks on its existing paused clock;exit or
interruption cancels while ordinary header completion preserves the letter tail.
Static CoreText glyph positions,tangents,font/ink and locked66pt header geometry
remain. ReducedMotion settles immediately;no recurring clock/audio owner.

Native info Close right-rim-only override(user2026-11-06): rolled bevel and
material highlight appear only on the curved right edge for subtle3D depth.
No top/left/bottom border;this supersedes panel-contact clipping. Retain full
source stone texture,reference3cream/beige palette,union shadow and bounce.

Native Close join glow override(user2026-11-06): omit bright bevel/highlight
on left-side contact band and wherever holder overlaps actual transformed panel
outline plus2pt join margin,including lower-right meeting point. Preserve source
texture,reference3palette,exposed outer right rim,union shadow and contact bounce.
This narrows the prior complete-ring styling only at the joined edges.

Native Close contact override(user2026-11-06): whole filled holder and X
play the existing finite0.4s cartoon contact together on touchDown. Stage stone
sibling follows the same contact;retain per-presentation model tilt through
all poses and final return. Release never replays an already-started contact.
Repeated taps replace one key;ReducedMotion skips,hidden/detach clear both.
No extra recurring clock or changed close/exit timing.

Native Stage Close palette override(user2026-11-06): supplied reference3
cream/peach/beige swatches supersede darker brown/ochre rim colours. Retain
full source texture and rolled rim geometry;use pale ivory highlight,peach
cream midtone and muted sandy beige depth. No geometry or motion change.

Native Stage Close slab-match override(user2026-11-06): user rejected the faded
smooth holder. Use full-opacity original upper-right slab texture at existing
physical scale,complete rolled ivory rim with inset light/material highlight and
warm brown depth around the whole Close,including its right edge. This supersedes
the prior texture fade and panel-subtracted rim. Keep opaque stone core,shared
union shadow and current placement/rotation/size;no original asset modification.

Native Stage Close material correction(user2026-11-06): opaque cream stone core
prevents world-colour bleed through its texture blend. Sample interior original
stone;use warm brown lower shading,continuous rounded rim minus the joined slab,
and one union silhouette for the panel/rotated-holder shadow. No open arc end-cap
patch at the neck. Existing layout,rotation,size,texture assets and motion remain.

Native Close refinement(user2026-11-06): existing holder/X rotation magnitude
is increased1percent together, preserving its direction.

Native Close inset override(user2026-11-06): every filled modal Close holder
and X move together6logical points left and down from the original position
(previous4pt plus latest2pt refinement).
Stage uses its existing card-relative device scale for the same inset.
Existing rotation,shape,hit size and motion owners remain.

Native modal rest-tilt override(user2026-11-06): default settled paper modals
always lean left/right by1.75...2.75degrees, sampled once per presentation with
no zero or near-zero draw. Existing Stage front/back tilts remain nonzero.
Filled Close holder and X rotate together8.5degrees opposite the paper lean;
Stage holder shares the X local rotation at3x opposite backTilt. Existing16pt
corners,centres,52pthitbounds,entrance/idle/drag/exit clocks remain. Transient
entry/exit/manual drag are not clamped; static rest pose is independent.

Native Close shape override(user2026-11-06): all filled circular Close containers
use soft dice-like rounded squares,16pt corner radius at52pt side. Stage stone
holder retains56pt/device-scaled footprint and same16/52corner proportion;
its exposed bevel follows the rounded perimeter against the live panel outline.
Original textures,X,positions,hitboxes,feedback and animation owners remain.
This supersedes historical circular silhouette requirements only.

Native Journey Stage/Unit individual-cloud override(user2026-11-05):only
Forest/Beach/Area55 screens on both devices use independent cloud drag profiles.
Reuse HomeCloudCurve and Home travel/settling profiles on each cloud position.y;
existing inner idle/Unit route transforms remain independent. Each visible leased
cloud retains its own gain/limit(48–80pt),144–302ms response lag and1.055–1.505s
release return. Same painted position AND velocity survive retarget/regrab;
release ends at zero velocity. Current80pt maximum and authored rear depth stay.
Late resources join current drag;modal/exit/background freeze or restore and
cleanup retire position tracks/curve receipts with weak view leases. No new
clock,callback,decoder,artwork,audio/haptic/save owner. Worlds Hub and Arcade
retain their current shared drag/per-entry strength behavior.

Latest Journey parallax choice(user2026-11-05): return Journey Hub/WorldUnit
clouds to maximum80pt,strength2/0.60response onbothdevices. Supersedes160pt trial.
Arcade per-entry60..80pt/strength1 and other motion/depth/lifecycle stay unchanged.

Latest Journey cloud parallax correction(user2026-11-05): use160pt rather than
80pt on Journey Hub and Forest/Beach/Area55,bothdevices. Strength4 gives160pt cap/
1.20initialresponse;Arcade strength1/random60..80 remains unchanged. Same bounded
local curve,rear-depth,280ms return and existing input/lifecycle ownership.

Native Journey cloud parallax double-strength(user2026-11-05): Journey Worlds
Hub and Forest/Beach/Area55 Unit screens on phone+iPad use80pt cap/60percent
initial response,exactly2x former40pt/30percent curve for the same drag. Arcade
retains its independent per-visit60..80pt cap/30percent response. Existing rear
depth,280ms return,painted regrab,weak leases,ReducedMotion and lifecycle remain.

Native Arcade selection cloud drag override(user2026-11-05):sample one
maximum displacement uniformly in60...80screen points per Arcade presentation,
on both devices. Retain that value through drags,relayout,modal/foreground resume.
Use existing resetIdlePose entry boundary;Journey Units/Worlds Hub retain40pt.
Same30percent gain,280ms return,cloud idle/routes and lifecycle owners.

Native selection cloud drag extension(user2026-11-05):same40screen-point
counter-drag helper now drives cloud images in Journey Worlds Hub and Arcade
selection on iPhone/iPad. Existing cloud route shells and inner idle transforms
remain independent. Admission requires settled active idle/scroll interaction;
modal/route/background freeze,reset restores,window-detach clears weak leases.
No added clock or new resources. Stage/Unit screens use the same40pt cap.

Native Journey World cloud drag override(user2026-11-05): iPhone and iPad
both admit visible local counter-finger displacement relative to each Unit:
30percent initial gain,40screen-point soft cap,existing gentle idle unchanged.
Release returns in280ms easeOut on position.y;regrab captures painted offset.
No unbounded scroll compensation. Forest cloud rear planes now apply on both
devices so moving clouds stay behind EVERY Unit/card/terrain. Existing resource,
route,background,modal,ReducedMotion and disposal owners retire the finite track.
Supersedes previous tablet-only1.5percent/2pt response.

Native iPad Unit layout override(user2026-11-04): Forest, Beach and Area55
use their own authored390pt phone Unit composition, uniformly scaled1.105
before the existing capped680pt canvas projection (current Forest Unit1 size).
Preserve the current first-row vertical anchor under the unchanged main hero;
scale complete Unit positions/parts about canvas centre195. No tablet row-gap,
column spread, pair compression or special Stage10 centring in this opt-in.
Cards, clouds, islands, stars, stumps, beams, hit frames and locked offsets share
this geometry. Phone defaults and all existing motion/lifecycle owners remain.

Tablet portrait canvas refinement (user 2026-12-29): above the A16's
820pt viewport width, project the 680pt World canvas by the viewport's width
ratio to A16. Keep the same centered canvas, scaled complete Units, resource
frames and input geometry. The shared navigation row and its divider still use
their own locked geometry.

Native Journey gameplay-exit continuity correction(user2026-11-04): regular
card Play retains current cloud/Unit waves through card contact,then uses the
same painted-pose-preserving World exit as interim Continue. Preserve active
ramp/loop phase before removing frozen modal waves;repeated preservation must
not delete an existing bridge. Nested cloud bridges continue captured local
translation velocity with gentle0.6s deceleration inside existing finite1s
bridge;directly animated main clouds consume that continuation exactlyonce in
their existing exit track. Completion/park/disposal retire bridges. No neutral
reset,no extra clock,no parent Unit/card duration or gameplay/input changes.

# Journey Animation Contract

This document defines what the user means by **enter animation**, **exit animation**, and **cjelina / Unit** when discussing the Journey screen. Treat these values and lifecycle rules as the project benchmark unless the user explicitly requests a different motion.

## VS Code Codex Handoff

Use this section as the compact handoff when continuing the project in VS Code Codex.

Project/context:

- Repo: `/Users/user/cube-crash`
- Current Journey branch: `feature/v700-journey-hub`
- Last named stable animation anchors: **v701** for world-screen Units, **v702** for Homepage-to-Journey-Worlds visible enter, **v706** for shared Journey navigation tap/exit behavior.
- The iOS app is **Stack to Six**, not Kockice Crash. Do not uninstall the app from the phone unless the user explicitly asks; reinstall over the existing app so the user does not need to trust the developer profile again.

Primary files:

- `src/modules/journey-boards-manager.ts` — Journey hub/world rendering, world-screen content, Forest/Beach/Area 55 Units, card modal flow, board-game return flow, Journey-specific nav.
- `src/collectibles-manager.ts` — Journey screen show/hide, Homepage handoff, Journey hub back flow, generic collectibles/detail integration.
- `src/ui/collectibles-animations.ts` — Journey viewport enter/exit animation, cleanup locks, Homepage transition coordination.
- `src/collectibles-screen.css` — Journey hub/world/nav/modal styles and positions.
- `src/modules/journey-v700-motion.ts` — shared motion profile for V700 Journey movement.
- `src/utils/nav-icon-bounce.ts` — shared cartoon tap bounce for every Journey X/back/nav icon. Reuse this; do not create duplicate tap-bounce helpers.

Build/install commands:

```bash
npm run type-check
npm run build
xcodebuild -project "/Users/user/Stack to Six/Stack to Six.xcodeproj" -scheme "Stack to Six" -configuration Debug -destination 'id=0F62B71E-0B04-53C3-906E-EC28F5D2390B' build
xcrun devicectl device install app --device 0F62B71E-0B04-53C3-906E-EC28F5D2390B "/Users/user/Library/Developer/Xcode/DerivedData/Stack_to_Six-ecsveioqnzuvvgcxshslsqgqdbhc/Build/Products/Debug-iphoneos/Stack to Six.app"
```

Validation rule: run `npm run type-check` for TypeScript changes and `npm run build` for CSS/runtime/bundle changes. Commit/push only when the user asks.

User vocabulary:

- **cjelina / Unit** means the complete visual group, not one DOM element. For board areas this means island, clouds behind it, stars, stump, card/number/badge, smoke/shards if active, and related decorative pieces.
- **enter animation** means fast cartoon bounce-in from hidden/smaller state with a tiny sequential offset. It must not be one instant all-at-once reveal, and it must not have long slow delays.
- **exit animation** means fast cartoon bounce-out/scale-in as one coordinated lifecycle. Navigation exits with the content, not after the content.
- **benchmark** means copy the timing/lifecycle behavior, not only approximate the CSS transform.

Do not regress these rules:

- No 1-frame flashes. Prime elements into hidden start state before making a screen visible.
- No opacity fade-out before card scale-in visually completes. The tapped card should read as scaling into itself; opacity can be finalized at the end for cleanup.
- No clouds in front of Journey worlds. World clouds belong behind the world and should follow the same active/inactive state as their world. Native iPad Hub uses a shared rear paint plane with three cloud carriers. Each carrier receives exactly its World route track and pivot from the existing finite route owner,including cancellation/background/return. iPhone retains its existing Unit hierarchy. Tablet horizontal cloud travel is1.4x with unchanged periods;all16clouds share existing idle lifecycle admission/pause/retirement.
- No drag-to-open bug. Vertical dragging over a Journey world must scroll/overshoot, not open the world.
- Preserve springy drag/overshoot on Journey Worlds and Forest/Beach/Area 55 world screens.
- Preserve scroll interactivity after returning from card modal or board game.
- Journey card-modal Play, Continue, X/Close, backdrop, Escape and a committed
  vertical drag (up or down) from the white stats/CTA face own a visible return flip before the
  Unit landing. A stats/back-facing card keeps the canonical half-turn; other
  artwork/front exits keep their full turn so they land on artwork. The flip
  flight remains marked as an active physical flip for WebKit face painting.
  A committed vertical drag (up or down) from the artwork/front face is the explicit exception:
  it travels to the same live Unit with its illustration facing forward for
  the whole flight, with no flip or `cardflip` image. At return-flight start it
  plays the existing single manual `flip soft.wav` whoosh, then uses the
  established landing and cleanup owners.
- Every Native Journey gameplay return to its World — Clean Board, Fail, and deliberate Exit Stage — runs the existing automatic return flip on the exact Unit that was played, once per accepted return. Ordinary World/Backpack navigation does not replay it. Existing Reduced Motion policy remains.
- Automatic native post-game return flip leaves visible Unit/cloud/ambient motion running. Its depth9 carrier inherits the exact source Unit compositor wave clock; completion must not stop/restart the World idle owner. Modal card presentation keeps its existing pause policy while open. On an accepted return flight, resume the exact paused Unit/cloud/ambient clocks immediately; sample the live Unit wave into the finite card flight so it lands without restarting or freezing the World idle owner. Background still pauses both owners.
- Keep the automatic post-game return reminder attached to its exact live Unit while the World screen scrolls. Launch, outbound flip, return and landing impact must all inherit the Unit's live viewport displacement, and the reminder must scroll out of view with that Unit instead of floating above unrelated content. Scrolling never blocks or recentres the player. An accepted World X/back action atomically cancels both a visible reminder and any still-waiting reminder receipt before World-to-Hub exit paint, so no reminder layer may survive onto Journey Worlds.
- Avoid old/new animation conflicts. Before adding a helper, search existing helpers/classes/listeners and remove or reuse stale paths.

Journey hub layout notes:

- Hub world positions are controlled in `src/collectibles-screen.css` by `.journey-v700-world-forest`, `.journey-v700-world-beach`, and `.journey-v700-world-robo`.
- Hub clouds are created near `renderJourneyV700Hub` in `src/modules/journey-boards-manager.ts`.
- Current cloud-to-world mapping is by Y position: top clouds belong to Forest, middle to Area 55, bottom to Beach. Locked/inactive clouds use `.journey-v700-world-cloud.is-locked`.

Navigation rules:

- Native Journey Hub Back and Forest/Beach/Area 55 X accept the first tap
  during incoming motion or inner presentation work (2026-10-07 user request).
  Stable 44pt navigation hit targets remain independent of animated headers and
  gated content. Hub Back also supersedes an outgoing World preparation: cancel
  its canonical request before starting Home, invalidate native receipts, and
  retarget from the painted pose. World X preempts incoming/card presentation
  work, cancels the return reminder, and exits from the painted pose. Retired
  callbacks cannot reveal a destination or unlock input; duplicates of the
  accepted return are inert. Already dispatched canonical gameplay is protected.
  Back receipt validation accepts the exact current `entering` or `active`
  World identity; it must not require the completed input-admission receipt.
  Hidden, parked, foreign, stale and replayed requests remain rejected.
  Body/card/scroll admission keeps its existing gate. Individual web World X
  retains its v10 policy: accept one request during enter and flush it when that
  World's enter completes.
- Every Journey X/back/nav tap should call `playNavIconCartoonBounce(...)` from `src/utils/nav-icon-bounce.ts`.
- Forest/Beach/Area 55 screen nav, Journey Worlds nav, and card-modal nav should use the same cartoon tap feeling.
- Nav/header exit starts immediately with the relevant content exit. Do not leave header/nav visible while content waits to begin exit.
- Native navigation's underside shadow begins its 160ms ease-out fade 200ms after the header bounce-out starts (Reduced Motion retains its 100ms hold plus 60ms fade). Keep the rectangle's existing motion; the same route group owns shadow pause/cancellation, and entry restores the accepted static shadow.
- Card modal X/header exit should begin immediately on X tap, not after the card/stat content has mostly finished exiting.
- An accepted ordinary Unit-card tap starts its portaled flight immediately, matching the preserved PWA (user2026-10-30 correction). No complete 0.40s resident-contact prefix before flight. One carrier owns the original PWA 520/0.98ms spatial path, overshoot/settle and rotor turn during32–68% of that same flight; the existing finite animation-start receipt owns its flip cue. Native flight and rotor must both use commit-relative beginTime=0, never an earlier absolute rotor timestamp: first32% stays front-facing, physical edge at50%, turn complete at68% of the same rendered flight. Star/input admission follows this opening timeline. Interim contact/launch remains unchanged; Reduced Motion retains its short entry. Exact 2x artwork, modal chrome decode, and front/back prepaint must never gate the first visible motion; the already-painted 1x World card is the entry carrier.
- Native World card touch response (user2026-11-06): Forest/Beach/Area55 scroll views deliver touches without the UIScrollView delay window. Retain control-touch cancellation by vertical scrolling, touchUpInside activation, and dragging/deceleration/admission guards. This removes input waiting only; preserve durable viewed-save ordering, NEW capture and all flight/flip/return timings.
- Journey info-card CTA paint (user2026-11-06): Play/Continue uses the existing selected-button background painter for the identical sculpted material at unchanged density. Main-thread gradient rasterization must not precede first card motion. Flight/rotor/stat timing stays unchanged and never waits for the worker. Pending CTA stays hidden and disabled until prepared plus normal back-face/input admission; late completion does not restart entry. Background/history/Close suspend pending paint, completed pixels stay retained, and cleanup retires the existing worker lease. Other CTA families retain their existing choices.
- Card-modal pointerdown and ordinary Common-card flip handoff are write-only: they
  sample the active WAAPI owner's cached pose and must not call computed-style,
  geometry or layout APIs. Ordinary flips remain compositor-owned without a
  per-frame JavaScript observer. Legendary may retain its bounded RAF shine/face
  observer because that authored holographic layer depends on the live angle;
  its RAF must stop on completion, interruption and cleanup.

For Forest, Beach and Area 55 X-to-Journey-Worlds exits, the active World's
large top main artwork exits first with the complete canonical Cartoon Bounce:
`1 -> 1.18/1.15 -> 0` over `0.234s + 0.4368s`, using the shared transform origin
and easing with no neutral frame or dwell. This is 30% longer than its preceding
`0.18s + 0.336s` main-image timing and applies only to the main image.
Its main clouds and all board-area Units keep their existing gentle World-exit
motion and cascade. Reduced Motion keeps the pre-existing non-bounce exit.

## Named Reusable Effect: Cartoon Bounce Enter

When the user asks for **Cartoon Bounce Enter**, reuse the exported
`JOURNEY_WORLD_CARTOON_BOUNCE_ENTER` preset from `journey-v700-motion.ts`.
For an accepted Journey World activation, the complete World Unit immediately
inflates to `scaleX: 1.18 / scaleY: 1.15` over `0.15s` with `power2.in` around
the stable `50% 54%` pivot. At that exact peak, without a settle, rebound,
neutral frame or dwell, it continues into a `0.28s` `back.in(1.7)` exit to
scale zero. The name refers to the complete continuous `0.43s` motion.

The accepted tap schedules the authored exit synchronously. The route then
reuses the most recent World or prepares only its selected cold destination in
bounded, cancellable turns concurrent with outgoing motion. A cold destination
remains detached until the atomic post-exit commit; preparation never exposes a
full-alpha screen. Homepage admission depends on the Hub's own images, not on
building Forest, Beach and Area 55. The stage retains one Hub and at most one
World; a different cold destination releases the previous inactive World first.
The manager owns quiescence, hidden enter poses and reactivation; the stage owns
generation-checked node transfer. Memory pressure releases optional resources,
not the accepted destination or the World parked by gameplay, and never leaves
Hub buttons permanently disabled. Full cleanup releases every retained surface.
DOM identity reuse is not a guarantee of browser GPU residency. Cold readiness
and first-painted-frame latency must still be measured on the phone.
Preserve the existing input guard, interruption
completion and opacity-through-collapse. The non-selected Worlds use the same
two-leg collapse timeline as the Back-to-Homepage Worlds, including the 20%
reduced `1.144 / 1.12` inflate peak, while the selected World retains the full
canonical `1.18 / 1.15` peak.

For a Homepage slider route activation, the large hero uses the **selected Hub
World activation motion** (click Forest/Beach/Area 55 to enter that World).
This is the user's explicit final reference, superseding the tutorial-thumb
comparison and the earlier independent inflate/hold experiments.

Use `JOURNEY_WORLD_CARTOON_BOUNCE_ENTER` with
`getJourneyV700HubWorldExitDuration`: **1 → 1.18/1.15 over180ms power2.in**, then
**peak → 0 over336ms back.in(1.7)**, around **50% 54%**. Reduced Motion uses the
same duration selection as the World owner. The scale path, including its
natural anticipation, must match both World legs exactly. One compositor
animation holds all three keyframes, with no callback handoff, extra pulse or
invented pause. The World screen itself is unchanged.

The surrounding controls retain their preceding150ms lead plus per-part
stagger, existing460ms exit and individual curves. Image and CTA activation
converge on the same `animateSliderExit()` owner. Cleanup happens only after
Homepage is hidden. The scale curve is compared against actual GSAP evaluation
of the World preset, including its duration helper.

## Standard Journey Worlds Enter

Context: **Homepage slider → Journey Worlds hub**.

Order: **Forest → Area 55 → Beach** (top to bottom).

Each World Unit starts at:

```ts
{
  opacity: 0,
  scale: 0.65,
  y: 30,
}
```

Each World Unit animates to:

```ts
{
  opacity: 1,
  scale: 1,
  y: 0,
  duration: 0.56,
  ease: 'back.out(1.8)',
}
```

Timing:

```ts
baseDelay = 0.08;
stagger = 0.09;
```

Lifecycle requirement: background preparation may render the Hub, but it must not consume the visible enter animation. Immediately before the Journey viewport begins its real visible enter, prime all three World Units into the hidden start state. Start the World cascade in that same visible-enter lifecycle. The common scroll ancestor stays at its neutral transform; the outer World cards are the only owners of the standard enter transform. Banner reveal may start on the first real World tween, but nested World/cloud and banner idle animation is admitted atomically only after every World/cloud enter target settles. The single visible-enter completion boundary then unlocks scrolling and input. For an individual Forest/Beach/Area 55 screen, animate only complete Units inside or near the initial scroll viewport; settle farther offscreen Units before the visible frame and admit their idle only when the shared viewport observer sees them. The initially visible Units join the shared idle owner immediately after the complete visible cascade so settled transforms never compete with later enter transforms. Idle uses a short seamless ramp and must not introduce a separate delayed timer.

**Main-art exception (2026-10-05, explicit user request):** inside an individual
World, only the largest main artwork starts gentle upward idle immediately after
its own enter completes. It uses the same coordinator ticker and 520ms onset
envelope, and is not restarted at cascade completion. Main clouds, cards and
all other Units retain full-cascade admission and their existing motion.

Hub/World preparation must not perform per-target computed-style or GSAP transform
hydration after the accepted navigation tap. Newly built or retained Units receive
their known hidden start poses through one bounded write-only preparation owner;
authored rotation and percentage translation remain intact. A separate foreground
presentation lease stays active through the complete incoming Hub/World cascade,
not merely until its first visible tween, so optional decode, eviction, prepaint and
hidden-renderer work cannot compete with the display-cadence GSAP frames. This
lease must never wake a hidden Pixi ticker and must release on completion,
replacement, interruption and manager cleanup.

Individual World enter resolves its short Unit cascade over the full World
before viewport filtering. Raw sequential board-ID hashes can differ by less
than a millisecond (Area 55 21–30), accidentally starting all visible Units in
one paint frame. Collision normalization preserves their deterministic order
inside the existing 35–220ms offset window, keeps main artwork at zero and
retains explicit returning-card offsets. Cold and terminal entry use the same
resolved slots; terminal entry removes only the first lead-in. The 560ms bounce,
easing, Unit grouping and Hub's separate 80/90ms schedule remain unchanged.

## Standard Journey Worlds Exit

Context: **Journey Worlds hub → Homepage slider**.

Order on Back to Homepage: shuffle the visible complete Worlds once per accepted
Back action, then start them one by one with a **0.045s** stagger. The order may
therefore be Forest → Beach → Area 55 or another permutation, but the Worlds
must never start simultaneously and the full three-World start window remains
under `0.10s`.

Each standard exiting World Unit—including every Back-to-Homepage World and
every non-selected World during Hub→World activation—uses the complete
canonical Cartoon Bounce timeline, with only its inflate displacement reduced
by 20%. It inflates around `50% 54%` to
`scaleX: 1.144 / scaleY: 1.12` over `0.18s` with `power2.in`, then continues
from that peak directly to `scaleX: 0 / scaleY: 0` over `0.336s` with
`back.in(1.7)`. These two Hub-owned legs are 20% longer than the reusable
`0.15s / 0.28s` preset so their tempo matches the gentler individual-World
X-to-Hub reference. Opacity remains `1` through the collapse and the
card hides only on completion. There is no neutral frame, fade, old `0.65`
endpoint or dwell between the two legs. A World and its owned clouds remain
one Unit. Hub→World selection keeps its full `1.18 / 1.15` inflate and uses
the same `0.18s / 0.336s` Hub exit timing. Reduced Motion retains the original
unscaled timing.

The Hub cloud layer and navigation retain their surrounding structural exit:

```ts
{
  opacity: 0,
  scale: 0.65,
  y: 28,
  duration: 0.48,
  ease: 'back.in(1.25)',
}
```

Base exit timing after the per-World Cartoon Bounce:

```ts
baseDelay = 0;
backToHomepageStagger = 0.045;
```

Lifecycle requirement: stop idle first, complete the entire reverse cascade, and only then switch to the Homepage slider and clean up the Journey state.

## Meaning of Cjelina / Unit

A **cjelina** is one logical visual object whose internal pieces animate together.

For a Journey World hub item, the World image and its clouds form one Unit.

For a Forest, Beach, or Area 55 board-area item, one Unit includes:

- the floating-island PNG;
- stump;
- left, center, and right stars when present;
- card or locked number;
- clouds belonging to that board area.

There is no stagger between pieces inside one Unit. They share the same enter start, exit start, vertical idle offset, and lifecycle. Clouds may additionally drift horizontally during idle.

## Standard Journey Card Tap Exit

Context: tapping either a regular unlocked card or the interim card inside Forest, Beach, or Area 55.

Both card types use the same shared V625-style animation before modal/game navigation:

```ts
// Punch
{
  scale: 1.12,
  opacity: 1,
  duration: 0.10,
  ease: 'back.out(2.4)',
}

// Exit
{
  scale: 0,
  opacity: 1, // keep visible during scale-in; final cleanup may set opacity: 0 after scale completes
  duration: 0.40,
  ease: 'back.in(1.7)',
}
```

Lifecycle requirement: lock duplicate input, stop the card idle animation, play the shared punch-and-shrink exit with its smoke feedback, then continue the existing Unit/World exit. The card must visibly scale into itself; do not fade it away halfway through the shrink. Open the regular-card detail modal or continue the interim game only after the Journey exit promise completes. On interruption, resolve the handoff and remove animation ownership flags so navigation cannot deadlock.

## Replication Rule

When the user says **replicate the standard enter/exit**, preserve all of the following:

- start and end transforms;
- `back.out` enter and `back.in` exit easing;
- enter and exit ordering;
- short stagger timing;
- Unit grouping with no internal stagger;
- correct visible-screen lifecycle trigger;
- idle begins at the earliest transform-safe handoff: nested Hub visuals during parent enter, and each individual World Unit immediately after its own enter settles;
- navigation only after exit completes;
- identical tapped-card exit for regular and interim cards;
- tween cleanup and no duplicate lifecycle runs.

Benchmarks: **v701** defines the accepted World-screen Unit behavior; **v702** defines the accepted Homepage-to-Journey-Worlds visible enter lifecycle.

## Terminal result to Journey handoff (2026-09-20)

Clean Board and Fail exit choreography, durations, last-element completion and
board-exit ownership are explicitly accepted and must remain unchanged. Prepare
the owning World while the result exits, including ordinary non-interim Journey
returns. Only that result transaction's completed visual exit may release the
immediate World reveal through the normal authoritative navigation route.

After result completion, do not add two reveal RAF waits, the World's initial
80ms lead-in, or an opacity fade on the entire Journey shell. The already-primed
Units retain their exact enter duration, curve, relative cascade spacing and
input/idle cleanup; their first Unit starts at timeline zero. Cold entry,
Worlds-to-World, World-to-Worlds and card-modal returns keep standard timing.
Cancelled/replaced result or navigation ownership cannot reveal a stale World.
Physical first-painted-frame latency remains a device measurement, separate
from JavaScript/tween-start timing.

Fail, Clean Board and manual Exit Game use the same token-owned return readiness.
Gameplay parks its World; return reconciles changed card Units and prepares the
authored hidden pose once. Adopting a ready return does not traverse/decode all
World images again or require three full-alpha paint frames. Preparation cannot
write root visibility. Manual Exit Game retains board-exit completion ownership
but does not add the generic non-Journey two-frame/settle delay.

## Native main illustration opposite motion (2026-10-20)

The main illustration in each individual World moves opposite to the first two
complete Units on one shared vertical idle clock. This supersedes the earlier
main-art upward-direction exception only; keep its early enter-to-idle admission.
Use a continuous onset from the painted pose, retain the clock across admission,
shift it with modal pause/resume, and reuse it on viewport reentry. Main clouds,
other Units, enter/exit curves and existing visibility/cleanup remain unchanged.

## Native Journey World contact addition — 2026-10-20

Accepted World selection composes the shared0.40s Cartoon Bounce on its artwork child, beneath the existing idle and complete Unit route exit. Preserve the current exit timings, destination preparation overlap and actual-completion input gate. Start only after successful destination preparation admission; hide, detach and route reset remove contact. No added wait or recurring owner. This explicit user addition supersedes the prior Native single-pulse restriction; the authored Unit exit remains unchanged.

The same approved contact also composes on all three Arcade island artwork shells and Home slider hero shells, retaining their original contact/idle/route transforms and completion gates. Interim Unit gameplay launch multiplies the shared recipe into its existing inflate/collapse samples under one card transform owner; it does not replace card rotation or introduce a delay. Hidden/background/reset paths retire finite contacts.

## Native interim gameplay contact continuity (2026-10-22)

Explicit user update applies globally to Forest, Beach and Area55. Interim
card contact locks card/scroll input immediately but keeps the existing visible
World idle/ambient clocks running during the unchanged0.10s punch+0.40s collapse.
Only the selected card's interim effect retires before its contact transform.
World exit then transfers the painted pose into its existing finite tracks;
child cloud/beam poses use a finite1s compositor bridge until their parent hides;
the actual World exit completion explicitly removes the remaining bridges.
This supersedes stopping the whole World idle at the interim tap. Regular modal
pause policy,card choreography,route completion and Reduced Motion stay intact.
No new recurring clock,decode work or persistent pose mutation. Background,
park,replacement and cleanup retire the bridges through existing World ownership.


Native Journey info statistics (user2026-10-30): face flip is admitted only by horizontal drag/swipe; tapping blank/artwork is not a flip gesture. High score/Best combo tile taps use shared finite navigation contact and open Top3 result history. Retained info card exits on v10 modal planes, preserves its star/idle phase while covered, then resumes through v10 entry on detail close. Detail shows greatest3 values with dates from at most10 canonical records per metric/board. Legacy best dates remain unknown rather than fabricated. Existing Play/Continue, vertical dismissal and automatic post-game return semantics remain.

Journey Top3 detail close (latest user2026-10-31): the retained large info card begins its standard return entry at40percent of the detail exit timeline (0.26s of0.65s), overlapping its final60percent. The milestone shares the actual paused compositor clock; no wall-time delay. Reduced Motion returns immediately. Do not wait for dismissal/onClosed or return at close request. Exact selected controller/World identity and duplicate/navigation/disposal guards remain authoritative.

Journey Top3 opening (latest user2026-10-31): present the selected detail at30percent of the source info-card0.65s exit (0.195s), with the final70percent overlapping. Retain one pending selected detail; duplicate/background/navigation/cleanup cannot admit a stale presentation. The source-layer milestone follows its paused compositor clock, Reduced Motion enters immediately. Closing retains the40percent return rule.

Journey info-stat tiles (user2026-10-30): High score and Best combo independently float continuously while the info face is visible, using their existing disjoint tempo/phase profiles with gentle horizontal/vertical translation and tiny lean. This supersedes the three-cycle limit only for whole-tile float. Existing parent pause, flip/exit/cleanup retirement and Reduced Motion remain;finite background-stone breathing and rigid text stay unchanged.


### NEW card opening tilt (user2026-10-30)

For Native Journey selected-card presentation, the effective presentation NEW flag (explicit presentation override, otherwise Unit newRibbon) fixes artwork-face tilt to the existing negative/left direction, keeping NEW at the right edge. The authored4.75–6.25degree magnitude remains random. Without NEW, left/right direction remains random per presentation. Existing opposite info-face tilt, motion tracks, alert ownership, discovery/read state and cleanup remain unchanged.


### Selected info-stat contents (user2026-10-30)

High score and Best combo tile icon+number move4logicalpx toward the caption relative to the prior recipe. Then the combined icon/number/caption frame union is centered vertically inside its unchanged tile bounds;all children remain horizontally centered. Existing independent tile drift/surface breathing,paper art,hitbox and stat-history tap owners remain unchanged.


### All visible paper modals float (user2026-10-30)

Score/Combo history and HUD modals now use the same6.8s JimiNativeModalV10 idle after enter readiness,including Best scores/Best combo. This explicitly supersedes history settled-stillness. Existing Backpack/detail/Arcade/Exit/Privacy and selected Journey card floats remain under their current owners;do not stack a second float. Score modal pauses on existing parent clock for background/covered state,drag pauses its idle subtree,close freezes the painted idle pose before outer exit,and disposal removes its animation. Reduced Motion skips float. No new ticker/timer or asset work.


### Result score counter accent (user2026-10-30)

While the large clean-result score counts through its existing base/combo/efficiency phases,show faint vertical motion-blur trails,a small deterministic shake and warm glow behind the same text. Stop blur/shake outside active counting. Emit one finite glow burst only after the last nonzero phase settles,then leave the text sharp with no glow. Existing result elapsed clock owns all sampling and background pause;close/disposal reset it,Reduced Motion skips it. Do not change any displayed result,count duration,CTA,audio/haptic or saved state.


Result counter refinement(user2026-10-30):remove motion blur during counting. Once entire score finishes,sample exact shared0.4s NativeHUDTapMotion/Settings ON-OFF squash-stretch bounce,with1.5x motion-blur trail strength only over that bounce. Counting shake/glow and final single0.42s glow burst remain;after bounce text returns to identity/sharp. Same result clock,pause/cleanup/Reduced Motion gates,no new scheduler.

User duration refinement2026-10-30:final score bounce lasts0.6s;sample shared0.4s Settings pose with proportional time stretch (same shape/peaks). Motion blur spans only this0.6s bounce;normal Settings timing unchanged.

The final glow burst follows the end of this0.6s bounce (whole text settled),then fades over0.42s;it does not flash early at count completion.


Journey selected-card CTA width(user2026-10-30):Play and Continue share prior min(238*layoutScale,cardWidth-32) width multiplied by0.9 (10percent narrower). Height,vertical position,center,font,artwork/contact/entry/exit and routing stay unchanged;other CTA surfaces keep their existing metrics.


### Arcade selected-island contact with retained screen (user2026-10-31)

User explicitly rejects whole-Worlds exit for Arcade modal opening. Keep the
entire Arcade screen and all Units/header at their original size behind modal.
Only selected island illustration performs a clear stronger cartoon contact:
shared NativeHUDTapMotion phases,1.45x squash/stretch displacement,1.6x lift,
bounded3degree settling lean,0.48s duration. Latest quicker-response request:
Arcade disables scroll touch delay while retaining touchUpInside/drag cancellation.
Stop idle and submit/flush contact immediately on accepted tap,before feedback or
selected modal preparation. Mount/layout selected modal hidden,then precommit
standard entry on contact epoch+50percent of the0.48s contact duration (240ms).
Latest user2026-11-06 supersedes the70percent onset and full-contact wait; the last240ms of island
settling overlaps the beginning of the modal.
Paper retains the same full650ms duration/easing as Backpack Special detail;
Close shares its paper epoch and existing settle timing. Late preparation enters
immediately with the full paper duration. Existing opacity fills hold paper/tint hidden until entry. No collapse,
background route exit,extra gentle-scale pulse or timer. Close simply
uncovers retained Hub, preserving scroll and idle phase;Play alone retains
original complete Hub exit. Pending tokens and existing animation key own
background/hide/detach cancellation;Reduced Motion skips contact. Journey and
all original artwork remain unchanged. This supersedes prior2026-10-30 Arcade
whole-Worlds activation interpretation.


### Journey history entry preparation boundary (user2026-10-31)

The30percent opening milestone must start the visible standard enter,not begin
UIKit presentation/resource loading. Prepare/layout and attach only the selected
Best scores/Best combo controller invisibly first (paper/tint0,entry disabled).
Its presentation completion starts Journey info exit;the original source-clock
195ms receipt starts the already-mounted entry exactly once. Other score modal
callers keep normal appearance-triggered entry. Return stays40percent. Background
before source admission retires prepared detail;mid-exit uses existing source and
modal pause clocks. Navigation/disposal invalidates identity/callbacks. No new
scheduler,asset mutation or per-frame work.

Result score refinement(user2026-10-31):remove counting glow and final glow flash entirely. Existing four directional text trails use4times previous1.5 strength(envelope6),during active counting and final0.6s bounce only. Existing subpixel shake,bounce shape,count durations and result clock/pause/ReducedMotion/close/dispose ownership unchanged. Gaps and settled text stay sharp. No new timer/filter/cache or gameplay/audio/save changes.


Result score blur override (user2026-10-31): the preceding four-label trail
implementation is superseded for the shared result counter only. Use public
CIMotionBlur on a single transparent glyph raster,vertical0–5pt based on existing
vertical shake/bounce velocity;no glow or separated ghost labels. Original bounce,
count duration,CTA and other surface animation recipes remain unchanged. Existing
result clock owns rendering;gaps/final/ReducedMotion/close restore sharp text.


Paired CTA scope override(user2026-10-31): result Play Again/Exit gap reduced
60percent(12→4.8pt);in-game synchronized EndRun two-CTA actual gap reduced
50percent(8.5→4.25pt). Move secondary only;paper/primary/other geometry unchanged.
Only those pairs opt into gentle independent random idle profiles on existing
button sublayerTransform owner:small drift/rotation,distinct durations/phases.
Other button profiles,enter/exit/contact/counting and all other animations stay unchanged.


### Unlocked reward stationary flip before exit (user2026-11-02)

The shared Native phone/tablet collect rotor first turns180degrees at its
captured location and size. No parent translation or scale advances during
the turn. Only after that turn completes do the card and staggered title/copy
run their retained Home collapse. At the exact collapse boundary the rotor
continues a second180degree turn in the same selected direction, returning the
main artwork during exit. Each turn lasts0.3096s;one precommitted rotor track
spans both turns,with no callback gap or new direction draw. Total exit/handoff
duration remains unchanged. Both the former actual turn duration and
the collapse duration are multiplied by1.5:currently0.3096s for the turn and
0.774s for the collapse. Both stages share one compositor epoch and are
precommitted without a boundary callback. This supersedes the60percent onset.
One random direction per accepted collect,existing geometry,stagger,
handoff/pause/cleanup owners remain. Reduced Motion retains no flip and its
existing160ms monotone exit.

### Reward collect contact and faster turns (user2026-11-03)

Supersedes previous collect timing:accepted collect first plays existing400ms
NativeHUDTapMotion Cartoon Bounce on the captured unlocked face,then stationary
turn and exit/return turn each last154.8ms(half prior duration). Parent collapse
starts after contact+first turn;one rotor track starts after contact. On return
to the main artwork at contact+two turns,a precommitted root shake22pt/420ms
plays using the same compositor epoch. Existing774ms collapse,80ms text stagger,
80ms fade and single random direction remain. No extra callbacks/timers;all
tracks inherit existing pause/removal ownership. Reduced Motion stays160ms
monotone without contact/flip/shake.

User2026-11-03 overlap correction:after Cartoon Bounce,the parent Home exit
starts simultaneously with the first rotor turn,not after it. Thus collapse
already advances during the return from back/interim face to unlocked artwork.
Both turn durations,return shake and text stagger remain;handoff now1.414s.
Reduced Motion unchanged. Supersedes stationary-first-turn collect hold.

User2026-11-03 visible-overlap correction supersedes the prior scheduled-only
overlap:Home hero inflate/backIn kept the card visually growing through both
turns. Reward card alone now uses monotone powerOut2 scale1→0 over774ms,
beginning exactly with return half-turn at bounce+154.8ms. First turn holds size.
Text retains Home recipe and80msstaggers from return-start;global Home unchanged.
Card shrink is already19percent at the midpoint of return flip. Total handoff
1.5688s. Existing contact,rotor,shake,pause/cleanup and ReducedMotion unchanged.

User2026-11-03 card-only speed refinement:card monotone exit duration reduced
40percent from774ms to464.4ms. Return-flip onset remains exact;rotor/contact,
text exits/staggers,root shake,final-copy handoff and ReducedMotion unchanged.

User2026-11-03 paper-modal projection:Journey info card uses common1.4iPad
destination scale;other paper modals keep phone-local geometry under static
CATransformLayer carrier1.4matching navigation. Existing carriers retain
enter/flip/idle/drag/exit ownership,epochs and durations. Shared drag translation
converts physical delta to local distance;physical dismissal threshold retained.
Phone path unchanged. No fullscreen reward/result/tutorial change.

Journey slow card scrub continuity(user2026-11-03):on either face,pan begin retains
the existing paper float,settled-bounce and info tile/star tracks. Short scrubs
that return to the same face retain those phases as well. Rotor scrub/reflection
and vertical resistance remain on existing outer owners;accepted flips,exit,
background and disposal retain their existing retirement/pause paths. No new
clock or resources. Tablet Stage title matches HUD32logical under1.4projection
(44.8physical here);phone title and Exit game modal remain unchanged.

Journey iPad close assembly correction(user2026-11-03):selected info card's
X hit area,glyph,stone circle,corner offsets,texture sampling and bevel thickness
scale together with its physical card width/326. Phone retains factor1.
The existing joined-slab outline,contact/flip/idle/exit owners remain unchanged.

User correction2026-11-03 supersedes preceding modal-title sizes:all tablet
paper modal headings are32VISIBLE pt,with projection compensated in the existing
local label font(32/1.4);direct Journey Stage uses32physical. Includes history
and ordinary HUD Score/Combo,Backpack/Box/detail,Arcade,Privacy and nonboard
confirmations. Only in-board Exit retains its existing font. Phone unchanged.
No paper/content/icon/motion scaling change.


### Selection-screen cloud cascade (user2026-11-04)

Home, Arcade selection and Journey World-selection clouds use independent finite
outer route shells:100ms after their artwork track,14ms between clouds (30percent
less than20ms). Keep each source track's durations,eases,pivot and inner idle.
Journey Forest/Beach/Area55 Stage/Unit screens retain complete-Unit motion with
no internal cloud stagger. Existing route completion,pause,cancel and Reduced
Motion own all shells;no new timer or recurring work.


## World cloud idle and Forest entry choice · 2026-11-05

Worlds Hub cloud idle travel doubles on both axes, including its existing tablet
left-fill cloud. Journey Unit-screen cloud-only idle uses14/20 logical-point
amplitudes; main and Unit artwork retain7. Existing periods, independent routes,
visibility/foreground/modal/Reduced Motion gates and cleanup remain authoritative.

Each new Forest bee planner captures one50/50 choice: original roaming startup,
or all nine existing bees start behind the wooden gate and depart using the
existing entry splines. The gate branch reveals only after crossing the far gate
edge, then resumes the original independent roam/entry/exit cycle. No paint-time
randomness, new animation clock, resource owner, gameplay RNG or asset change.


## Manual card Close admits other Units immediately · 2026-11-05

Accepted manual Close releases the active modal slot at return start. The exact
returning Unit remains guarded until its own flight/landing retires; other
unlocked Units can open immediately. Each existing Unit has at most one finite
return receipt with captured source/card identity, original motion, paint barrier
and landing. A successor modal owns its input and dimming independently; covered
flight hides and completes at its original finite duration, then releases its
modal. Pending/active landing and Unit waves pause and resume the same clocks;
background also pauses the flight. A returning backdrop
transfers its painted opacity once to the successor, then stays clear. No old
completion may clear a successor modal or restart its covered idle. Route exit,
accepted gameplay, park and cleanup retire old receipts before animation removal.
Gameplay-return choreography, content/saves, original assets and timings remain.


## Hub to World navigation background fade · 2026-11-06

For Journey World-selection Hub → Forest/Beach/Area55 only,the existing
continuous navigation surface keeps its accepted geometry/scale pulse but
exits upward24pt with the existing reversed backOut1.7 spring and fades to zero
over the normal navigation element duration(0.56/1.56s),from outgoing navigation
start. This supersedes the initial120ms outgoing fade. It stays clear through
resource preparation and the existing title handoff deadline. Incoming surface
fades0→1 over120ms at the first navigation element's entry epoch. The inner
scroll-dependent artwork opacity remains separate and unchanged. Both fades
use the existing route group,including pause/cancel/replacement/disposal;no new
clock or route-admission wait. Backpack and reverse World→Hub retain their
existing continuous-background policy. Reduced Motion uses its existing short
alpha-only navigation profile.

### Exit Stage Restart chrome (user 2026-11-08)

Ordinary Journey Restart from Exit Stage joins the existing board exit with
asynchronous foundation preparation before constructing the next Source scope.
Trophy and combo bounce out downward, while the stationary preload mask retracts
left; Close/backpack and lower divider retain their settled main positions. The
mask and two HUD groups share the finite board-exit deadline. The old divider
remains painted until replacement's first frame. The incoming Scene's existing
HUD entry receipt starts on its first visible update: mask reveals right without
normal divider delay, trophy/combo enter upward from below. No midpoint replay,
new timer, canonical-state owner or save policy. Default entry/exit, Arcade New
Game, automatic continuation, result/fail actions and tutorial stay unchanged.
Reduced Motion stays finite. Scene disposal retires the retained old divider.

Restart background policy: existing launch cancellation retires pending/ready
foundation preparation without treating caller cancellation as resource failure.
The old board exit pauses under the current VC lifecycle. Its completion or the
VC's existing foreground notification resumes the same request; per-attempt
epoch rejects stale completion, replacement requires foreground, and disposal
clears the scoped resume callback. No additional observer or recurring work.

### Immediate ordinary HUD entry and fast Restart exit (user 2026-11-08 follow-up)

Supersedes the board-exit deadline scaling above. Ordinary Journey/Arcade HUD
and preload owner start on the first visible Scene update, parallel with dice;
retain tutorial admission. The stationary normal mask follows its own divider
settle, independent of tiles. Restart trophy/combo and bar exit at natural speed
(about0.44s HUD,0.40s mask), without tile-duration rescaling. A scoped completion
from that finite HUD action joins successor resource readiness and foreground;
it admits the new Scene without waiting for slower tile/footer exit. Existing
old tile/footer owners keep their clocks/input locks until normal first-frame
replacement/disposal. No new timer, observer or gameplay mutation. Cancellation
releases the chrome receipt; existing background retry/epoch guards stay.
