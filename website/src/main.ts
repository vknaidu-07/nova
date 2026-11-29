import gsap from 'gsap';
import {ScrollTrigger} from 'gsap/ScrollTrigger';
import type {PhoneScene} from './phone';
import {WORLD_BEATS,clamp01} from './world-path';
gsap.registerPlugin(ScrollTrigger);
const $=<T extends Element=HTMLElement>(selector:string)=>document.querySelector<T>(selector)!;
const $$=<T extends Element=HTMLElement>(selector:string)=>[...document.querySelectorAll<T>(selector)];
const osMotion=matchMedia('(prefers-reduced-motion: reduce)');
let reduced=osMotion.matches,phone:PhoneScene|undefined,animationContext:gsap.Context|undefined;
let mediaContext:gsap.MatchMedia|undefined;
const motionButton=$<HTMLButtonElement>('#motion-toggle');
const modelState={assembly:.85,x:0,y:0,journey:0};
const experience=$('.experience');
const route=document.createElement('nav');route.className='world-route';route.setAttribute('aria-label','Explore NOVA in 3D');
const routeFill=document.createElement('span');routeFill.className='world-route-progress';routeFill.setAttribute('aria-hidden','true');route.append(routeFill);
const routeButtons=WORLD_BEATS.map((beat,i)=>{const button=document.createElement('button');button.type='button';button.setAttribute('aria-label',beat.label);button.dataset.worldBeat=String(i);const name=document.createElement('span');name.className='route-name';name.textContent=beat.label;const short=document.createElement('span');short.className='route-short';short.textContent=['Phone','Controls','Touch','Layout','Connect','Play'][i];short.setAttribute('aria-hidden','true');button.append(name,short);button.addEventListener('click',()=>{const start=experience.offsetTop,end=experience.offsetHeight-$('.experience-stage').offsetHeight;window.scrollTo({top:start+end*i/5,behavior:reduced?'instant':'smooth'})});route.append(button);return button});
$('.experience-stage').append(route);
let activeBeat=-1;
function syncWorld(){
  const p=modelState.journey;phone?.journey(p);
  const end=clamp01((p-.22)/.16),settle=end*end*(3-2*end);
  modelState.assembly=(.85+1.3*Math.sin(clamp01(p/.34)*Math.PI))*(1-settle);syncAssembly();
  routeFill.style.transform=`scaleX(${p})`;
  const beat=Math.min(5,Math.floor(p*5+.48));
  if(beat!==activeBeat){activeBeat=beat;experience.dataset.worldBeat=String(beat);routeButtons.forEach((button,i)=>{if(i===beat)button.setAttribute('aria-current','step');else button.removeAttribute('aria-current')});
    [$('.hero-copy'),$('.assembly-copy'),...$$('.world-copy')].forEach((copy,i)=>{copy.setAttribute('aria-hidden',String(i!==beat));if(copy!==$('.hero-copy'))(copy as HTMLElement).inert=i!==beat});
  }
}
let assembledLabel:boolean|undefined;
function syncAssembly(){
  phone?.assembly(modelState.assembly);
  const button=$<HTMLButtonElement>('#assembly-toggle'),assembled=modelState.assembly<.3;
  if(!button.disabled&&assembled!==assembledLabel){assembledLabel=assembled;button.setAttribute('aria-pressed',String(assembled));button.textContent=assembled?'Explode controls ↗':'Assemble controls ↗'}
}
let experienceTween:gsap.core.Timeline|undefined;
function animatePage(){
  mediaContext?.revert();
  animationContext?.revert();
  motionButton.setAttribute('aria-pressed',String(reduced));motionButton.setAttribute('aria-label',reduced?'Enable full animation':'Reduce animation');
  document.documentElement.dataset.motion=reduced?'reduced':'full';
  experience.classList.remove('scroll-world');
  modelState.journey=0;activeBeat=-1;syncWorld();
  modelState.assembly=reduced?0:.85;syncAssembly();
  if(reduced){gsap.set('.reveal,.headline-line,.hero-description,.hero-actions,.requirements',{clearProps:'all'});return}
  animationContext=gsap.context(()=>{
    gsap.from('.logo-line',{strokeDasharray:1,strokeDashoffset:1,duration:.95,ease:'power2.inOut'});
    gsap.from('.headline-line',{y:45,opacity:0,stagger:.09,duration:.9,ease:'power3.out',clearProps:'transform,opacity'});
    gsap.from('.hero-description,.hero-actions,.requirements',{y:15,opacity:0,stagger:.08,delay:.25,duration:.7,ease:'power2.out',clearProps:'transform,opacity'});
    const media=gsap.matchMedia();mediaContext=media;
    media.add('(min-height: 601px)',()=>{
      experience.classList.add('scroll-world');
      const frames=[$('.hero-copy'),$('.assembly-copy'),...$$('.world-copy')];
      experienceTween=gsap.timeline({scrollTrigger:{id:'nova-world',trigger:'.experience',start:'top top',end:'bottom bottom',scrub:.35,invalidateOnRefresh:true}})
        .to(modelState,{journey:1,duration:5,ease:'none',onUpdate:syncWorld},0);
      for(let i=1;i<frames.length;i++)experienceTween.to(frames[i-1],{autoAlpha:0,y:-24,duration:.2},i-.45).fromTo(frames[i],{autoAlpha:0,y:25},{autoAlpha:1,y:0,duration:.25},i-.23);
      return ()=>{experienceTween=undefined;experience.classList.remove('scroll-world');modelState.journey=0;syncWorld()}
    });
    $$('.reveal').forEach(el=>gsap.from(el,{y:30,opacity:0,duration:.75,ease:'power2.out',scrollTrigger:{trigger:el,start:'top 92%',once:true},clearProps:'transform,opacity'}));
    gsap.to('.blueprint-control',{x:()=>$('.layout-blueprint').clientWidth*.55,y:-120,ease:'none',scrollTrigger:{trigger:'.layout-blueprint',start:'top 80%',end:'bottom 45%',scrub:.6}});
    gsap.fromTo('.connection-beam span',{opacity:.2},{opacity:1,stagger:.12,duration:.5,scrollTrigger:{trigger:'.connection-scene',start:'top 75%',toggleActions:'play none none reverse'}});
    document.fonts.ready.then(()=>ScrollTrigger.refresh());
  });
}
animatePage();
motionButton.addEventListener('click',()=>{reduced=!reduced;animatePage()});
osMotion.addEventListener('change',()=>{reduced=osMotion.matches;animatePage()});

