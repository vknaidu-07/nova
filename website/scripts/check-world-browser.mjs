import {chromium} from 'playwright';
import assert from 'node:assert/strict';
import {mkdirSync,writeFileSync} from 'node:fs';
import {resolve} from 'node:path';
const output=resolve('../artifacts/evidence/scroll-world');mkdirSync(output,{recursive:true});
const browser=await chromium.launch({executablePath:process.env.NOVA_CHROME_PATH||'C:/Program Files/Google/Chrome/Application/chrome.exe',args:['--enable-unsafe-swiftshader']});
const base=process.env.NOVA_SITE_URL||'http://127.0.0.1:4173';const report=[];
try{
 for(const [name,viewport] of [['desktop',{width:1440,height:1000}],['mobile',{width:390,height:844}]]){
  const c=await browser.newContext({viewport,isMobile:name==='mobile',hasTouch:name==='mobile'}),page=await c.newPage(),errors=[];
  page.on('pageerror',e=>errors.push(e.message));await page.goto(base);await page.locator('.phone-visual.loaded').waitFor({timeout:25000});
  const scroll=async p=>{await page.evaluate(value=>{const el=document.querySelector('.experience'),stage=document.querySelector('.experience-stage');scrollTo(0,el.offsetTop+(el.offsetHeight-stage.offsetHeight)*value)},p);await page.waitForTimeout(750)};
  for(let i=1;i<5;i++)for(const [side,offset] of [['before',-.0005],['after',.0005]]){await scroll(i/5+offset);await page.screenshot({path:resolve(output,`${name}-seam-${i}-${side}.png`)});}
  // Stress a fast forward/back traversal under CPU throttling; latest state must win.
  const session=await c.newCDPSession(page);await session.send('Emulation.setCPUThrottlingRate',{rate:4});
  for(const p of [.98,.1,.75,.25,.6,.99,0])await page.evaluate(value=>{const el=document.querySelector('.experience'),stage=document.querySelector('.experience-stage');scrollTo(0,el.offsetTop+(el.offsetHeight-stage.offsetHeight)*value)},p);
  await page.waitForTimeout(1500);assert.equal(await page.locator('.experience').getAttribute('data-world-beat'),'0');assert.ok(await page.locator('.hero-copy').evaluate(e=>Number(getComputedStyle(e).opacity)>.9));
  await session.send('Emulation.setCPUThrottlingRate',{rate:1});assert.deepEqual(errors,[]);report.push(`${name}: transition frame pairs and 4x CPU rapid-scroll reversal passed`);await c.close();
 }
 writeFileSync(resolve(output,'browser-checks.json'),JSON.stringify(report,null,2));console.log(report.join('\n'));
}finally{await browser.close()}
