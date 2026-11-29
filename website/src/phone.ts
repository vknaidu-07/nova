import * as THREE from 'three';
import {RoomEnvironment} from 'three/addons/environments/RoomEnvironment.js';
import {sampleJourney,clamp01} from './world-path';

export interface PhoneScene {assembly:(value:number)=>void;journey:(value:number)=>void;tilt:(x:number,y:number)=>void;dispose:()=>void}

export function createPhone(host:HTMLElement):PhoneScene {
  const scene=new THREE.Scene();
  const camera=new THREE.PerspectiveCamera(35,1,.1,100);
  const renderer=new THREE.WebGLRenderer({alpha:true,antialias:true,powerPreference:'low-power'});
  renderer.setPixelRatio(Math.min(devicePixelRatio,innerWidth<760?1.25:1.6));
  renderer.setClearColor(0,0);renderer.outputColorSpace=THREE.SRGBColorSpace;
  renderer.toneMapping=THREE.ACESFilmicToneMapping;renderer.toneMappingExposure=.9;
  host.append(renderer.domElement);
  const pmrem=new THREE.PMREMGenerator(renderer),room=new RoomEnvironment();
  const environment=pmrem.fromScene(room,.04);scene.environment=environment.texture;
  room.dispose();pmrem.dispose();
  scene.add(new THREE.AmbientLight(0xffffff,.8));
  const key=new THREE.DirectionalLight(0xe9e4ff,4);key.position.set(-3,6,6);scene.add(key);
  const red=new THREE.PointLight(0xff315c,75,20);red.position.set(3,-3,3);scene.add(red);
  const rim=new THREE.DirectionalLight(0xffffff,2);rim.position.set(7,2,-2);scene.add(rim);
  const phone=new THREE.Group();scene.add(phone);
  const materials:THREE.Material[]=[];const textures:THREE.Texture[]=[];
  function metal(color:number,roughness=.3,metalness=.7){const m=new THREE.MeshStandardMaterial({color,roughness,metalness});materials.push(m);return m}
  const frame=metal(0x45444a,.22,.95),black=metal(0x08080c,.36,.45),dark=metal(0x17151c,.42,.45),edge=metal(0x88364d,.26,.75);
  function box(w:number,h:number,d:number,r:number,mat:THREE.Material,parent:THREE.Object3D,x=0,y=0,z=0){
    // Radius follows the display outline rather than being limited by phone thickness.
    r=Math.min(r,w/2,h/2);const shape=new THREE.Shape(),l=-w/2,b=-h/2;
    shape.moveTo(l+r,b);shape.lineTo(l+w-r,b);shape.quadraticCurveTo(l+w,b,l+w,b+r);shape.lineTo(l+w,b+h-r);shape.quadraticCurveTo(l+w,b+h,l+w-r,b+h);shape.lineTo(l+r,b+h);shape.quadraticCurveTo(l,b+h,l,b+h-r);shape.lineTo(l,b+r);shape.quadraticCurveTo(l,b,l+r,b);
    const bevel=Math.min(.008,d/5),geometry=new THREE.ExtrudeGeometry(shape,{depth:d-2*bevel,bevelEnabled:true,bevelThickness:bevel,bevelSize:bevel,bevelSegments:2,curveSegments:8});geometry.translate(0,0,-d/2+bevel);
    const vertices=geometry.getAttribute('position'),uv=geometry.getAttribute('uv');
    for(let i=0;i<vertices.count;i++)uv.setXY(i,vertices.getX(i)/w+.5,vertices.getY(i)/h+.5);
    const mesh=new THREE.Mesh(geometry,mat);mesh.position.set(x,y,z);parent.add(mesh);return mesh
  }
  box(7.7,3.66,.27,.25,frame,phone);box(7.63,3.59,.285,.24,black,phone);
  // Independently modeled frame, display, camera, ports and hardware keys.
  const screenCanvas=document.createElement('canvas');screenCanvas.width=1536;screenCanvas.height=700;
  const ctx=screenCanvas.getContext('2d')!;
  const grad=ctx.createLinearGradient(0,0,1536,700);grad.addColorStop(0,'#17151c');grad.addColorStop(.6,'#0d0c12');grad.addColorStop(1,'#1c1017');ctx.fillStyle=grad;ctx.fillRect(0,0,1536,700);
  ctx.strokeStyle='#524452';ctx.lineWidth=1;ctx.strokeRect(40,100,1456,1);
  ctx.font='bold 21px Arial';ctx.fillStyle='#d3c6d9';ctx.fillText('NOVA',65,60);ctx.font='12px Arial';ctx.fillStyle='#99859e';ctx.fillText('YOUR CONTROLS. CONNECTED.',620,60);ctx.fillText('•••',1410,60);
  ctx.font='12px Arial';ctx.fillStyle='#ad8a9e';ctx.fillText('MOVE',454,644);ctx.fillText('LOOK',998,644);
  for(const [x,y] of [[460,505],[1020,505]]){ctx.beginPath();ctx.arc(x,y,105,0,Math.PI*2);ctx.strokeStyle='#743b55';ctx.lineWidth=2;ctx.stroke()}
  const screenTexture=new THREE.CanvasTexture(screenCanvas);screenTexture.colorSpace=THREE.SRGBColorSpace;textures.push(screenTexture);
  const screenMaterial=new THREE.MeshBasicMaterial({map:screenTexture});materials.push(screenMaterial);
  box(7.4,3.34,.03,.2,screenMaterial,phone,0,0,.156);
  const lens=new THREE.Mesh(new THREE.CircleGeometry(.047,20),black);lens.position.set(-3.57,0,.18);phone.add(lens);
  box(.045,.5,.11,.018,frame,phone,-3.86,.55,0);box(.045,.22,.11,.018,frame,phone,3.86,.8,0);
  box(.55,.04,.08,.015,black,phone,0,-1.837,0);
  const controls:THREE.Group[]=[];
  function control(x:number,y:number){const g=new THREE.Group();g.position.set(x,y,.26);phone.add(g);controls.push(g);return g}
  function label(text:string,size:number,parent:THREE.Object3D,z:number,color='#ded0e1'){
    const canvas=document.createElement('canvas');canvas.width=256;canvas.height=128;
    const c=canvas.getContext('2d')!;c.fillStyle=color;c.font=`500 ${text.length>5?32:52}px Arial`;c.textAlign='center';c.textBaseline='middle';c.fillText(text,128,64);
    const tex=new THREE.CanvasTexture(canvas);tex.colorSpace=THREE.SRGBColorSpace;textures.push(tex);
    const mat=new THREE.MeshBasicMaterial({map:tex,transparent:true,depthWrite:false});materials.push(mat);
    const p=new THREE.Mesh(new THREE.PlaneGeometry(size,size/2),mat);p.position.z=z;parent.add(p)
  }
  function disc(radius:number,depth:number,mat:THREE.Material,parent:THREE.Object3D,z=0){const mesh=new THREE.Mesh(new THREE.CylinderGeometry(radius,radius,depth,48),mat);mesh.rotation.x=Math.PI/2;mesh.position.z=z;parent.add(mesh);return mesh}
  for(const x of [-1.45,1.25]) {
    const g=control(x,-.8);disc(.58,.055,edge,g);disc(.54,.1,black,g,.05);disc(.43,.12,dark,g,.14);
    const ring=new THREE.Mesh(new THREE.TorusGeometry(.43,.012,8,56),frame);ring.position.z=.21;g.add(ring);disc(.3,.11,dark,g,.23);
    const cap=new THREE.Mesh(new THREE.TorusGeometry(.24,.007,5,40),frame);cap.position.z=.29;g.add(cap)
  }
  const pad=control(0,.6);box(2.08,.94,.055,.09,dark,pad);box(2.02,.88,.008,.08,black,pad,0,0,.033);label('TOUCHPAD',1,pad,.042,'#b7a6ba');
  let editableButton:THREE.Group|undefined;
  for(const [text,x,y] of [['Y',2.65,.9],['X',2.13,.38],['B',3.17,.38],['A',2.65,-.15]] as const){const g=control(x,y);if(text==='B')editableButton=g;disc(.27,.09,text==='B'?edge:dark,g);label(text,.45,g,.051,text==='B'?'#ffb5c8':'#dfd4e4')}
  for(const [text,x,y] of [['↑',-2.7,.65],['←',-3.03,.3],['→',-2.37,.3],['↓',-2.7,-.05]] as const){const g=control(x,y);box(.35,.37,.07,.04,dark,g);label(text,.35,g,.041)}
  for(const [text,x] of [['L2',-2.65],['R2',2.65]] as const){const g=control(x,1.35);box(1.06,.25,.065,.06,dark,g);label(text,.35,g,.041)}
  label('N',.25,phone,.2); // central home mark, not the website logo
  // The PC lives in the SAME world: one camera travels between objects, no cuts.
  const laptop=new THREE.Group();laptop.position.set(9,-.2,-3);laptop.rotation.y=-.13;scene.add(laptop);
  box(7.3,4.25,.18,.17,frame,laptop,0,.75,0);
  const display=document.createElement('canvas');display.width=1400;display.height=800;const dc=display.getContext('2d')!;
  dc.fillStyle='#111017';dc.fillRect(0,0,1400,800);dc.strokeStyle='#ec4968';dc.lineWidth=6;
  dc.beginPath();dc.moveTo(54,50);dc.bezierCurveTo(39,38,25,50,22,64);dc.lineTo(12,101);dc.bezierCurveTo(9,115,22,119,31,110);dc.lineTo(50,93);dc.lineTo(83,93);dc.lineTo(102,110);dc.bezierCurveTo(113,119,125,114,122,101);dc.lineTo(112,64);dc.bezierCurveTo(108,49,94,38,80,50);dc.closePath();dc.stroke();
  dc.font='bold 40px Arial';dc.fillStyle='#f1e9f4';dc.fillText('NOVA',152,91);dc.font='18px Arial';dc.fillStyle='#b8a9c4';dc.fillText('WINDOWS COMPANION',980,85);
  dc.fillStyle='#211a29';dc.beginPath();dc.roundRect(440,210,520,380,30);dc.fill();dc.strokeStyle='#c65678';dc.lineWidth=3;dc.strokeRect(480,250,440,300);
  dc.textAlign='center';dc.font='bold 48px Arial';dc.fillStyle='#f1e8f5';dc.fillText('Demo QR',700,405);dc.font='24px Arial';dc.fillStyle='#b8a9c4';dc.fillText('Scan with NOVA. Approve your phone.',700,470);dc.font='18px Arial';dc.fillText('SAME WI-FI. NO USB FOR NORMAL USE.',700,700);
  const displayTexture=new THREE.CanvasTexture(display);displayTexture.colorSpace=THREE.SRGBColorSpace;textures.push(displayTexture);
  const displayMat=new THREE.MeshBasicMaterial({map:displayTexture});materials.push(displayMat);
  box(7.05,4,.02,.12,displayMat,laptop,0,.75,.11);
  const base=box(7.8,3.35,.14,.18,frame,laptop,0,-1.43,1.55);base.rotation.x=-Math.PI/2;
  const keyboard=new THREE.Group();keyboard.position.set(0,-1.33,1.12);keyboard.rotation.x=-Math.PI/2;laptop.add(keyboard);
  for(let row=0;row<4;row++)for(let col=0;col<13;col++)box(.4,.24,.02,.025,black,keyboard,(col-6)*.48,(row-1.5)*.33,0);
  const laptopPad=box(2.3,.7,.018,.06,black,laptop,0,-1.34,2.6);laptopPad.rotation.x=-Math.PI/2;
  const laptopMaterials=new Map<string,THREE.Material>();
  laptop.traverse(object=>{if(object instanceof THREE.Mesh){const original=object.material as THREE.Material;let own=laptopMaterials.get(original.uuid);if(!own){own=original.clone();own.transparent=true;own.opacity=0;laptopMaterials.set(original.uuid,own);materials.push(own)}object.material=own}});
  const connectionCurve=new THREE.CubicBezierCurve3(new THREE.Vector3(3,-.1,-.2),new THREE.Vector3(4.7,2,-1),new THREE.Vector3(6.2,1,-2.5),new THREE.Vector3(7.8,.5,-2.8));
  const trailMat=new THREE.MeshBasicMaterial({color:0xe9486a,transparent:true,opacity:.32});materials.push(trailMat);
  const trail=new THREE.Mesh(new THREE.TubeGeometry(connectionCurve,44,.014,5,false),trailMat);scene.add(trail);
  const pulses=Array.from({length:3},()=>{const m=new THREE.Mesh(new THREE.SphereGeometry(.045,10,6),edge);scene.add(m);return m});
  const groundMat=new THREE.MeshBasicMaterial({color:0x723c57,transparent:true,opacity:.09});materials.push(groundMat);
  const orbit=new THREE.Mesh(new THREE.TorusGeometry(10,.009,4,100),groundMat);orbit.rotation.x=Math.PI/2;orbit.position.set(4,-2,-1);scene.add(orbit);
  const state={assembly:.85,tiltX:0,tiltY:0,journey:0};let frameId=0,visible=true,disposed=false,framingDistance=13;
  function draw(){frameId=0;if(disposed||!visible||document.hidden)return;
    phone.rotation.set(.32+state.tiltY,-.31+state.tiltX,-.14+.10*(1-state.assembly));
    controls.forEach((g,i)=>{g.position.z=.24+state.assembly*(.4+(i%4)*.1)});
    const shot=sampleJourney(state.journey,framingDistance);camera.position.set(...shot.camera);camera.lookAt(...shot.target);
    const lift=Math.sin(clamp01((state.journey-.45)/.3)*Math.PI);
    if(editableButton){editableButton.position.x=3.17-.45*lift;editableButton.position.y=.38+.72*lift;editableButton.position.z+=lift*.65;editableButton.scale.setScalar(1+.25*lift)}
    const approach=clamp01((state.journey-.18)/.22),presence=approach*approach*(3-2*approach);
    laptop.visible=presence>0;laptopMaterials.forEach(material=>{material.opacity=presence;material.depthWrite=presence>.98});
    trailMat.opacity=.32*clamp01((state.journey-.58)/.16);groundMat.opacity=.09*clamp01((state.journey-.15)/.2);
    trail.visible=state.journey>.58;orbit.visible=state.journey>.15;
    pulses.forEach((pulse,i)=>{pulse.visible=trail.visible;const v=connectionCurve.getPoint((state.journey*2+i/3)%1);pulse.position.copy(v)});
    renderer.render(scene,camera);
  }
  function invalidate(){if(!frameId&&!disposed&&visible&&!document.hidden)frameId=requestAnimationFrame(draw)}
  const resize=new ResizeObserver(()=>{const {width,height}=host.getBoundingClientRect();if(!width||!height)return;
    const cinematic=!!host.closest('.scroll-world')&&innerWidth>760;
    camera.aspect=width/height;framingDistance=Math.max(7.6/(2*Math.tan(35*Math.PI/360)*camera.aspect)*1.3/(cinematic?.61:1),8.4);
    if(cinematic)camera.setViewOffset(width,height,-width*.19,0,width,height);else camera.clearViewOffset();
    camera.updateProjectionMatrix();renderer.setSize(width,height,false);invalidate()});resize.observe(host);
  const observer=new IntersectionObserver(([entry])=>{visible=entry.isIntersecting;if(visible)invalidate()},{rootMargin:'100px'});observer.observe(host);
  const onVisibility=()=>{if(!document.hidden)invalidate()};document.addEventListener('visibilitychange',onVisibility);
  renderer.domElement.addEventListener('webglcontextlost',(event)=>{event.preventDefault();host.parentElement?.classList.remove('loaded')});
  renderer.domElement.addEventListener('webglcontextrestored',()=>{host.parentElement?.classList.add('loaded');invalidate()});
  host.parentElement?.classList.add('loaded');invalidate();
  return {assembly(value){state.assembly=value;invalidate()},journey(value){state.journey=clamp01(value);invalidate()},tilt(x,y){state.tiltX=x;state.tiltY=y;invalidate()},dispose(){disposed=true;cancelAnimationFrame(frameId);resize.disconnect();observer.disconnect();document.removeEventListener('visibilitychange',onVisibility);scene.traverse(o=>{if(o instanceof THREE.Mesh)o.geometry.dispose()});materials.forEach(m=>m.dispose());textures.forEach(t=>t.dispose());environment.dispose();renderer.dispose();renderer.domElement.remove()}};
}