// WebGL is an enhancement; content, poster and downloads do not depend on it.
const load3d=()=>import('./phone').then(({createPhone})=>{
  try{phone=createPhone($('#phone-canvas'));phone.journey(modelState.journey);phone.assembly(modelState.assembly)}catch{experience.classList.add('world-unavailable');mediaContext?.revert();$('#assembly-toggle').textContent='Static product preview';$<HTMLButtonElement>('#assembly-toggle').disabled=true }
}).catch(()=>{experience.classList.add('world-unavailable');mediaContext?.revert();$<HTMLButtonElement>('#assembly-toggle').disabled=true});
if('requestIdleCallback' in window)window.requestIdleCallback(load3d,{timeout:1400});else setTimeout(load3d,250);
const updateTilt=()=>phone?.tilt(modelState.x,modelState.y);
const tiltX=gsap.quickTo(modelState,'x',{duration:.55,ease:'power2.out',onUpdate:updateTilt});
const tiltY=gsap.quickTo(modelState,'y',{duration:.55,ease:'power2.out',onUpdate:updateTilt});
$('.experience-stage').addEventListener('pointermove',event=>{const e=event as PointerEvent;if(reduced||e.pointerType!=='mouse')return;tiltX((e.clientX/innerWidth-.5)*.13);tiltY((e.clientY/innerHeight-.5)*.08)});
$('.experience-stage').addEventListener('pointerleave',()=>{tiltX(0);tiltY(0)});
$('#assembly-toggle').addEventListener('click',()=>{
  const target=modelState.assembly>.3?0:1;
  gsap.to(modelState,{assembly:target,duration:reduced?0:.75,ease:'power2.inOut',overwrite:'auto',onUpdate:syncAssembly});
});

