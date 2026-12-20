/* Pattukal Web lab: liquid-glass surfaces, glass navigation lens, play/pause morph helpers,
   +/-10s seek, desktop shortcuts and the audio lab (Spatial 8D, Mono, width, reverb).
   The glass technique (rounded-rect distance field -> displacement map -> SVG feDisplacementMap,
   with a split-channel edge for dispersion) follows samasante/liquid-glass (MIT), re-implemented
   here in plain JavaScript because this page has no build step. */
(function(){
"use strict";
const P=window.PK;if(!P)return;
const $=s=>document.querySelector(s),root=document.documentElement;
const NS='http://www.w3.org/2000/svg';

/* ======================= liquid glass ======================= */
// Chromium can run an SVG filter inside backdrop-filter, so only there the glass really bends the page.
// Everywhere else (Safari, Firefox) the same surfaces keep the frosted blur, tint and lit rim.
const ua=navigator.userAgent,isChromium=/Chrome\/|Chromium\//.test(ua)&&!/Firefox|FxiOS/.test(ua)&&!/iPhone|iPad|iPod/.test(ua);
let svg,defs;
function ensureSvg(){
  if(svg)return;
  svg=document.createElementNS(NS,'svg');svg.setAttribute('width','0');svg.setAttribute('height','0');svg.setAttribute('aria-hidden','true');
  svg.style.cssText='position:absolute;width:0;height:0;overflow:hidden;pointer-events:none';
  defs=document.createElementNS(NS,'defs');svg.appendChild(defs);document.body.appendChild(svg);
}
/* displacement map: red/green carry the sideways push, built from the signed distance to a rounded rectangle */
function mapFor(w,h,r,bezel){
  const c=document.createElement('canvas');c.width=w;c.height=h;const x=c.getContext('2d'),img=x.createImageData(w,h),d=img.data;
  const hw=w/2,hh=h/2;r=Math.min(r,hw,hh);
  for(let j=0;j<h;j++)for(let i=0;i<w;i++){
    const px=i+.5-hw,py=j+.5-hh,qx=Math.abs(px)-(hw-r),qy=Math.abs(py)-(hh-r);
    const ox=Math.max(qx,0),oy=Math.max(qy,0),out=Math.hypot(ox,oy),sd=out+Math.min(Math.max(qx,qy),0)-r; // negative inside
    const depth=-sd;let R=128,G=128;
    if(depth>=0&&depth<bezel){
      const t=1-depth/bezel,mag=1-Math.sqrt(Math.max(0,1-t*t)); // 0 inside, 1 at the rim: convex lens profile
      let nx,ny;
      if(out>0){nx=ox/out*Math.sign(px);ny=oy/out*Math.sign(py)}else if(qx>qy){nx=Math.sign(px);ny=0}else{nx=0;ny=Math.sign(py)}
      R=128-127*mag*nx;G=128-127*mag*ny; // sample from inside, so the rim shows the content bent toward the centre
    }
    const k=(j*w+i)*4;d[k]=R;d[k+1]=G;d[k+2]=128;d[k+3]=255;
  }
  x.putImageData(img,0,0);return c.toDataURL('image/png');
}
let uid=0;const surfaces=new Map();
function chan(id,src,scale,rgb,res){
  const m={r:'1 0 0 0 0  0 0 0 0 0  0 0 0 0 0  0 0 0 1 0',g:'0 0 0 0 0  0 1 0 0 0  0 0 0 0 0  0 0 0 1 0',b:'0 0 0 0 0  0 0 0 0 0  0 0 1 0 0  0 0 0 1 0'}[rgb];
  return `<feDisplacementMap in="SourceGraphic" in2="${src}" scale="${scale}" xChannelSelector="R" yChannelSelector="G" result="d${id}${rgb}"/>
  <feColorMatrix in="d${id}${rgb}" type="matrix" values="${m}" result="c${id}${rgb}"/>`;
}
function build(el,cfg){
  const rect=el.getBoundingClientRect(),w=Math.round(rect.width),h=Math.round(rect.height);
  if(w<8||h<8)return;
  const s=surfaces.get(el)||{id:'lg'+(++uid)};surfaces.set(el,s);
  if(s.w===w&&s.h===h)return;s.w=w;s.h=h;
  const r=parseFloat(getComputedStyle(el).borderTopLeftRadius)||Math.min(w,h)/2;
  const bezel=Math.min(cfg.bezel,Math.min(w,h)/2-1),scale=cfg.scale;
  const href=mapFor(w,h,r,bezel);
  let f=document.getElementById(s.id);if(!f){f=document.createElementNS(NS,'filter');f.id=s.id;defs.appendChild(f)}
  f.setAttribute('filterUnits','userSpaceOnUse');f.setAttribute('x','0');f.setAttribute('y','0');f.setAttribute('width',w);f.setAttribute('height',h);
  f.setAttribute('color-interpolation-filters','sRGB');
  f.innerHTML=`<feImage href="${href}" x="0" y="0" width="${w}" height="${h}" preserveAspectRatio="none" result="map"/>`+
    chan(s.id,'map',scale,'r')+
    chan(s.id,'map',scale*.92,'g')+
    chan(s.id,'map',scale*.84,'b')+
    `<feBlend in="c${s.id}r" in2="c${s.id}g" mode="screen" result="rg"/><feBlend in="rg" in2="c${s.id}b" mode="screen"/>`;
  const v=`url(#${s.id}) blur(${cfg.blur}px) saturate(${cfg.sat}) brightness(1.06)`;
  el.style.backdropFilter=v;el.style.webkitBackdropFilter=v;
}
const GLASS=[['.navpill',{bezel:22,scale:24,blur:2.2,sat:1.7}],['.topgear',{bezel:14,scale:14,blur:1.6,sat:1.6}],['.navsearch',{bezel:20,scale:22,blur:2.2,sat:1.7}],['#mini',{bezel:22,scale:22,blur:2.2,sat:1.7}]];
let glassOn=false,rafG=0;
function refreshGlass(){
  cancelAnimationFrame(rafG);rafG=requestAnimationFrame(()=>{
    if(!glassOn)return;
    GLASS.forEach(([sel,cfg])=>{const el=$('#app '+sel);if(el&&getComputedStyle(el).display!=='none')build(el,cfg)});
  });
}
function initGlass(){
  const lite=root.classList.contains('lite');
  root.classList.add('glassjs');
  GLASS.forEach(([sel])=>{const el=$('#app '+sel);if(el)el.classList.add('lgs')});
  if(!isChromium||lite)return;
  try{if(!(CSS.supports('backdrop-filter','url(#x)')))return}catch(e){return}
  ensureSvg();glassOn=true;refreshGlass();
  const ro=new ResizeObserver(refreshGlass);GLASS.forEach(([sel])=>{const el=$('#app '+sel);if(el)ro.observe(el)});
  addEventListener('resize',refreshGlass);
  new MutationObserver(refreshGlass).observe($('#mini'),{attributes:true,attributeFilter:['class']});
}

/* ======================= navigation lens ======================= */
function initNav(){
  const pill=$('#app .navpill');if(!pill)return;
  const lens=document.createElement('i');lens.className='navlens';pill.prepend(lens);
  let ready=false;
  const place=()=>{
    const on=pill.querySelector('button.on');
    if(!on){lens.style.opacity=0;return}
    lens.style.opacity=1;lens.style.width=on.offsetWidth+'px';
    const x='translateX('+on.offsetLeft+'px)';lens.style.setProperty('--lx',x);lens.style.transform=x;
    if(!ready){lens.style.transition='none';requestAnimationFrame(()=>{lens.style.transition='';ready=true})}
  };
  new MutationObserver(()=>{requestAnimationFrame(place);refreshGlass()}).observe(pill,{attributes:true,subtree:true,attributeFilter:['class']});
  new ResizeObserver(place).observe(pill);
  addEventListener('resize',place);place();
  pill.addEventListener('pointerdown',()=>lens.classList.add('press'));
  addEventListener('pointerup',()=>lens.classList.remove('press'));addEventListener('pointercancel',()=>lens.classList.remove('press'));
  document.fonts&&document.fonts.ready.then(place);
}

/* ======================= play / pause button ======================= */
const PP='<span class="pp" aria-hidden="true"><i></i><i></i></span>';
function ripple(b,e){
  const r=b.getBoundingClientRect(),s=Math.max(r.width,r.height),o=document.createElement('span');
  o.className='pprip';o.style.width=o.style.height=s+'px';
  o.style.left=((e&&e.clientX?e.clientX-r.left:r.width/2)-s/2)+'px';o.style.top=((e&&e.clientY?e.clientY-r.top:r.height/2)-s/2)+'px';
  b.appendChild(o);setTimeout(()=>o.remove(),600);
}
function initPlay(){
  ['#pplay','#mplay'].forEach(sel=>{const b=$(sel);if(!b)return;
    b.addEventListener('pointerdown',e=>{if(!P.still())ripple(b,e)});
  });
}

/* ======================= +/-10 seconds ======================= */
const ICON=(back)=>`<svg viewBox="0 0 24 24" aria-hidden="true"><path d="${back?'M3 12a9 9 0 1 0 3-6.7M3 4v4h4':'M21 12a9 9 0 1 1-3-6.7M21 4v4h-4'}"/></svg>`;
function initSeek(){
  const ctl=$('.ctl');if(!ctl||$('#pback10'))return;
  const mk=(id,back)=>{const b=document.createElement('button');b.className='ib sk';b.id=id;
    b.setAttribute('aria-label',back?'Back 10 seconds':'Forward 10 seconds');b.innerHTML=ICON(back)+(back?'-10':'+10');
    b.onclick=()=>P.seekBy(back?-10:10);return b};
  ctl.insertBefore(mk('pback10',true),$('#pplay'));
  ctl.insertBefore(mk('pfwd10',false),$('#pnext'));
}

/* ======================= audio lab ======================= */
const AL=Object.assign({spatial:false,speed:.12,depth:.85,width:1,mono:false,verb:0,wet:.3},P.LS.get('audiolab',{}));
const saveAL=()=>P.LS.set('audiolab',AL);
const VERBS=[['Off',0],['Room',.7],['Hall',1.9],['Cathedral',3.6]];
let ctx=null,g=null,armed=false,armWait=null;
function impulse(sec){
  const rate=ctx.sampleRate,n=Math.max(1,Math.floor(rate*sec)),buf=ctx.createBuffer(2,n,rate);
  for(let c=0;c<2;c++){const d=buf.getChannelData(c);for(let i=0;i<n;i++)d[i]=(Math.random()*2-1)*Math.pow(1-i/n,2.4)}
  return buf;
}
function buildGraph(){
  const AC=window.AudioContext||window.webkitAudioContext;ctx=new AC({latencyHint:'playback'});
  const src=ctx.createMediaElementSource(P.au);
  const split=ctx.createChannelSplitter(2),merge=ctx.createChannelMerger(2);
  // mid/side width: mid=(L+R)/2, side=(L-R)/2*width, L=mid+side, R=mid-side. Width 0 is a true mono downmix.
  const mid=ctx.createGain(),sideL=ctx.createGain(),sideR=ctx.createGain(),side=ctx.createGain(),sideInv=ctx.createGain();
  sideL.gain.value=.5;sideR.gain.value=-.5;mid.gain.value=1;sideInv.gain.value=-1;
  const hl=ctx.createGain(),hr=ctx.createGain();hl.gain.value=.5;hr.gain.value=.5;
  src.connect(split);split.connect(hl,0);split.connect(hr,1);hl.connect(mid);hr.connect(mid);
  split.connect(sideL,0);split.connect(sideR,1);sideL.connect(side);sideR.connect(side);
  mid.connect(merge,0,0);mid.connect(merge,0,1);side.connect(merge,0,0);side.connect(sideInv);sideInv.connect(merge,0,1);
  const pan=ctx.createStereoPanner(),lfo=ctx.createOscillator(),lfoGain=ctx.createGain();
  lfo.type='sine';lfo.connect(lfoGain);lfoGain.connect(pan.pan);lfo.start();
  merge.connect(pan);
  const dry=ctx.createGain(),wet=ctx.createGain(),conv=ctx.createConvolver(),bus=ctx.createGain();
  pan.connect(dry);dry.connect(bus);pan.connect(conv);conv.connect(wet);wet.connect(bus);bus.connect(ctx.destination);
  g={src,side,lfo,lfoGain,pan,dry,wet,conv,bus,out:bus,verbSec:-1};
}
function applyAL(){
  if(!g)return;const t=ctx.currentTime;
  g.side.gain.setTargetAtTime(AL.mono?0:AL.width,t,.03);
  g.lfo.frequency.setTargetAtTime(AL.speed,t,.05);
  g.lfoGain.gain.setTargetAtTime(AL.spatial?AL.depth:0,t,.05);
  if(!AL.spatial)g.pan.pan.setTargetAtTime(0,t,.05);
  const sec=VERBS[AL.verb][1];
  if(sec!==g.verbSec){g.verbSec=sec;if(sec>0)g.conv.buffer=impulse(sec)}
  g.wet.gain.setTargetAtTime(sec>0?AL.wet:0,t,.05);g.dry.gain.setTargetAtTime(sec>0?1-AL.wet*.35:1,t,.05);
}
const anyOn=()=>AL.spatial||AL.mono||AL.width!==1||AL.verb>0;
/* The audio graph can only read a stream that allows it (CORS). Reload the current stream once with that mode,
   and if the host refuses, say so and keep normal playback. */
function arm(){
  if(armed)return Promise.resolve(true);if(armWait)return armWait;
  const au=P.au;
  armWait=new Promise(res=>{
    const done=ok=>{armWait=null;if(ok){armed=true;try{buildGraph();applyAL()}catch(e){armed=false;ok=false;console.warn('audio lab',e)}}
      else{au.crossOrigin=null}res(ok)};
    if(!au.src||String(au.src).startsWith('data:')){au.crossOrigin='anonymous';done(true);return}
    const t=au.currentTime||0,was=!au.paused;au.crossOrigin='anonymous';
    let to=setTimeout(()=>fail(),9000);
    const ok=()=>{clearTimeout(to);au.removeEventListener('error',fail);try{au.currentTime=t}catch(e){}if(was)au.play().catch(()=>{});done(true)};
    function fail(){clearTimeout(to);au.removeEventListener('loadedmetadata',ok);
      // restore normal playback through the player's own fallback
      P.toast('Audio effects are not available for this song');au.crossOrigin=null;done(false);
}
    au.addEventListener('loadedmetadata',ok,{once:true});au.addEventListener('error',fail,{once:true});au.load();
  });
  return armWait;
}
async function setAL(k,v){
  AL[k]=v;saveAL();
  if(anyOn()&&!armed){const ok=await arm();if(!ok){AL.spatial=AL.mono=false;AL.width=1;AL.verb=0;saveAL();renderLab();return}}
  if(ctx&&ctx.state==='suspended')ctx.resume().catch(()=>{});applyAL();
}
// new song with effects on: the element needs CORS mode before its source is set
function prime(){if(anyOn()){P.au.crossOrigin='anonymous'}}

const NEWID='2026.12:audiolab';
function markSeen(){P.LS.set('seenNew',Object.assign(P.LS.get('seenNew',{}),{[NEWID]:1}));const d=$('#baudio .newdot');if(d)d.remove()}
function renderLab(){
  const sw=(id,on,label,sub)=>`<div class="arow"><span>${label}${sub?`<small>${sub}</small>`:''}</span><button class="sw" role="switch" aria-checked="${on}" aria-label="${label}" data-sw="${id}"></button></div>`;
  const rg=(id,min,max,step,val,label,fmt)=>`<div class="arow"><span>${label}</span><input type="range" min="${min}" max="${max}" step="${step}" value="${val}" data-rg="${id}" aria-label="${label}"><span class="val" data-v="${id}">${fmt(val)}</span></div>`;
  P.sheet(`<div class="alab"><h3>Audio lab</h3><p class="sub">Changes apply live while the song keeps playing.</p>
    ${sw('spatial',AL.spatial,'Spatial 8D','Sound circles around your head. Best with headphones')}
    ${rg('speed',.03,.5,.01,AL.speed,'Rotation speed',v=>(+v).toFixed(2)+' Hz')}
    ${rg('depth',.1,1,.05,AL.depth,'Rotation depth',v=>Math.round(v*100)+'%')}
    ${rg('width',0,2,.05,AL.width,'Stereo width',v=>Math.round(v*100)+'%')}
    ${sw('mono',AL.mono,'Mono audio','Mixes left and right into one channel')}
    <div class="arow stack"><span>Reverb</span><div class="achips">${VERBS.map((v,i)=>`<button class="chip${AL.verb===i?' on':''}" data-vb="${i}">${v[0]}</button>`).join('')}</div></div>
    ${rg('wet',0,1,.05,AL.wet,'Reverb amount',v=>Math.round(v*100)+'%')}
    <p class="note">${armed||anyOn()?'':'Effects switch on the first time you use one. '}They apply to songs played from the direct audio stream. A song that falls back to the YouTube player plays unchanged.</p></div>`);
  const sh=$('#sheet');
  sh.querySelectorAll('[data-sw]').forEach(b=>b.onclick=async()=>{const k=b.dataset.sw;await setAL(k,!AL[k]);renderLab()});
  sh.querySelectorAll('[data-rg]').forEach(r=>{r.oninput=()=>{const k=r.dataset.rg,v=+r.value;AL[k]=v;
      const o=sh.querySelector('[data-v="'+k+'"]');if(o)o.textContent=k==='speed'?v.toFixed(2)+' Hz':Math.round(v*100)+'%';
      if(armed)applyAL()};
    r.onchange=()=>setAL(r.dataset.rg,+r.value)});
  sh.querySelectorAll('[data-vb]').forEach(b=>b.onclick=async()=>{await setAL('verb',+b.dataset.vb);renderLab()});
}
function initLab(){
  const tools=$('.tools');if(!tools||$('#baudio'))return;
  const b=document.createElement('button');b.className='ib';b.id='baudio';b.title='Audio lab';b.setAttribute('aria-label','Audio lab');b.textContent='🎚';
  if(!P.LS.get('seenNew',{})[NEWID]){const d=document.createElement('span');d.className='newdot';b.appendChild(d)}
  b.onclick=()=>{markSeen();renderLab()};
  tools.insertBefore(b,$('#bsleep')||null);
  P.au.addEventListener('loadstart',prime);
  if(anyOn())prime();
}

/* ======================= keyboard (desktop) and media keys ======================= */
function initKeys(){
  addEventListener('keydown',e=>{
    const t=e.target;if(t&&(/^(INPUT|TEXTAREA|SELECT)$/.test(t.tagName)||t.isContentEditable))return;
    if(e.ctrlKey||e.metaKey||e.altKey)return;
    if(e.code==='Space'&&P.getCur()){e.preventDefault();P.toggle()}
    else if(e.key==='ArrowRight'&&P.getCur()){P.seekBy(10)}
    else if(e.key==='ArrowLeft'&&P.getCur()){P.seekBy(-10)}
  });
  if('mediaSession' in navigator){
    try{navigator.mediaSession.setActionHandler('seekbackward',d=>P.seekBy(-((d&&d.seekOffset)||10)));
        navigator.mediaSession.setActionHandler('seekforward',d=>P.seekBy((d&&d.seekOffset)||10))}catch(e){}
  }
}

P.lab={AL,get graph(){return g},get ctx(){return ctx},arm,setAL,refreshGlass,isChromium};
initPlay();initSeek();initLab();initNav();initGlass();initKeys();
})();
