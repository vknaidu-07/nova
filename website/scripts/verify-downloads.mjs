import {verifyPresetCatalog} from './preset-catalog.mjs';
import {verifyLegacyDownloads} from './legacy-downloads.mjs';
import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';
const files=[['download-info.json','NOVA.apk'],['download-info.json','presets/minecraft.nova.json'],['download-info.json','presets/ps5-style.nova.json'],['windows-download-info.json','NOVA-Windows-Setup.exe']];
for(const [metadata,name] of files){
 const info=JSON.parse(readFileSync(`public/downloads/${metadata}`,'utf8'));
 const bytes=readFileSync(`public/downloads/${name}`),expected=info.files[name];
 if(!expected||bytes.length!==expected.bytes||createHash('sha256').update(bytes).digest('hex')!==expected.sha256)throw Error(`Public download verification failed: ${name}`);
}
console.log('Verified Android, Windows and optional preset release downloads.');

const releases=JSON.parse(readFileSync('public/downloads/releases.json','utf8'));
for(const [name,expected] of Object.entries(releases)) {
 if(!/^NOVA-[A-Za-z0-9.\-]+\.(apk|exe)$/.test(name))throw Error('Invalid release filename');
 const bytes=readFileSync(`public/downloads/${name}`);
 if(bytes.length!==expected.bytes || createHash('sha256').update(bytes).digest('hex')!==expected.sha256)throw Error(`Immutable release verification failed: ${name}`);
}
for(const [feedName,urlField] of [['latest.json','apkUrl'],['windows-latest.json','installerUrl']]) {
 const feed=JSON.parse(readFileSync(`public/downloads/${feedName}`,'utf8'));
 const url=new URL(feed[urlField]),name=url.pathname.slice('/downloads/'.length);
 if(url.origin!=='https://novacontroller.vercel.app'||!url.pathname.startsWith('/downloads/')||!releases[name]||releases[name].sha256!==feed.sha256)throw Error(`Update feed verification failed: ${feedName}`);
}
console.log('Verified online update feeds and retained versioned release files.');

verifyPresetCatalog('public/downloads');
console.log('Verified optional preset catalog and profile hashes.');
verifyLegacyDownloads('public/downloads');
console.log('Verified old-client update/catalog compatibility without redirects or relaxed origin checks.');
