// Vercel serves existing static files before rewrites. Keep these three entry
// paths virtual so old-host requests cannot bypass their compatibility route.
import assert from 'node:assert/strict';
import {readFileSync,unlinkSync} from 'node:fs';
import {verifyLegacyDownloads} from './legacy-downloads.mjs';
verifyLegacyDownloads('dist/downloads');
for(const path of ['latest.json','windows-latest.json','presets/catalog.json']){
 const canonical=path==='presets/catalog.json'?'presets-catalog.json':path;
 const read=p=>JSON.parse(readFileSync(`dist/downloads/${p}`,'utf8'));
 assert.deepEqual(read(path),read(`current/${canonical}`));
 unlinkSync(`dist/downloads/${path}`);
}
console.log('Prepared virtual update/catalog entry paths for canonical and legacy host routing.');
