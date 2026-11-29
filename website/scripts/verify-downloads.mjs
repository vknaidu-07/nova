import {readFileSync} from 'node:fs';
import {createHash} from 'node:crypto';
const files=[['download-info.json','NOVA.apk'],['download-info.json','presets/minecraft.nova.json'],['download-info.json','presets/ps5-style.nova.json'],['windows-download-info.json','NOVA-Windows-Setup.exe']];
for(const [metadata,name] of files){
 const info=JSON.parse(readFileSync(`public/downloads/${metadata}`,'utf8'));
 const bytes=readFileSync(`public/downloads/${name}`),expected=info.files[name];
 if(!expected||bytes.length!==expected.bytes||createHash('sha256').update(bytes).digest('hex')!==expected.sha256)throw Error(`Public download verification failed: ${name}`);
}
console.log('Verified Android, Windows and optional preset release downloads.');
