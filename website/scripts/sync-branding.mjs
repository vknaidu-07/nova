import {chromium} from 'playwright';
import {readFileSync, writeFileSync} from 'node:fs';
import {resolve} from 'node:path';

// Render the existing website mark verbatim; no separately drawn native logo.
const root = resolve('..');
const svg = readFileSync('public/logo.svg', 'utf8');
const path = svg.match(/<path\b[^>]*\bd="([^"]+)"/)?.[1];
const color = svg.match(/\bstroke="(#[0-9a-f]{6})"/i)?.[1];
if (!path || !color || !svg.includes('viewBox="0 0 64 44"')) throw Error('Unexpected NOVA logo source');
const browser = await chromium.launch({executablePath: process.env.NOVA_CHROME_PATH || 'C:/Program Files/Google/Chrome/Application/chrome.exe', headless: true});
try {
  const page = await browser.newPage();
  const frames = [];
  for (const size of [16, 24, 32, 48, 64, 128, 256, 512]) {
    await page.setViewportSize({width: size, height: size});
    await page.setContent(`<style>html,body{margin:0;width:100%;height:100%;background:transparent}body{display:grid;place-items:center}svg{width:88%;height:auto;overflow:visible}</style>${svg}`);
    const bytes = await page.screenshot({omitBackground: true});
    if (size === 512) writeFileSync(resolve(root, 'assets/nova-controller.png'), bytes);
    else frames.push({size, bytes});
  }
  const header = Buffer.alloc(6 + frames.length * 16);
  header.writeUInt16LE(1, 2); header.writeUInt16LE(frames.length, 4);
  let offset = header.length;
  frames.forEach(({size, bytes}, i) => {
    const at = 6 + i * 16;
    header[at] = size === 256 ? 0 : size; header[at + 1] = header[at];
    header.writeUInt16LE(1, at + 4); header.writeUInt16LE(32, at + 6);
    header.writeUInt32LE(bytes.length, at + 8); header.writeUInt32LE(offset, at + 12);
    offset += bytes.length;
  });
  writeFileSync(resolve(root, 'assets/nova-controller.ico'), Buffer.concat([header, ...frames.map(f => f.bytes)]));
} finally {await browser.close();}

const drawable = resolve(root, 'android/app/src/main/res/drawable');
const mark = `<path android:fillColor="@android:color/transparent" android:strokeColor="${color}" android:strokeWidth="3" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="${path}"/>`;
writeFileSync(resolve(drawable, 'ic_nova_mark.xml'), `<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="64dp" android:height="44dp" android:viewportWidth="64" android:viewportHeight="44">\n    ${mark}\n</vector>\n`);
const foreground = `<group android:scaleX="0.875" android:scaleY="0.875" android:translateX="26" android:translateY="34.75">${mark}</group>`;
writeFileSync(resolve(drawable, 'ic_nova_foreground.xml'), `<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n    ${foreground}\n</vector>\n`);
writeFileSync(resolve(drawable, 'ic_nova.xml'), `<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp" android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n    <path android:fillColor="#0b0b0e" android:pathData="M0,0h108v108h-108z"/>\n    ${foreground}\n</vector>\n`);
console.log(`Synced exact website controller mark (${color}) to Android vectors, PNG and seven-resolution Windows ICO.`);
