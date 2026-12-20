import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {readFileSync} from 'node:fs';
import {CURRENT_ORIGIN,LEGACY_ORIGIN} from './legacy-downloads.mjs';

const read=name=>JSON.parse(readFileSync(`public/downloads/${name}`,'utf8'));
const releases=read('releases.json'),android=read('latest.json'),windows=read('windows-latest.json');
const base=process.env.NOVA_SITE_URL||CURRENT_ORIGIN;
const targets=[{base,origin:CURRENT_ORIGIN}];
if(new URL(base).origin===CURRENT_ORIGIN)targets.push({base:LEGACY_ORIGIN,origin:LEGACY_ORIGIN});
async function request(base,path,method='GET'){
 const response=await fetch(new URL(path,base),{method,redirect:'manual',signal:AbortSignal.timeout(90000)});
 assert.equal(response.status,200,`${method} ${base}${path} must return 200 without redirects`);return response;
}
async function json(base,path){
 // Vite preview serves the built files, not Vercel's host-conditioned routing.
 if(![CURRENT_ORIGIN,LEGACY_ORIGIN].includes(new URL(base).origin))path=path==='/downloads/presets/catalog.json'?'/downloads/current/presets-catalog.json':path.replace('/downloads/','/downloads/current/');
 const response=await request(base,path);
 assert.match(response.headers.get('content-type')||'',/application\/json/);
 if([CURRENT_ORIGIN,LEGACY_ORIGIN].includes(new URL(base).origin))assert.match(response.headers.get('cache-control')||'',/no-store/);
 return response.json();
}
async function binary(base,path,expected){
 const response=await request(base,path),hash=createHash('sha256');let size=0;
 for await(const chunk of response.body){size+=chunk.length;assert.ok(size<=expected.bytes,'Download exceeds its declared size');hash.update(chunk);}
 assert.equal(size,expected.bytes);assert.equal(hash.digest('hex'),expected.sha256);
}
for(const target of targets){
 const html=await(await request(target.base,'/')).text();assert.ok(html.includes(`rel="canonical" href="${CURRENT_ORIGIN}/"`));
 for(const [name,key,expected] of [['latest.json','apkUrl',android],['windows-latest.json','installerUrl',windows]]){
  const feed=await json(target.base,`/downloads/${name}`),url=new URL(feed[key]);
  assert.equal(url.origin,target.origin);assert.equal(feed.versionName,expected.versionName);
  assert.equal(feed.versionCode??feed.releaseCode,expected.versionCode??expected.releaseCode);
  assert.equal(feed.sha256,expected.sha256);assert.ok(url.pathname.startsWith('/downloads/'));
  const file=url.pathname.slice('/downloads/'.length);await binary(target.base,url.pathname,releases[file]);
  const stable=key==='apkUrl'?'NOVA.apk':'NOVA-Windows-Setup.exe';
  const response=await request(target.base,`/downloads/${stable}`,'HEAD');
  if([CURRENT_ORIGIN,LEGACY_ORIGIN].includes(new URL(target.base).origin))assert.match(response.headers.get('content-disposition')||'',/attachment/);
  if(response.headers.has('content-length'))assert.equal(Number(response.headers.get('content-length')),releases[file].bytes);
 }
 const catalog=await json(target.base,'/downloads/presets/catalog.json');
 for(const preset of catalog.presets){const url=new URL(preset.url);assert.equal(url.origin,target.origin);await binary(target.base,url.pathname,preset);}
 console.log(`PASS ${target.base}: page, canonical URL, Android/Windows feeds, streamed installer hashes, stable downloads and preset hashes`);
}