const announce=(text:string)=>{$('#demo-output').textContent=text};
const gestureCleanups:(()=>void)[]=[];
// Direct pointer tracking: no tween or component render between finger and control.
$$<HTMLButtonElement>('.joystick').forEach(stick=>{
  const cap=stick.querySelector<HTMLElement>('.stick-cap')!;let pointer:number|null=null,startX=0,startY=0;
  const place=(x:number,y:number)=>{cap.style.transform=`translate(${x}px,${y}px)`};
  const reset=()=>{pointer=null;gsap.to(cap,{x:0,y:0,duration:reduced?.08:.45,ease:reduced?'none':'elastic.out(1,.55)',overwrite:true})};
  stick.addEventListener('pointerdown',e=>{if(e.button!==0)return;pointer=e.pointerId;startX=e.clientX;startY=e.clientY;gsap.killTweensOf(cap);gsap.set(cap,{clearProps:'transform'});stick.setPointerCapture(e.pointerId)});
  stick.addEventListener('pointermove',e=>{if(e.pointerId!==pointer)return;const dx=e.clientX-startX,dy=e.clientY-startY,r=stick.clientWidth*.27,dist=Math.hypot(dx,dy)||1;place(dx*Math.min(1,r/dist),dy*Math.min(1,r/dist))});
  stick.addEventListener('pointerup',e=>{if(e.pointerId===pointer)reset()});stick.addEventListener('pointercancel',reset);stick.addEventListener('lostpointercapture',()=>{if(pointer!==null)reset()});
  stick.addEventListener('keydown',e=>{const dir:Record<string,[number,number]>={ArrowUp:[0,-15],ArrowDown:[0,15],ArrowLeft:[-15,0],ArrowRight:[15,0]};if(dir[e.key]){e.preventDefault();gsap.killTweensOf(cap);place(...dir[e.key]);announce(`${stick.classList.contains('joystick-left')?'Move':'Look'}: ${e.key.replace('Arrow','').toLowerCase()}`)}});
  stick.addEventListener('keyup',e=>{if(e.key.startsWith('Arrow'))reset()});stick.addEventListener('blur',reset);gestureCleanups.push(()=>{place(0,0);pointer=null});
});
$$<HTMLButtonElement>('[data-input]').forEach(button=>{
  const press=()=>{button.classList.add('pressed');announce(`${button.dataset.input} pressed. Preview only.`)};
  const release=()=>button.classList.remove('pressed');
  button.addEventListener('pointerdown',e=>{if(e.button!==0)return;button.setPointerCapture(e.pointerId);press()});
  for(const type of ['pointerup','pointercancel','lostpointercapture','blur'])button.addEventListener(type,release);
  button.addEventListener('keydown',e=>{if(e.key===' '||e.key==='Enter')press()});button.addEventListener('keyup',release);
});
for(const rowText of ['QWERTYUIOP','ASDFGHJKL','ZXCVBNM']){
  const row=document.createElement('div');row.className='key-row';
  for(const key of rowText){const button=document.createElement('button');button.type='button';button.textContent=key;button.setAttribute('aria-label',`Preview key ${key}`);button.addEventListener('click',()=>announce(`Key ${key} pressed. Preview only.`));row.append(button)}
  $('#preview-keyboard').append(row);
}
const spaceRow=document.createElement('div');spaceRow.className='key-row';const space=document.createElement('button');space.className='space-key';space.textContent='SPACE';space.addEventListener('click',()=>announce('Space pressed. Preview only.'));spaceRow.append(space);$('#preview-keyboard').append(spaceRow);
$$<HTMLButtonElement>('[role=tab]').forEach(tab=>{
  function activate(){gestureCleanups.forEach(fn=>fn());$$('[role=tab]').forEach(t=>{const selected=t===tab;t.setAttribute('aria-selected',String(selected));t.setAttribute('tabindex',selected?'0':'-1')});$<HTMLElement>('#panel-controller').hidden=tab.dataset.mode!=='controller';$<HTMLElement>('#panel-touchpad').hidden=tab.dataset.mode!=='touchpad';announce(`${tab.textContent} preview ready.`)}
  tab.addEventListener('click',activate);tab.addEventListener('keydown',e=>{if(['ArrowLeft','ArrowRight','Home','End'].includes(e.key)){e.preventDefault();const tabs=$$<HTMLButtonElement>('[role=tab]');const next=e.key==='Home'?tabs[0]:e.key==='End'?tabs[1]:tabs.find(t=>t!==tab)!;next.click();next.focus()}});
});
$$<HTMLButtonElement>('#mini-pad,#large-pad').forEach(pad=>{
  const cursor=pad.querySelector<HTMLElement>('.pad-cursor')!;let pointer:number|null=null,x=0,y=0,previousX=0,previousY=0;
  const move=(dx:number,dy:number)=>{x=Math.max(-pad.clientWidth*.4,Math.min(pad.clientWidth*.4,x+dx));y=Math.max(-pad.clientHeight*.25,Math.min(pad.clientHeight*.4,y+dy));cursor.style.transform=`translate(${x}px,${y}px)`};
  pad.addEventListener('pointerdown',e=>{if(e.button!==0)return;pointer=e.pointerId;previousX=e.clientX;previousY=e.clientY;pad.setPointerCapture(pointer);announce('Touchpad active. Move your finger or pointer.')});
  pad.addEventListener('pointermove',e=>{if(pointer!==e.pointerId)return;move(e.clientX-previousX,e.clientY-previousY);previousX=e.clientX;previousY=e.clientY});
  for(const type of ['pointerup','pointercancel','lostpointercapture','blur'])pad.addEventListener(type,()=>{pointer=null});
  pad.addEventListener('keydown',e=>{const dirs:Record<string,[number,number]>={ArrowUp:[0,-6],ArrowDown:[0,6],ArrowLeft:[-6,0],ArrowRight:[6,0]};if(dirs[e.key]){e.preventDefault();move(...dirs[e.key]);announce(`Touchpad cursor moved ${e.key.replace('Arrow','').toLowerCase()}`)}});
  gestureCleanups.push(()=>{pointer=null;x=0;y=0;move(0,0)});
});
const sizeInput=$<HTMLInputElement>('#button-size');sizeInput.addEventListener('input',()=>{$('#size-value').textContent=`${sizeInput.value}%`;$$<HTMLElement>('.face').forEach(el=>{el.style.scale=String(Number(sizeInput.value)/100)})});
$('#reset-preview').addEventListener('click',()=>{gestureCleanups.forEach(fn=>fn());sizeInput.value='100';sizeInput.dispatchEvent(new Event('input'));$$('.pressed').forEach(e=>e.classList.remove('pressed'));announce('Preview reset. Make it yours again.')});
window.addEventListener('blur',()=>{gestureCleanups.forEach(fn=>fn());$$('.pressed').forEach(e=>e.classList.remove('pressed'))});

