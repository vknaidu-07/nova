import assert from 'node:assert/strict';
import {mkdirSync,readFileSync,writeFileSync} from 'node:fs';
import {resolve} from 'node:path';

export const CURRENT_ORIGIN='https://novacontroller.vercel.app';
export const LEGACY_ORIGIN='https://nova-vknaidu-07s-projects.vercel.app';
const feeds=[['latest.json','apkUrl'],['windows-latest.json','installerUrl']];
const read=(directory,name)=>JSON.parse(readFileSync(resolve(directory,name),'utf8'));
const write=(directory,name,value)=>writeFileSync(resolve(directory,name),JSON.stringify(value,null,2)+'\n');
function address(value,origin){
 const url=new URL(value);
 assert.equal(url.origin,origin,'Unexpected release origin');
 assert.ok(url.pathname.startsWith('/downloads/')&&!url.username&&!url.password&&!url.search&&!url.hash,'Unexpected release address');
 return url;
}
export function prepareLegacyDownloads(directory){
 mkdirSync(resolve(directory,'compat'),{recursive:true});
 mkdirSync(resolve(directory,'current'),{recursive:true});
 for(const [name,key] of feeds){
  const current=read(directory,name),url=address(current[key],CURRENT_ORIGIN);
  write(directory,`current/${name}`,current);
  write(directory,`compat/${name}`,{...current,[key]:LEGACY_ORIGIN+url.pathname});
 }
 const current=read(directory,'presets/catalog.json');
 write(directory,'current/presets-catalog.json',current);
 write(directory,'compat/presets-catalog.json',{...current,presets:current.presets.map(p=>({...p,url:LEGACY_ORIGIN+address(p.url,CURRENT_ORIGIN).pathname}))});
}
export function verifyLegacyDownloads(directory,configPath='vercel.json'){
 const routes=JSON.parse(readFileSync(configPath,'utf8')).rewrites;
 for(const [source,destination] of [['/downloads/latest.json','/downloads/compat/latest.json'],['/downloads/windows-latest.json','/downloads/compat/windows-latest.json'],['/downloads/presets/catalog.json','/downloads/compat/presets-catalog.json']]){
  const rule=routes.find(r=>r.source===source&&r.destination===destination);
  assert.ok(rule?.has?.some(h=>h.type==='host'&&new RegExp(h.value).test(new URL(LEGACY_ORIGIN).hostname)&&!new RegExp(h.value).test(new URL(CURRENT_ORIGIN).hostname)),'Legacy feed must be scoped to the old host');
  assert.ok(routes.some(r=>r.source===source&&r.destination===destination.replace('/compat/','/current/')&&!r.has),'Canonical feed fallback is missing');
 }
 for(const [name,key] of feeds){
  const current=read(directory,name),legacy=read(directory,`compat/${name}`);
  assert.deepEqual(read(directory,`current/${name}`),current,'Canonical distribution copy is stale');
  const currentUrl=address(current[key],CURRENT_ORIGIN),legacyUrl=address(legacy[key],LEGACY_ORIGIN);
  assert.equal(currentUrl.pathname,legacyUrl.pathname);
  assert.deepEqual({...legacy,[key]:current[key]},current,'Legacy update metadata must describe the same verified installer');
 }
 const current=read(directory,'presets/catalog.json'),legacy=read(directory,'compat/presets-catalog.json');
 assert.deepEqual(read(directory,'current/presets-catalog.json'),current);
 assert.deepEqual({...legacy,presets:legacy.presets.map(p=>({...p,url:CURRENT_ORIGIN+address(p.url,LEGACY_ORIGIN).pathname}))},current,'Legacy catalog must retain identical preset metadata and file hashes');
}
