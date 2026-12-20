import {preparePresetCatalog} from './preset-catalog.mjs';
import {prepareLegacyDownloads} from './legacy-downloads.mjs';
import {copyFileSync,existsSync,mkdirSync,readFileSync,writeFileSync} from 'node:fs';
import {resolve} from 'node:path';
import {createHash} from 'node:crypto';
const source=resolve('../artifacts/public'),target=resolve('public/downloads');
if(!existsSync(resolve(source,'download-info.json')))throw Error('Build the public Android APK first with scripts/build-public-apk.ps1.');
const info=JSON.parse(readFileSync(resolve(source,'download-info.json'),'utf8'));
const windows=JSON.parse(readFileSync(resolve(source,'windows-download-info.json'),'utf8'));
mkdirSync(resolve(target,'presets'),{recursive:true});
for(const name of ['NOVA.apk','presets/minecraft.nova.json','presets/ps5-style.nova.json']) {
 const file=resolve(source,name),hash=createHash('sha256').update(readFileSync(file)).digest('hex');
 if(hash!==info.files[name].sha256)throw Error(`Checksum mismatch: ${name}`);
 copyFileSync(file,resolve(target,name));
}
writeFileSync(resolve(target,'download-info.json'),JSON.stringify(info,null,2)+'\n');
writeFileSync(resolve(target,'SHA256SUMS.txt'),Object.entries(info.files).map(([name,v])=>`${v.sha256}  ${name}`).join('\n')+'\n');
const winName=windows.installer,winBytes=readFileSync(resolve(source,winName));
if(createHash('sha256').update(winBytes).digest('hex')!==windows.files[winName].sha256)throw Error('Windows installer checksum mismatch');
copyFileSync(resolve(source,winName),resolve(target,winName));
const siteWindows={...windows,files:{[winName]:windows.files[winName]}};delete siteWindows.portable;
writeFileSync(resolve(target,'windows-download-info.json'),JSON.stringify(siteWindows,null,2)+'\n');
writeFileSync(resolve(target,'WINDOWS-SHA256SUMS.txt'),`${windows.files[winName].sha256}  ${winName}\n`);
console.log(`Synced verified Android ${info.version}, Windows ${windows.version} installer and optional presets. No signing files copied.`);

const releasesPath=resolve(target,'releases.json');
const releases=existsSync(releasesPath)?JSON.parse(readFileSync(releasesPath,'utf8')):{};
for(const [feedName,urlField] of [['latest.json','apkUrl'],['windows-latest.json','installerUrl']]) {
 const feed=JSON.parse(readFileSync(resolve(source,feedName),'utf8'));
 const url=new URL(feed[urlField]);
 if(url.origin!=='https://novacontroller.vercel.app'||!url.pathname.startsWith('/downloads/')||url.search||url.hash)throw Error('Unexpected release URL');
 const name=url.pathname.slice('/downloads/'.length);
 if(!/^NOVA-(?:[0-9]+\.[0-9]+\.[0-9]+-[A-Za-z0-9.]+\.apk|Windows-[0-9]+\.[0-9]+\.[0-9]+-[A-Za-z0-9.]+-x64-Setup\.exe)$/.test(name))throw Error('Invalid versioned download name');
 const bytes=readFileSync(resolve(source,name));
 const hash=createHash('sha256').update(bytes).digest('hex');
 if(hash!==feed.sha256 || (feed.bytes && feed.bytes!==bytes.length))throw Error('Update feed checksum mismatch');
 if(releases[name] && releases[name].sha256!==hash)throw Error(`Never replace an already published version: ${name}. Increment the version.`);
 releases[name]={bytes:bytes.length,sha256:hash};
 copyFileSync(resolve(source,name),resolve(target,name));
 copyFileSync(resolve(source,feedName),resolve(target,feedName));
}
writeFileSync(releasesPath,JSON.stringify(releases,null,2)+'\n');
console.log('Synced online update feeds and immutable versioned installers.');

preparePresetCatalog(target);
prepareLegacyDownloads(target);
