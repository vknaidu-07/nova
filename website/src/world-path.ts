export const WORLD_BEATS = [
  {label:'The phone',eyebrow:'YOUR NEXT CONTROLLER',title:'Your phone. Reimagined for play.',body:'Android and Windows. Two devices. A whole new connection.'},
  {label:'The controls',eyebrow:'EVERY CONTROL, IN YOUR HANDS',title:'A controller. Made by you.',body:'Move through the layers. Then put everything in its right place.'},
  {label:'The touch',eyebrow:'A LITTLE SPACE. A LOT OF CONTROL.',title:'A new way to move.',body:'A touchpad. A keyboard. Your familiar shortcuts, within reach.'},
  {label:'Your layout',eyebrow:'NO TWO PLAYERS ALIKE',title:'Follow your own rules.',body:'Move a button. Change its size. Make room for the way you play.'},
  {label:'The connection',eyebrow:'TWO DEVICES. ONE CONNECTION.',title:'From your hands. To your PC.',body:'Same Wi-Fi. Scan the QR invitation. Approve your phone. Play.'},
  {label:'Start playing',eyebrow:'THE WORLD IS YOURS TO CONTROL',title:'Install both. Start playing.',body:'Get the Android app and the Windows companion. You need both.'}
] as const;

type Vec3=[number,number,number];
const positions:Vec3[]=[[0,0,1],[.7,1.4,.74],[.2,.95,.36],[3.8,.7,.39],[10,2.5,.88],[4.5,4.7,1.95]];
const targets:Vec3[]=[[0,0,0],[0,.2,.2],[0,.62,.2],[2.7,.38,.25],[8.6,.3,-2.5],[4.2,-.15,-1.5]];
export function clamp01(value:number){return Math.max(0,Math.min(1,value))}
// Cardinal cubic with shared tangents: continuous position AND velocity at every join.
function spline(points:Vec3[],progress:number):Vec3 {
  const s=clamp01(progress)*(points.length-1),i=Math.min(points.length-2,Math.floor(s)),t=s-i;
  const a=points[Math.max(0,i-1)],b=points[i],c=points[i+1],d=points[Math.min(points.length-1,i+2)];
  return b.map((v,k)=>.5*((2*v)+(-a[k]+c[k])*t+(2*a[k]-5*v+4*c[k]-d[k])*t*t+(-a[k]+3*v-3*c[k]+d[k])*t*t*t)) as Vec3;
}
export function sampleJourney(progress:number,framingDistance:number){
  const p=clamp01(progress),segment=p*5,local=segment-Math.floor(segment);
  // A slight mid-scene linger; endpoint speeds match, so reversing remains seamless.
  const paced=(Math.floor(segment)+local+.28*Math.sin(local*2*Math.PI)/(2*Math.PI))/5;
  const camera=spline(positions,paced);camera[2]*=framingDistance;
  return {camera,target:spline(targets,paced),progress:p,beat:Math.min(5,Math.floor(p*5+.48))};
}