const steps=["Install the Android app on your phone and the Windows companion on your PC. You need both.","Connect your phone and Windows PC to the same Wi-Fi network. No USB cable is needed for normal use.","Open Connect in NOVA on your phone, then scan the QR invitation displayed by your Windows companion.","Approve the phone's pairing request in the Windows companion. You decide which device can connect.","Choose a layout on your phone, enable input on the PC, then focus your game. You're ready to play."];
$$<HTMLButtonElement>('[data-step]').forEach(button=>button.addEventListener('click',()=>{$$('[data-step]').forEach(el=>el.setAttribute('aria-pressed',String(el===button)));$('#setup-description').textContent=steps[Number(button.dataset.step)]}));
const platform=/android/i.test(navigator.userAgent)?'android':/windows/i.test(navigator.userAgent)?'windows':null;
if(platform)$(`[data-platform=${platform}]`).classList.add('is-platform');
fetch('/downloads/download-info.json').then(r=>{if(!r.ok)throw Error();return r.json()}).then(info=>{$('#android-version').textContent=info.version;$('#apk-size').textContent=`${(info.files['NOVA.apk'].bytes/1e6).toFixed(1)} MB`}).catch(()=>{$('#android-version').textContent='See release metadata'});
fetch('/downloads/windows-download-info.json').then(r=>{if(!r.ok)throw Error();return r.json()}).then(info=>{$('#windows-version').textContent=info.version;$('#windows-size').textContent=`${(info.files[info.installer].bytes/1e6).toFixed(1)} MB`}).catch(()=>{$('#windows-version').textContent='See release metadata'});
if(import.meta.hot)import.meta.hot.dispose(()=>{phone?.dispose();mediaContext?.revert();animationContext?.revert();ScrollTrigger.getAll().forEach(trigger=>trigger.kill())});
