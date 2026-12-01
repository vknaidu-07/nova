import {readFileSync,writeFileSync,existsSync,mkdirSync} from 'node:fs';
import {resolve} from 'node:path';
import {createHash} from 'node:crypto';
export function preparePresetCatalog(directory){
 const definitions=[
  {id:'minecraft',file:'minecraft.nova.json',title:'Minecraft',description:'Keyboard and mouse controls for building and exploring. Adjust bindings to your edition and preferences.'},
  {id:'ps5-style',file:'ps5-style.nova.json',title:'PS5-style controller',description:'A familiar two-stick layout with circular buttons, triggers and a touchpad. Uses keyboard and mouse bindings; native PS5 hardware features are not emulated.'},
 ];
 const target=resolve(directory,'presets');mkdirSync(target,{recursive:true});
 const presets=definitions.map(p=>{
  const data=readFileSync(resolve(target,p.file)),sha256=createHash('sha256').update(data).digest('hex');
  const file=`${p.id}-${sha256}.nova.json`,path=resolve(target,file);
  if(existsSync(path)&&createHash('sha256').update(readFileSync(path)).digest('hex')!==sha256)throw Error('Immutable preset replacement rejected');
  writeFileSync(path,data);
  return {id:p.id,title:p.title,description:p.description,output:'keyboardMouse',minAppCode:8,url:`https://nova-vknaidu-07s-projects.vercel.app/downloads/presets/${file}`,sha256,bytes:data.length};
 });
 writeFileSync(resolve(target,'catalog.json'),JSON.stringify({schemaVersion:1,presets},null,2)+'\n');
}
export function verifyPresetCatalog(directory){
 const catalog=JSON.parse(readFileSync(resolve(directory,'presets/catalog.json'),'utf8'));
 if(catalog.schemaVersion!==1||catalog.presets.length>64||new Set(catalog.presets.map(p=>p.id)).size!==catalog.presets.length)throw Error('Invalid preset catalog');
 for(const p of catalog.presets){
  const url=new URL(p.url),name=url.pathname.split('/').at(-1);
  if(url.origin!=='https://nova-vknaidu-07s-projects.vercel.app'||!url.pathname.startsWith('/downloads/presets/')||!/^[-a-z0-9]+-[0-9a-f]{64}\.nova\.json$/.test(name))throw Error('Invalid preset URL');
  const data=readFileSync(resolve(directory,'presets',name));
  if(data.length!==p.bytes||createHash('sha256').update(data).digest('hex')!==p.sha256)throw Error(`Preset verification failed: ${p.id}`);
 }
}
